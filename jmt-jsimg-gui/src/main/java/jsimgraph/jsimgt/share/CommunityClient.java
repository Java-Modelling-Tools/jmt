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
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.Collections;
import java.util.List;

import jsimgraph.jsimgt.JsimgtException;
import jsimgraph.jsimgt.JsimgtParser;
import jsimgraph.jsimgt.Limits;

/** Fetches the community index and installs verified templates into the user's templates folder. */
public final class CommunityClient {
	public enum Status { NEW, INSTALLED, UPDATE }

	private final Http http;
	private final String indexUrl, templatesUrl;

	public CommunityClient(Http http, String indexUrl, String templatesUrl) {
		this.http = http;
		this.indexUrl = indexUrl;
		this.templatesUrl = templatesUrl;
	}

	public List<TemplateIndex.Entry> fetchIndex() throws ShareException {
		Http.Response r = http.get(indexUrl, Collections.<String, String> emptyMap());
		if (r.status != 200) {
			throw new ShareException(ShareException.Kind.HTTP, "The template index is unavailable (HTTP " + r.status + ")");
		}
		try {
			return TemplateIndex.parse(new ByteArrayInputStream(r.body.getBytes("UTF-8")));
		} catch (java.io.UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Downloads, verifies (sha256, size, parser) and atomically installs; leaves any existing file untouched on failure. */
	public File install(TemplateIndex.Entry e, File dir) throws ShareException {
		Http.Response r = http.get(templatesUrl + "/" + e.slug + ".jsimgt", Collections.<String, String> emptyMap());
		if (r.status != 200) {
			throw new ShareException(ShareException.Kind.HTTP, "Cannot download \"" + e.name + "\" (HTTP " + r.status + ")");
		}
		byte[] data;
		try {
			data = r.body.getBytes("UTF-8");
		} catch (java.io.UnsupportedEncodingException x) {
			throw new IllegalStateException(x);
		}
		if (data.length > Limits.MAX_FILE_BYTES) {
			throw new ShareException(ShareException.Kind.TOO_LARGE, "Template too large");
		}
		if (!sha256(data).equals(e.sha256)) {
			throw new ShareException(ShareException.Kind.INVALID, "\"" + e.name + "\" does not match its published checksum");
		}
		try {
			JsimgtParser.parse(new ByteArrayInputStream(data));
		} catch (JsimgtException x) {
			throw new ShareException(ShareException.Kind.INVALID, "\"" + e.name + "\" is not a valid template: " + x.getMessage());
		}
		try {
			dir.mkdirs();
			File target = new File(dir, e.slug + ".jsimgt");
			File tmp = File.createTempFile("jsimgt-dl", ".tmp", dir);
			try {
				Files.write(tmp.toPath(), data);
				Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
			} finally {
				tmp.delete();
			}
			return target;
		} catch (IOException x) {
			throw new ShareException(ShareException.Kind.INVALID, "Cannot write the template: " + x.getMessage());
		}
	}

	/** Reinstalls the given local templates that have a newer version in the index; returns how many were updated. */
	public int updateInstalled(java.util.Collection<String> slugs, File dir) throws ShareException {
		int n = 0;
		for (TemplateIndex.Entry e : fetchIndex()) {
			if (slugs.contains(e.slug) && status(e, dir) == Status.UPDATE) {
				install(e, dir);
				n++;
			}
		}
		return n;
	}

	public static Status status(TemplateIndex.Entry e, File dir) {
		File f = new File(dir, e.slug + ".jsimgt");
		if (!f.isFile()) {
			return Status.NEW;
		}
		try (InputStream in = new FileInputStream(f)) {
			String v = JsimgtParser.parse(in).meta().version;
			return Versions.compare(v, e.version) >= 0 ? Status.INSTALLED : Status.UPDATE;
		} catch (Exception x) {
			return Status.UPDATE;
		}
	}

	static String sha256(byte[] d) {
		try {
			StringBuilder s = new StringBuilder();
			for (byte b : MessageDigest.getInstance("SHA-256").digest(d)) {
				s.append(String.format("%02x", b));
			}
			return s.toString();
		} catch (java.security.NoSuchAlgorithmException x) {
			throw new IllegalStateException(x);
		}
	}
}
