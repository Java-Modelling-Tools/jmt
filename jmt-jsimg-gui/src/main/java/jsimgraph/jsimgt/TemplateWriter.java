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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;

import common.definitions.CommonModel;
import common.xml.XMLArchiver;
import jsimgraph.definitions.JSimGraphModel;
import jsimgraph.jsimgt.TemplateSpec.BindDef;
import jsimgraph.jsimgt.TemplateSpec.GroupDef;
import jsimgraph.jsimgt.TemplateSpec.ParamDef;

/** Writes the current model as a version-2 template. Nothing is returned unless the result can be instantiated. */
public final class TemplateWriter {

	private TemplateWriter() {
	}

	public static byte[] write(TemplateSpec.Meta meta, List<ParamDef> params, List<GroupDef> groups, List<BindDef> binds,
			CommonModel model) throws JsimgtException {
		Element archive;
		try {
			archive = XMLArchiver.getDocument(model, meta.name).getDocumentElement();
		} catch (RuntimeException e) { // JMT's writer assumes a complete model
			throw new JsimgtException("The model cannot be written; complete its definition first (" + e + ")", e);
		}
		ModelGuard.scrub(archive);
		ModelGuard.check(archive); // first, so the author is told about the model and not about the file
		byte[] bytes = serialize(meta, params, groups, binds, archive);

		TemplateSpec spec = JsimgtParser.parse(new ByteArrayInputStream(bytes));
		ModelTemplate.instantiate(spec, new HashMap<String, String>(), new JSimGraphModel(null));
		// again with two copies of everything: a default of 1 would hide what cannot be repeated
		Map<String, String> two = new HashMap<String, String>();
		for (GroupDef g : groups) {
			for (ParamDef p : params) {
				if (g.countExpr.equals("${" + p.name + "}") && (p.max == null || p.max >= 2)) {
					two.put(p.name, "2");
				}
			}
		}
		if (!two.isEmpty()) {
			ModelTemplate.instantiate(spec, two, new JSimGraphModel(null));
		}
		return bytes;
	}

	private static byte[] serialize(TemplateSpec.Meta meta, List<ParamDef> params, List<GroupDef> groups, List<BindDef> binds,
			Element archive) throws JsimgtException {
		try {
			Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().newDocument();
			Element root = doc.createElement("jsimgt");
			root.setAttribute("version", "2");
			doc.appendChild(root);

			Element m = child(root, "meta");
			m.setAttribute("name", meta.name);
			optional(m, "author", meta.author);
			optional(m, "version", meta.version);
			optional(m, "date", meta.date);
			optional(m, "description", meta.description);
			optional(m, "tooltip", meta.tooltip);

			Element parameters = child(root, "parameters");
			for (ParamDef p : params) {
				Element e = child(parameters, "int");
				e.setAttribute("name", p.name);
				e.setAttribute("label", p.label);
				e.setAttribute("default", p.def);
				optional(e, "min", p.min == null ? null : p.min.toString());
				optional(e, "max", p.max == null ? null : p.max.toString());
			}
			child(root, "model").appendChild(doc.importNode(archive, true));
			Element groupList = child(root, "groups");
			for (GroupDef g : groups) {
				Element e = child(groupList, "group");
				e.setAttribute("id", g.id);
				e.setAttribute("count", g.countExpr);
				for (String station : g.stations) {
					child(e, "station").setAttribute("name", station);
				}
			}
			Element bindings = child(root, "bindings");
			for (BindDef b : binds) {
				Element e = child(bindings, "bind");
				e.setAttribute("param", b.param);
				e.setAttribute("target", b.target.name().toLowerCase(java.util.Locale.ROOT));
				optional(e, "station", b.station);
				optional(e, "class", b.clazz);
			}

			Transformer t = TransformerFactory.newInstance().newTransformer();
			t.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
			t.setOutputProperty(OutputKeys.INDENT, "yes");
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			t.transform(new DOMSource(doc), new StreamResult(out));
			return out.toByteArray();
		} catch (ParserConfigurationException | TransformerException e) {
			throw new JsimgtException("Cannot write the template: " + e.getMessage(), e);
		}
	}

	private static Element child(Element parent, String tag) {
		Element e = parent.getOwnerDocument().createElement(tag);
		parent.appendChild(e);
		return e;
	}

	private static void optional(Element e, String attribute, String value) {
		if (value != null && value.length() > 0) {
			e.setAttribute(attribute, value);
		}
	}
}
