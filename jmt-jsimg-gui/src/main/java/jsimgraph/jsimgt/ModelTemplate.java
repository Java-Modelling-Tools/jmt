/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt;

import java.io.StringReader;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;

import common.CommonConstants;
import common.distributions.Distribution;
import common.distributions.Exponential;
import common.xml.GuiXMLReader;
import common.xml.XMLReader;
import jsimgraph.definitions.JMTPoint;
import jsimgraph.definitions.JSimGraphModel;
import jsimgraph.jsimgt.ExpandedGraph.GEdge;
import jsimgraph.jsimgt.ExpandedGraph.GNode;
import jsimgraph.jsimgt.TemplateSpec.BindDef;
import jsimgraph.jsimgt.TemplateSpec.GroupDef;
import jsimgraph.jsimgt.TemplateSpec.ParamDef;

/** Turns a version-2 template and the user's values into a model. */
public final class ModelTemplate {

	private static final double LEFT = 50, TOP = 50;

	private ModelTemplate() {
	}

	/** True when creating the model needs a log folder from the user. */
	public static boolean hasLogger(TemplateSpec spec) {
		NodeList sections = spec.embedded().model.getElementsByTagName("section");
		for (int i = 0; i < sections.getLength(); i++) {
			if ("LogTunnel".equals(((Element) sections.item(i)).getAttribute("className"))) {
				return true;
			}
		}
		return false;
	}

	/** Fills the empty model. On failure the model may be partly filled, so try a scratch one first. */
	public static void instantiate(TemplateSpec spec, Map<String, String> values, JSimGraphModel empty) throws JsimgtException {
		if (!empty.getStationKeys().isEmpty() || !empty.getClassKeys().isEmpty()) {
			throw new JsimgtException("A template can only be loaded into an empty model");
		}
		Map<String, Integer> params = parameters(spec, values);
		Map<String, Integer> counts = new HashMap<String, Integer>();
		for (GroupDef g : spec.embedded().groups) {
			counts.put(g.id, Expr.evalInt(g.countExpr, strings(params)));
		}

		Element archive = (Element) spec.embedded().model.cloneNode(true);
		ModelGuard.check(archive);
		Map<String, List<String>> copies;
		try {
			copies = Replicator.apply(archive, spec.embedded().groups, counts);
			archive = indented(archive);
			Element jmodel = null;
			for (Node n = archive.getFirstChild(); n != null; n = n.getNextSibling()) {
				if (n instanceof Element && "sim".equals(((Element) n).getTagName())) {
					XMLReader.parseXML((Element) n, empty);
				} else if (n instanceof Element) {
					jmodel = (Element) n;
				}
			}
			if (jmodel != null) {
				// positions are recomputed below; only the class colours are wanted
				removeAll(jmodel, "station");
				removeAll(jmodel, "connectionShape");
				GuiXMLReader.parseXML(jmodel, empty);
			}
		} catch (RuntimeException e) {
			throw new JsimgtException("The model in this template cannot be read: " + e, e);
		}

		for (BindDef b : spec.embedded().binds) {
			bind(empty, b, params.get(b.param), copies);
		}
		empty.manageJobs();
		layout(empty);
	}

	private static Map<String, Integer> parameters(TemplateSpec spec, Map<String, String> values) throws JsimgtException {
		Map<String, Integer> result = new HashMap<String, Integer>();
		for (ParamDef p : spec.params()) {
			String text = values.containsKey(p.name) ? values.get(p.name) : p.def;
			int v;
			try {
				v = Integer.parseInt(text.trim());
			} catch (NumberFormatException e) {
				throw new JsimgtException("'" + p.label + "' (" + p.name + ") must be a whole number");
			}
			if (p.min != null && v < p.min || p.max != null && v > p.max) {
				throw new JsimgtException("'" + p.label + "' (" + p.name + ") must be between " + p.min + " and " + p.max);
			}
			result.put(p.name, v);
		}
		return result;
	}

	private static Map<String, String> strings(Map<String, Integer> params) {
		Map<String, String> m = new HashMap<String, String>();
		for (Map.Entry<String, Integer> e : params.entrySet()) {
			m.put(e.getKey(), e.getValue().toString());
		}
		return m;
	}

