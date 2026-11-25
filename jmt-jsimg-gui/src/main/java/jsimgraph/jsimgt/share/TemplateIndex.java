/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt.share;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import jsimgraph.jsimgt.Limits;

/** The community index: {@code <templates><template file name author version date description sha256/>...}. */
public final class TemplateIndex {
	private static final int MAX_ENTRIES = 2000;
	private static final Pattern SHA = Pattern.compile("[0-9a-f]{64}");

	private TemplateIndex() {
	}

	public static final class Entry {
		public final String slug, name, author, version, date, description, sha256;

		Entry(String slug, String name, String author, String version, String date, String description, String sha256) {
			this.slug = slug;
			this.name = name;
			this.author = author;
			this.version = version;
			this.date = date;
			this.description = description;
			this.sha256 = sha256;
		}
	}

	/** Invalid entries are skipped, so one bad row cannot hide the rest; a malformed document is an error. */
	public static List<Entry> parse(InputStream in) throws ShareException {
		Document doc;
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buf = new byte[8192];
			int n;
			while ((n = in.read(buf)) != -1) {
				out.write(buf, 0, n);
				if (out.size() > Limits.MAX_FILE_BYTES) {
					throw new ShareException(ShareException.Kind.TOO_LARGE, "Index too large");
				}
			}
			DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
			f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			f.setXIncludeAware(false);
			f.setExpandEntityReferences(false);
			doc = f.newDocumentBuilder().parse(new ByteArrayInputStream(out.toByteArray()));
		} catch (ShareException e) {
			throw e;
		} catch (Exception e) {
			throw new ShareException(ShareException.Kind.INVALID, "The template index is not valid XML");
		}
		List<Entry> result = new ArrayList<Entry>();
		Set<String> seen = new HashSet<String>();
		NodeList nl = doc.getElementsByTagName("template");
		for (int i = 0; i < nl.getLength() && result.size() < MAX_ENTRIES; i++) {
			Element e = (Element) nl.item(i);
			String slug;
			try {
				slug = Slug.fromFileName(e.getAttribute("file"));
			} catch (ShareException x) {
				continue;
			}
			String name = e.getAttribute("name"), version = e.getAttribute("version"), sha = e.getAttribute("sha256");
			String author = e.getAttribute("author"), date = e.getAttribute("date"), desc = e.getAttribute("description");
			if (name.isEmpty() || version.isEmpty() || !SHA.matcher(sha).matches() || !seen.add(slug)
					|| name.indexOf('<') >= 0 || author.indexOf('<') >= 0 || desc.indexOf('<') >= 0 || version.indexOf('<') >= 0) {
				continue;
			}
			result.add(new Entry(slug, name, author, version, date, desc, sha));
		}
		return result;
	}
}
