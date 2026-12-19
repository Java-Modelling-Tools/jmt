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
import java.util.List;
import java.util.regex.Pattern;

import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Vets the JMT model embedded in a version-2 template before JMT's own readers see it: the file may come from anyone,
 * and must not name files or classes of its choosing. {@link #check} rejects and never edits.
 */
public final class ModelGuard {

	private static final String[] SIM_LOG_ATTRIBUTES = { "logPath", "logDelimiter", "logDecimalSeparator", "logReplaceMode" };

	private static final Pattern CLASS_PATH = Pattern.compile("java\\.lang\\.(Integer|Double|Float|Boolean|String|Object|Long)"
			+ "|java\\.util\\.HashMap|(jmt\\.engine\\.)?(NetStrategies|NodeSections|random|QueueNet)(\\.[A-Za-z0-9_]+)+");

	/** fileName, logfilePath, ... but not names that merely contain "path", like a fork's OutPathEntry. */
	private static final Pattern FILE_PARAMETER = Pattern.compile("(?i).*(file|path)(name)?");

	private static final Pattern SIMPLE_NAME = Pattern.compile("[A-Za-z]+");

	private ModelGuard() {
	}

	/** Removes what an author's own saved model carries but a template must not: results, log settings and folders. */
	public static void scrub(Element root) {
		root.removeAttribute("timestamp");
		for (Element e : all(root)) {
			if ("results".equals(e.getTagName())) {
				e.getParentNode().removeChild(e);
				continue;
			}
			NamedNodeMap attributes = e.getAttributes();
			for (int i = attributes.getLength() - 1; i >= 0; i--) {
				String name = attributes.item(i).getNodeName();
				if (name.startsWith("xsi:") || "xmlns:xsi".equals(name)) {
					e.removeAttribute(name);
				}
			}
			if ("sim".equals(e.getTagName())) {
				for (String a : SIM_LOG_ATTRIBUTES) {
					e.removeAttribute(a);
				}
			}
			if (isParameter(e) && "logfilePath".equals(e.getAttribute("name"))) {
				NodeList values = e.getElementsByTagName("value");
				for (int i = 0; i < values.getLength(); i++) {
					values.item(i).setTextContent("");
				}
			}
		}
	}

	public static void check(Element root) throws JsimgtException {
		if (!"archive".equals(root.getTagName())) {
			throw refuse("it is not a JMT archive");
		}
		int sim = 0, jmodel = 0;
		for (Node n = root.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element) {
				String tag = ((Element) n).getTagName();
				if ("sim".equals(tag)) {
					sim++;
				} else if ("jmodel".equals(tag)) {
					jmodel++;
				} else {
					throw refuse("unexpected section '" + tag + "'");
				}
			}
		}
		if (sim != 1 || jmodel > 1) {
			throw refuse("it must contain exactly one model");
		}
		for (Element e : all(root)) {
			checkElement(e);
		}
	}

	private static void checkElement(Element e) throws JsimgtException {
		String tag = e.getTagName();
		if ("results".equals(tag) || "parametric".equals(tag)) {
			throw refuse("it contains " + ("results".equals(tag) ? "simulation results" : "a parametric analysis"));
		}
		NamedNodeMap attributes = e.getAttributes();
		for (int i = 0; i < attributes.getLength(); i++) {
			if (attributes.item(i).getNodeValue().indexOf('<') >= 0) {
				throw refuse("names and values must not contain markup ('<')");
			}
		}
		for (Node n = e.getFirstChild(); n != null; n = n.getNextSibling()) {
			if ((n.getNodeType() == Node.TEXT_NODE || n.getNodeType() == Node.CDATA_SECTION_NODE) && n.getNodeValue().indexOf('<') >= 0) {
				throw refuse("names and values must not contain markup ('<')");
			}
		}
		if ("sim".equals(tag)) {
			for (String a : SIM_LOG_ATTRIBUTES) {
				if (e.getAttribute(a).length() > 0) {
					throw refuse("it sets the log option '" + a + "'");
				}
			}
		}
		if (e.hasAttribute("classPath")) {
			String c = e.getAttribute("classPath");
			if (c.contains("Replayer") || c.contains("Trace")) {
				throw refuse("trace files cannot be part of a template");
			}
			if (!CLASS_PATH.matcher(c).matches()) {
				throw refuse("unexpected class '" + c + "'");
			}
		}
		if (e.hasAttribute("className") && !SIMPLE_NAME.matcher(e.getAttribute("className")).matches()) {
			throw refuse("unexpected class '" + e.getAttribute("className") + "'");
		}
		if ("true".equalsIgnoreCase(e.getAttribute("verbose"))) {
			throw refuse("the performance index '" + e.getAttribute("name") + "' has logging switched on");
		}
		if (isParameter(e)) {
			String name = e.getAttribute("name");
			if ("logfileName".equals(name)) {
				checkLogFileName(e);
			} else if (FILE_PARAMETER.matcher(name).matches()) {
				NodeList values = e.getElementsByTagName("value");
				for (int i = 0; i < values.getLength(); i++) {
					if (values.item(i).getTextContent().trim().length() > 0) {
						throw refuse("it names a file or folder (parameter '" + name + "')");
					}
				}
			}
		}
	}

	/** A Logger writes into the folder the user picks, so its file name may only be one of the two JMT's panel offers. */
	private static void checkLogFileName(Element parameter) throws JsimgtException {
		Node section = parameter.getParentNode();
		if (!(section instanceof Element) || !"LogTunnel".equals(((Element) section).getAttribute("className"))
				|| !(section.getParentNode() instanceof Element)) {
			throw refuse("a log file name outside a Logger");
		}
		String station = ((Element) section.getParentNode()).getAttribute("name");
		NodeList values = parameter.getElementsByTagName("value");
		for (int i = 0; i < values.getLength(); i++) {
			Node text = values.item(i).getFirstChild();
			// one plain text node: a comment or child element would let JMT's reader see something else than was checked
			if (text == null || text.getNodeType() != Node.TEXT_NODE || text.getNextSibling() != null) {
				throw refuse("the log file name of '" + station + "' is not plain text");
			}
			String file = text.getNodeValue();
			boolean expected = "global.csv".equals(file) || (station + ".csv").equals(file);
			if (!expected || file.startsWith(".") || file.indexOf('/') >= 0 || file.indexOf('\\') >= 0 || file.indexOf(':') >= 0) {
				throw refuse("the Logger '" + station + "' may only write global.csv or a file named after itself, not '" + file + "'");
			}
		}
	}

	private static boolean isParameter(Element e) {
		return "parameter".equals(e.getTagName()) || "subParameter".equals(e.getTagName());
	}

	/** The element and all its descendants, as a list that stays valid while elements are removed. */
	private static List<Element> all(Element root) {
		List<Element> list = new ArrayList<Element>();
		list.add(root);
		NodeList l = root.getElementsByTagName("*");
		for (int i = 0; i < l.getLength(); i++) {
			list.add((Element) l.item(i));
		}
		return list;
	}

	private static JsimgtException refuse(String why) {
		return new JsimgtException("The model cannot be used in a template: " + why);
	}
}
