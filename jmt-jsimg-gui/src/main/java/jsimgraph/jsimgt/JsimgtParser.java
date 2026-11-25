/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import jsimgraph.jsimgt.TemplateSpec.BindDef;
import jsimgraph.jsimgt.TemplateSpec.ConnectDef;
import jsimgraph.jsimgt.TemplateSpec.GroupDef;
import jsimgraph.jsimgt.TemplateSpec.Target;
import jsimgraph.jsimgt.TemplateSpec.EditDef;
import jsimgraph.jsimgt.TemplateSpec.Item;
import jsimgraph.jsimgt.TemplateSpec.Meta;
import jsimgraph.jsimgt.TemplateSpec.ParamDef;
import jsimgraph.jsimgt.TemplateSpec.RepeatDef;
import jsimgraph.jsimgt.TemplateSpec.StationDef;
import jsimgraph.jsimgt.TemplateSpec.Type;
import jsimgraph.jsimgt.TemplateSpec.WhenDef;

/** Reads and validates a .jsimgt file. Data only: nothing in the file is ever executed. */
public final class JsimgtParser {

	private static final java.util.regex.Pattern COUNT = java.util.regex.Pattern.compile("\\$\\{([A-Za-z][A-Za-z0-9_]*)\\}");

	private static final Map<String, Schema> SCHEMAS = new HashMap<String, Schema>();

	private JsimgtParser() {
	}

