/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import jsimgraph.jsimgt.TemplateSpec.GroupDef;

/**
 * Repeats groups of stations inside a JMT archive, before JMT reads it. Working on the saved form keeps every station
 * setting by construction (JMT's own station copy does not), and every reference to a station there is by name.
 */
public final class Replicator {

	private final Element sim;
	/** Group of each grouped station, and the names each of them ends up with. */
	private final Map<String, String> groupOf = new LinkedHashMap<String, String>();
	private final Map<String, List<String>> names = new LinkedHashMap<String, List<String>>();

	private Replicator(Element sim) {
		this.sim = sim;
	}

	/**
	 * Changes the archive in place; it is checked completely before the first change.
	 * @param counts group id to number of copies
	 * @return for each grouped station, the names of its copies
	 */
	public static Map<String, List<String>> apply(Element archive, List<GroupDef> groups, Map<String, Integer> counts)
			throws JsimgtException {
		Replicator r = new Replicator(children(archive, "sim").get(0));
		r.plan(groups, counts);
		r.check();
		r.rewrite();
		return r.names;
	}

	private void plan(List<GroupDef> groups, Map<String, Integer> counts) throws JsimgtException {
		for (GroupDef g : groups) {
			int n = counts.get(g.id);
			if (n < 1) {
				throw new JsimgtException("Group '" + g.id + "' needs at least one copy");
			}
			if (n > Limits.MAX_STATIONS) {
				throw tooLarge();
			}
			for (String station : g.stations) {
				if (n > 1) {
					List<String> copies = new ArrayList<String>();
					for (int i = 1; i <= n; i++) {
						copies.add(station + " " + i);
					}
					groupOf.put(station, g.id);
					names.put(station, copies);
				} else {
					names.put(station, Collections.singletonList(station));
				}
			}
		}
	}

	private void check() throws JsimgtException {
		long stations = 0, connections = 0;
		Set<String> used = new HashSet<String>();
		for (Element region : children(sim, "blockingRegion")) {
			used.add(region.getAttribute("name"));
		}
		for (Element node : children(sim, "node")) {
			String name = node.getAttribute("name");
			stations += namesOf(name).size();
			if (!groupOf.containsKey(name)) {
				used.add(name);
			}
		}
		Map<String, Long> before = new LinkedHashMap<String, Long>(), after = new LinkedHashMap<String, Long>();
		for (Element link : children(sim, "connection")) {
			String source = link.getAttribute("source"), target = link.getAttribute("target");
			boolean same = groupOf.containsKey(source) && groupOf.get(source).equals(groupOf.get(target));
			long perSource = same ? 1 : namesOf(target).size();
			connections += namesOf(source).size() * perSource;
			add(before, source, 1);
			add(after, source, perSource);
		}
		if (stations > Limits.MAX_STATIONS || connections > Limits.MAX_EDGES) {
			throw tooLarge();
		}
		for (List<String> copies : names.values()) {
			for (String copy : copies) {
				if (copies.size() > 1 && !used.add(copy)) {
					throw new JsimgtException("A station or region is already called '" + copy + "'; rename it");
				}
			}
		}
		// CombFork describes its branches by number, so it cannot follow a change in the number of outputs
		for (Element node : children(sim, "node")) {
			String name = node.getAttribute("name");
			if (!equal(before.get(name), after.get(name)) && usesCombFork(node)) {
				throw new JsimgtException("Station '" + name + "' uses a combination fork, which cannot feed repeated stations");
			}
		}
	}

	private void rewrite() {
		for (Element node : children(sim, "node")) {
			String name = node.getAttribute("name");
			String group = groupOf.get(name);
			List<String> copies = namesOf(name);
			for (int i = 0; i < copies.size(); i++) {
				Element copy = (Element) node.cloneNode(true);
				rewriteNode(copy, name, copies.get(i), group, i);
				sim.insertBefore(copy, node);
			}
			sim.removeChild(node);
		}
		for (Element link : children(sim, "connection")) {
			String source = link.getAttribute("source"), target = link.getAttribute("target");
			boolean same = groupOf.containsKey(source) && groupOf.get(source).equals(groupOf.get(target));
			List<String> from = namesOf(source), to = namesOf(target);
			for (int i = 0; i < from.size(); i++) {
				for (int j = 0; j < to.size(); j++) {
					if (!same || i == j) {
						Element copy = (Element) link.cloneNode(true);
						copy.setAttribute("source", from.get(i));
						copy.setAttribute("target", to.get(j));
						sim.insertBefore(copy, link);
					}
				}
			}
			sim.removeChild(link);
		}
		for (Element measure : children(sim, "measure")) {
			String station = measure.getAttribute("referenceNode");
			if (!groupOf.containsKey(station) || "region".equals(measure.getAttribute("nodeType"))) {
				continue;
			}
			for (String copyName : names.get(station)) {
				Element copy = (Element) measure.cloneNode(true);
				copy.setAttribute("referenceNode", copyName);
				if (copy.getAttribute("name").startsWith(station + "_")) {
					copy.setAttribute("name", copyName + copy.getAttribute("name").substring(station.length()));
				}
				sim.insertBefore(copy, measure);
			}
			sim.removeChild(measure);
		}
		// the reference station of a class, and the jobs placed there at the start, stay on the first copy
		for (Element userClass : children(sim, "userClass")) {
			firstCopy(userClass, "referenceSource");
		}
		for (Element preload : children(sim, "preload")) {
			for (Element station : children(preload, "stationPopulations")) {
				firstCopy(station, "stationName");
			}
		}
		for (Element region : children(sim, "blockingRegion")) {
			for (Element member : children(region, "regionNode")) {
				String station = member.getAttribute("nodeName");
				if (!groupOf.containsKey(station)) {
					continue;
				}
				for (String copyName : names.get(station)) {
					Element copy = (Element) member.cloneNode(true);
					copy.setAttribute("nodeName", copyName);
					region.insertBefore(copy, member);
				}
				region.removeChild(member);
			}
		}
	}

