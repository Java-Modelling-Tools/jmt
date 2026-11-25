/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt.share;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jsimgraph.jsimgt.Limits;

/** Small blocking HTTP client: HTTPS only (unless built for tests), size-capped bodies, bounded redirects. */
public final class Http {
	private static final int MAX_REDIRECTS = 5;

	public static final class Response {
		public final int status;
		public final String body;
		/** Lower-case header names. */
		public final Map<String, String> headers;

		Response(int status, String body, Map<String, String> headers) {
			this.status = status;
			this.body = body;
			this.headers = headers;
		}
	}

	private final boolean allowInsecure;

	public Http(boolean allowInsecure) {
		this.allowInsecure = allowInsecure;
	}

	public Response get(String url, Map<String, String> headers) throws ShareException {
		return send("GET", url, headers, null);
	}

	public Response post(String url, Map<String, String> headers, String body) throws ShareException {
		return send("POST", url, headers, body);
	}

	public Response put(String url, Map<String, String> headers, String body) throws ShareException {
		return send("PUT", url, headers, body);
	}

	private Response send(String method, String url, Map<String, String> headers, String body) throws ShareException {
		for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
			if (!allowInsecure && !url.startsWith("https://")) {
				throw new ShareException(ShareException.Kind.INVALID, "Refusing non-HTTPS URL");
			}
			HttpURLConnection c = null;
			try {
				c = (HttpURLConnection) new URL(url).openConnection();
				c.setInstanceFollowRedirects(false);
				c.setConnectTimeout(10000);
				c.setReadTimeout(20000);
				c.setRequestMethod(method);
				c.setRequestProperty("User-Agent", "JMT-JSIMgraph");
				for (Map.Entry<String, String> h : headers.entrySet()) {
					c.setRequestProperty(h.getKey(), h.getValue());
				}
				if (body != null) {
					c.setDoOutput(true);
					byte[] b = body.getBytes("UTF-8");
					c.setFixedLengthStreamingMode(b.length);
					OutputStream o = c.getOutputStream();
					o.write(b);
					o.close();
				}
				int st = c.getResponseCode();
				if (st >= 300 && st < 400 && c.getHeaderField("Location") != null) {
					url = new URL(new URL(url), c.getHeaderField("Location")).toString();
					method = "GET";
					body = null;
					continue;
				}
				InputStream in = st >= 400 ? c.getErrorStream() : c.getInputStream();
				String text = in == null ? "" : read(in);
				Map<String, String> hs = new HashMap<String, String>();
				for (Map.Entry<String, List<String>> e : c.getHeaderFields().entrySet()) {
					if (e.getKey() != null && !e.getValue().isEmpty()) {
						hs.put(e.getKey().toLowerCase(), e.getValue().get(0));
					}
				}
				return new Response(st, text, hs);
			} catch (IOException e) {
				throw new ShareException(ShareException.Kind.OFFLINE, "Cannot reach the server: " + e.getClass().getSimpleName());
			} finally {
				if (c != null) {
					c.disconnect();
				}
			}
		}
		throw new ShareException(ShareException.Kind.HTTP, "Too many redirects");
	}

	private static String read(InputStream in) throws IOException, ShareException {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buf = new byte[8192];
			int n;
			while ((n = in.read(buf)) > 0) {
				out.write(buf, 0, n);
				if (out.size() > Limits.MAX_FILE_BYTES) {
					throw new ShareException(ShareException.Kind.TOO_LARGE, "Response too large");
				}
			}
			return out.toString("UTF-8");
		} finally {
			in.close();
		}
	}
}