	private static void bind(JSimGraphModel m, BindDef b, int value, Map<String, List<String>> copies) throws JsimgtException {
		if (value < 1) {
			throw new JsimgtException("Parameter '" + b.param + "' must be at least 1");
		}
		Object clazz = null;
		if (b.clazz != null) {
			clazz = m.getClassByName(b.clazz);
			if (clazz == null) {
				throw new JsimgtException("Class '" + b.clazz + "' is not in the model");
			}
		}
		if (b.target == TemplateSpec.Target.POPULATION) {
			m.setClassPopulation(clazz, value);
			return;
		}
		if (b.station == null) { // interarrival time of an open class
			m.setClassDistribution(clazz, withMean(m.getClassDistribution(clazz), value, "the arrivals of class '" + b.clazz + "'"));
			return;
		}
		for (String name : copies.containsKey(b.station) ? copies.get(b.station) : Collections.singletonList(b.station)) {
			Object station = m.getStationByName(name);
			if (station == null) {
				throw new JsimgtException("Station '" + name + "' is not in the model");
			}
			if (b.target == TemplateSpec.Target.MEAN) {
				m.setServiceTimeDistribution(station, clazz,
						withMean(m.getServiceTimeDistribution(station, clazz), value, "the service at '" + name + "'"));
			} else {
				if (!CommonConstants.STATION_TYPE_SERVER.equals(m.getStationType(station))) {
					throw new JsimgtException("Station '" + name + "' has no number of servers to set");
				}
				if (m.getServerTypes(station).size() > 1) {
					throw new JsimgtException("Station '" + name + "' has several server types, so its servers cannot be one number");
				}
				m.setStationNumberOfServers(station, value);
				if (!m.getServerTypes(station).isEmpty()) {
					m.getServerTypes(station).get(0).setNumOfServers(value);
				}
			}
		}
	}

	private static Distribution withMean(Object distribution, int mean, String what) throws JsimgtException {
		if (!(distribution instanceof Exponential)) {
			throw new JsimgtException("Only an exponential time has a mean that can be asked for; " + what + " is not");
		}
		Exponential e = (Exponential) ((Exponential) distribution).clone();
		e.setMean(mean);
		return e;
	}

	/** The same element as it would look in a saved file: exactly one stretch of whitespace between elements. */
	private static Element indented(Element root) throws JsimgtException {
		dropIndentation(root);
		try {
			Transformer t = TransformerFactory.newInstance().newTransformer();
			t.setOutputProperty(OutputKeys.INDENT, "yes");
			StringWriter out = new StringWriter();
			t.transform(new DOMSource(root), new StreamResult(out));
			DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
			f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			return f.newDocumentBuilder().parse(new InputSource(new StringReader(out.toString()))).getDocumentElement();
		} catch (Exception e) {
			throw new JsimgtException("Cannot prepare the model: " + e.getMessage(), e);
		}
	}

	private static void dropIndentation(Element e) {
		List<Node> blank = new ArrayList<Node>();
		boolean hasElements = false;
		for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element) {
				hasElements = true;
				dropIndentation((Element) n);
			} else if (n.getNodeType() == Node.TEXT_NODE && n.getNodeValue().trim().isEmpty()) {
				blank.add(n);
			}
		}
		if (hasElements) { // a value made only of spaces is data, not indentation
			for (Node n : blank) {
				e.removeChild(n);
			}
		}
	}

	private static void removeAll(Element parent, String tag) {
		NodeList l = parent.getElementsByTagName(tag);
		while (l.getLength() > 0) {
			l.item(0).getParentNode().removeChild(l.item(0));
		}
	}

	private static void layout(JSimGraphModel m) {
		Map<Object, GNode> nodes = new HashMap<Object, GNode>();
		List<GNode> order = new ArrayList<GNode>();
		for (Object k : m.getStationKeys()) {
			String name = m.getStationName(k);
			GNode n = new GNode(name, m.getStationType(k), name, name, new int[0]);
			nodes.put(k, n);
			order.add(n);
		}
		List<GEdge> edges = new ArrayList<GEdge>();
		for (Object k : m.getStationKeys()) {
			for (Object to : m.getForwardConnections(k)) {
				edges.add(new GEdge(nodes.get(k), nodes.get(to), "equal"));
			}
		}
		Map<GNode, double[]> at = Layout.compute(new ExpandedGraph(order, edges));
		for (Map.Entry<Object, GNode> e : nodes.entrySet()) {
			double[] p = at.get(e.getValue());
			m.setStationPosition(e.getKey(), new JMTPoint(LEFT + p[0], TOP + p[1], false));
		}
	}
}