	private static synchronized Schema schema(String file) throws JsimgtException {
		Schema schema = SCHEMAS.get(file);
		if (schema == null) {
			try (InputStream xsd = JsimgtParser.class.getResourceAsStream("/jsimgraph/jsimgt/" + file)) {
				schema = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI).newSchema(new StreamSource(xsd));
				SCHEMAS.put(file, schema);
			} catch (SAXException | IOException e) {
				throw new JsimgtException("Internal error: cannot load the .jsimgt schema", e);
			}
		}
		return schema;
	}

	public static TemplateSpec parse(InputStream in) throws JsimgtException {
		byte[] data = readLimited(in);
		// a first pass only to learn the version, which decides the schema
		boolean v2 = "2".equals(parseXml(data, null).getDocumentElement().getAttribute("version"));
		Element root = parseXml(data, schema(v2 ? "jsimgt2.xsd" : "jsimgt.xsd")).getDocumentElement();

		Element m = child(root, "meta");
		for (String a : new String[] { "name", "author", "version", "date", "description", "tooltip" }) {
			text(m.getAttribute(a), "meta " + a);
		}
		Meta meta = new Meta(m.getAttribute("name"), m.getAttribute("author"), m.getAttribute("version"), m.getAttribute("date"),
				m.getAttribute("description"), m.getAttribute("tooltip"));

		byte[] image = null;
		Element img = child(root, "image");
		if (img != null) {
			try {
				image = Base64.getMimeDecoder().decode(img.getTextContent().trim());
			} catch (IllegalArgumentException e) {
				throw new JsimgtException("The embedded image is not valid base64");
			}
			if (image.length > Limits.MAX_IMAGE_BYTES) {
				throw new JsimgtException("The embedded image is too large (limit " + Limits.MAX_IMAGE_BYTES + " bytes)");
			}
		}

		if (v2) {
			return parseEmbedded(root, meta, image);
		}

		Context ctx = new Context();
		List<Item> body = parseItems(child(root, "stations"), ctx, new ArrayList<String>());

		List<ParamDef> params = new ArrayList<ParamDef>();
		Element pe = child(root, "parameters");
		if (pe != null) {
			Set<String> names = new HashSet<String>();
			for (Element e : children(pe)) {
				ParamDef p = parseParam(e);
				if (!names.add(p.name)) {
					throw new JsimgtException("Duplicate parameter '" + p.name + "'");
				}
				if (p.per != null && !ctx.repeatIds.contains(p.per)) {
					throw new JsimgtException("Parameter '" + p.name + "' is per unknown repeat '" + p.per + "'");
				}
				params.add(p);
			}
		}

		List<ConnectDef> connections = new ArrayList<ConnectDef>();
		Element ce = child(root, "connections");
		if (ce != null) {
			for (Element e : children(ce)) {
				if (connections.size() >= Limits.MAX_CONNECTS) {
					throw new JsimgtException("Too many connections (limit " + Limits.MAX_CONNECTS + " <connect> elements)");
				}
				String from = e.getAttribute("from"), to = e.getAttribute("to");
				ctx.requireSelector(from);
				ctx.requireSelector(to);
				connections.add(new ConnectDef(from, to, e.getAttribute("routing"), e.hasAttribute("when") ? e.getAttribute("when") : null));
			}
		}

		List<EditDef> editors = new ArrayList<EditDef>();
		Element ee = child(root, "editors");
		if (ee != null) {
			for (Element e : children(ee)) {
				ctx.requireSelector(e.getAttribute("target"));
				text(e.getAttribute("label"), "edit label");
				editors.add(new EditDef(e.getAttribute("target"), e.getAttribute("label")));
			}
		}
		return new TemplateSpec(meta, image, params, body, connections, editors);
	}

	private static byte[] readLimited(InputStream in) throws JsimgtException {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buf = new byte[8192];
			int n;
			while ((n = in.read(buf)) != -1) {
				out.write(buf, 0, n);
				if (out.size() > Limits.MAX_FILE_BYTES) {
					throw new JsimgtException("The template file is too large (limit " + Limits.MAX_FILE_BYTES + " bytes)");
				}
			}
			return out.toByteArray();
		} catch (IOException e) {
			throw new JsimgtException("Cannot read the template file: " + e.getMessage(), e);
		}
	}

	private static TemplateSpec parseEmbedded(Element root, Meta meta, byte[] image) throws JsimgtException {
		Map<String, ParamDef> params = new LinkedHashMap<String, ParamDef>();
		Element pe = child(root, "parameters");
		if (pe != null) {
			for (Element e : children(pe)) {
				ParamDef p = parseParam(e);
				if (params.put(p.name, p) != null) {
					throw new JsimgtException("Duplicate parameter '" + p.name + "'");
				}
			}
		}

		Element archive = children(child(root, "model")).get(0);
		ModelGuard.check(archive);
		Element sim = child(archive, "sim");

		Map<String, Boolean> petri = new HashMap<String, Boolean>(); // station name -> is a Place or Transition
		Map<String, String> classTypes = new HashMap<String, String>();
		List<Element> links = new ArrayList<Element>();
		for (Element e : children(sim)) {
			if ("node".equals(e.getTagName())) {
				boolean isPetri = false;
				for (Element s : children(e)) {
					String c = s.getAttribute("className");
					isPetri |= "Storage".equals(c) || "Enabling".equals(c);
				}
				petri.put(e.getAttribute("name"), isPetri);
			} else if ("userClass".equals(e.getTagName())) {
				classTypes.put(e.getAttribute("name"), e.getAttribute("type"));
			} else if ("connection".equals(e.getTagName())) {
				links.add(e);
			}
		}
		if (petri.size() > Limits.MAX_STATIONS || links.size() > Limits.MAX_EDGES) {
			throw new JsimgtException("The model is too large (limits: " + Limits.MAX_STATIONS + " stations, " + Limits.MAX_EDGES + " connections)");
		}

		List<GroupDef> groups = new ArrayList<GroupDef>();
		Set<String> groupIds = new HashSet<String>();
		Set<String> grouped = new HashSet<String>();
		Element ge = child(root, "groups");
		for (Element g : ge == null ? new ArrayList<Element>() : children(ge)) {
			String id = g.getAttribute("id");
			String count = g.getAttribute("count");
			if (!groupIds.add(id)) {
				throw new JsimgtException("Duplicate group '" + id + "'");
			}
			java.util.regex.Matcher m = COUNT.matcher(count);
			if (!m.matches()) {
				throw new JsimgtException("The count of group '" + id + "' must be one parameter, written ${name}");
			}
			ParamDef p = params.get(m.group(1));
			if (p == null) {
				throw new JsimgtException("Group '" + id + "' counts unknown parameter '" + m.group(1) + "'");
			}
			if (p.min == null || p.min < 1) {
				throw new JsimgtException("Parameter '" + p.name + "' counts a group, so its minimum must be at least 1");
			}
			List<String> stations = new ArrayList<String>();
			for (Element s : children(g)) {
				String name = s.getAttribute("name");
				if (!petri.containsKey(name)) {
					throw new JsimgtException("Group '" + id + "' names unknown station '" + name + "'");
				}
				if (!grouped.add(name)) {
					throw new JsimgtException("Station '" + name + "' is in more than one group");
				}
				stations.add(name);
			}
			groups.add(new GroupDef(id, count, stations));
		}
		for (String name : grouped) {
			boolean touchesPetri = petri.get(name);
			for (Element l : links) {
				String source = l.getAttribute("source"), target = l.getAttribute("target");
				String other = name.equals(source) ? target : name.equals(target) ? source : null;
				touchesPetri |= other != null && Boolean.TRUE.equals(petri.get(other));
			}
			if (touchesPetri) {
				throw new JsimgtException("Station '" + name + "' cannot be repeated: Petri net stations and their neighbours cannot");
			}
		}

		List<BindDef> binds = new ArrayList<BindDef>();
		Element be = child(root, "bindings");
		for (Element b : be == null ? new ArrayList<Element>() : children(be)) {
			String param = b.getAttribute("param");
			Target target = Target.valueOf(b.getAttribute("target").toUpperCase(java.util.Locale.ROOT));
			String station = b.hasAttribute("station") ? b.getAttribute("station") : null;
			String clazz = b.hasAttribute("class") ? b.getAttribute("class") : null;
			if (!params.containsKey(param)) {
				throw new JsimgtException("A binding uses unknown parameter '" + param + "'");
			}
			if (target == Target.SERVERS && station == null) {
				throw new JsimgtException("Binding '" + param + "' needs a station");
			}
			if (target != Target.SERVERS && clazz == null) {
				throw new JsimgtException("Binding '" + param + "' needs a class");
			}
			if (station != null && !petri.containsKey(station)) {
				throw new JsimgtException("Binding '" + param + "' names unknown station '" + station + "'");
			}
			if (clazz != null && !classTypes.containsKey(clazz)) {
				throw new JsimgtException("Binding '" + param + "' names unknown class '" + clazz + "'");
			}
			if (target == Target.POPULATION && !"closed".equals(classTypes.get(clazz))) {
				throw new JsimgtException("Binding '" + param + "': only a closed class has a population");
			}
			binds.add(new BindDef(param, target, station, clazz));
		}
		return new TemplateSpec(meta, image, new ArrayList<ParamDef>(params.values()), new TemplateSpec.Embedded(archive, groups, binds));
	}

	private static Document parseXml(byte[] data, Schema schema) throws JsimgtException {
		try {
			DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
			f.setNamespaceAware(true);
			f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			f.setXIncludeAware(false);
			f.setExpandEntityReferences(false);
			if (schema != null) {
				f.setSchema(schema);
			}
			javax.xml.parsers.DocumentBuilder b = f.newDocumentBuilder();
			b.setErrorHandler(new ErrorHandler() {
				public void warning(SAXParseException e) {
				}

				public void error(SAXParseException e) throws SAXException {
					throw e;
				}

				public void fatalError(SAXParseException e) throws SAXException {
					throw e;
				}
			});
			return b.parse(new ByteArrayInputStream(data));
		} catch (SAXParseException e) {
			if (e.getMessage() != null && e.getMessage().contains("DOCTYPE")) {
				throw new JsimgtException("DOCTYPE declarations are not allowed in a .jsimgt file");
			}
			throw new JsimgtException("Not a valid .jsimgt file (line " + e.getLineNumber() + "): " + e.getMessage(), e);
		} catch (SAXException | IOException | ParserConfigurationException e) {
			throw new JsimgtException("Not a valid .jsimgt file: " + e.getMessage(), e);
		}
	}

	private static class Context {
		final Map<String, String> stations = new LinkedHashMap<String, String>(); // path -> kind
		final Set<String> ids = new HashSet<String>();
		final Set<String> repeatIds = new HashSet<String>();

		void claim(String id) throws JsimgtException {
			if (!ids.add(id)) {
				throw new JsimgtException("Duplicate id '" + id + "'");
			}
		}

		void requireSelector(String sel) throws JsimgtException {
			if (!stations.containsKey(sel)) {
				throw new JsimgtException("Unknown station selector '" + sel + "' (nested stations need the full path, e.g. 'repeat.station')");
			}
		}
	}

	private static List<Item> parseItems(Element parent, Context ctx, List<String> path) throws JsimgtException {
		List<Item> items = new ArrayList<Item>();
		for (Element e : children(parent)) {
			String tag = e.getLocalName();
			if ("station".equals(tag)) {
				String id = e.getAttribute("id");
				ctx.claim(id);
				List<String> p = new ArrayList<String>(path);
				p.add(id);
				ctx.stations.put(join(p), e.getAttribute("kind"));
				text(e.getAttribute("name"), "station name");
				items.add(new StationDef(id, e.getAttribute("kind"), e.hasAttribute("name") ? e.getAttribute("name") : null));
			} else if ("repeat".equals(tag)) {
				String id = e.getAttribute("id");
				ctx.claim(id);
				ctx.repeatIds.add(id);
				if (path.size() + 1 > Limits.MAX_NESTING) {
					throw new JsimgtException("Repeat nesting deeper than " + Limits.MAX_NESTING + " levels at '" + id + "'");
				}
				List<String> p = new ArrayList<String>(path);
				p.add(id);
				items.add(new RepeatDef(id, e.getAttribute("count"), e.getAttribute("index"), parseItems(e, ctx, p)));
			} else {
				items.add(new WhenDef(e.getAttribute("test"), parseItems(e, ctx, path)));
			}
		}
		return items;
	}

	private static String join(List<String> p) {
		StringBuilder sb = new StringBuilder();
		for (String s : p) {
			if (sb.length() > 0) {
				sb.append('.');
			}
			sb.append(s);
		}
		return sb.toString();
	}

	/** Swing renders text starting with an html tag as HTML (images, objects), so user-visible text may not contain markup. */
	private static void text(String s, String what) throws JsimgtException {
		if (s.indexOf('<') >= 0) {
			throw new JsimgtException("The " + what + " must not contain markup ('<')");
		}
	}

	private static ParamDef parseParam(Element e) throws JsimgtException {
		String name = e.getAttribute("name"), label = e.getAttribute("label"), def = e.getAttribute("default");
		text(label, "parameter label");
		if ("int".equals(e.getLocalName())) {
			return new ParamDef(name, label, Type.INT, def, num(e, "min"), num(e, "max"), Boolean.parseBoolean(e.getAttribute("optional")),
					e.hasAttribute("per") ? e.getAttribute("per") : null, null);
		}
		List<String> options = new ArrayList<String>();
		for (Element o : children(e)) {
			text(o.getAttribute("label"), "option label");
			options.add(o.getAttribute("value"));
		}
		return new ParamDef(name, label, Type.CHOICE, def, null, null, false, null, options);
	}

	private static Integer num(Element e, String attr) {
		return e.hasAttribute(attr) ? Integer.valueOf(e.getAttribute(attr)) : null;
	}

	private static Element child(Element parent, String name) {
		for (Element e : children(parent)) {
			if (name.equals(e.getLocalName())) {
				return e;
			}
		}
		return null;
	}

	private static List<Element> children(Element parent) {
		List<Element> list = new ArrayList<Element>();
		for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
			if (n instanceof Element) {
				list.add((Element) n);
			}
		}
		return list;
	}
}