	private void rewriteNode(Element node, String oldName, String newName, String group, int index) {
		node.setAttribute("name", newName);
		List<Element> references = new ArrayList<Element>();
		for (Element p : parameters(node)) {
			String parameter = p.getAttribute("name");
			if ("stationName".equals(parameter)) {
				references.add(p);
			} else if (!oldName.equals(newName) && "logfileName".equals(parameter)) {
				if (value(p).equals(oldName + ".csv")) {
					setValue(p, newName + ".csv");
				}
			} else if (!oldName.equals(newName) && "serverTypesNames".equals(parameter) && value(p).startsWith(oldName + " - ")) {
				setValue(p, newName + value(p).substring(oldName.length()));
			}
		}
		for (Element reference : references) {
			String target = value(reference);
			String targetGroup = groupOf.get(target);
			if (targetGroup == null) {
				continue;
			}
			if (targetGroup.equals(group)) {
				setValue(reference, names.get(target).get(index));
			} else {
				expand(reference, names.get(target));
			}
		}
	}

	/**
	 * Turns one per-destination entry (of a routing or fork strategy) into one per copy. A routing probability is shared
	 * equally among the copies; weights and fork settings are given to each.
	 */
	private static void expand(Element reference, List<String> copies) {
		Element entry = (Element) reference.getParentNode();
		if ("outUnitProbability".equals(entry.getAttribute("name"))) {
			entry = (Element) entry.getParentNode();
		}
		boolean routing = isRouting(entry);
		for (String name : copies) {
			Element copy = (Element) entry.cloneNode(true);
			for (Element p : parameters(copy)) {
				if ("stationName".equals(p.getAttribute("name"))) {
					setValue(p, name);
				} else if (routing && "probability".equals(p.getAttribute("name")) && p.getParentNode() == copy) {
					// the destination's own probability, not the per-class ones nested in a class-switch entry
					setValue(p, Double.toString(Double.parseDouble(value(p)) / copies.size()));
				}
			}
			entry.getParentNode().insertBefore(copy, entry);
		}
		entry.getParentNode().removeChild(entry);
	}

	private static boolean isRouting(Element e) {
		for (Node n = e; n instanceof Element; n = n.getParentNode()) {
			if ("parameter".equals(((Element) n).getTagName())) {
				return "RoutingStrategy".equals(((Element) n).getAttribute("name"));
			}
		}
		return false;
	}

	private static boolean usesCombFork(Element node) {
		for (Element p : parameters(node)) {
			if (p.getAttribute("classPath").endsWith(".CombFork")) {
				return true;
			}
		}
		return false;
	}

	private List<String> namesOf(String station) {
		List<String> copies = names.get(station);
		return copies == null ? Collections.singletonList(station) : copies;
	}

	private void firstCopy(Element e, String attribute) {
		String station = e.getAttribute(attribute);
		if (groupOf.containsKey(station)) {
			e.setAttribute(attribute, names.get(station).get(0));
		}
	}

	private static void add(Map<String, Long> map, String key, long amount) {
		Long old = map.get(key);
		map.put(key, (old == null ? 0 : old) + amount);
	}

	private static boolean equal(Long a, Long b) {
		return a == null ? b == null : a.equals(b);
	}

	private static String value(Element parameter) {
		List<Element> values = children(parameter, "value");
		return values.isEmpty() ? "" : values.get(0).getTextContent();
	}

	private static void setValue(Element parameter, String value) {
		children(parameter, "value").get(0).setTextContent(value);
	}

	/** Every parameter and subParameter below the element. */
	private static List<Element> parameters(Element root) {
		List<Element> list = new ArrayList<Element>();
		NodeList all = root.getElementsByTagName("*");
		for (int i = 0; i < all.getLength(); i++) {
			Element e = (Element) all.item(i);
			if ("parameter".equals(e.getTagName()) || "subParameter".equals(e.getTagName())) {
				list.add(e);
			}
		}
		return list;
	}

	private static List<Element> children(Element parent, String tag) {
		List<Element> list = new ArrayList<Element>();
		for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element && tag.equals(((Element) n).getTagName())) {
				list.add((Element) n);
			}
		}
		return list;
	}

	private static JsimgtException tooLarge() {
		return new JsimgtException("The model would be too large (limits: " + Limits.MAX_STATIONS + " stations, "
				+ Limits.MAX_EDGES + " connections)");
	}
}
