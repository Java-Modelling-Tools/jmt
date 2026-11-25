/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt.share;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Minimal JSON reader/quoter, enough for GitHub API responses. */
public final class Json {
	private static final int MAX_DEPTH = 50;

	private final String s;
	private int p;

	private Json(String s) {
		this.s = s;
	}

	public static Object parse(String text) throws ShareException {
		Json j = new Json(text);
		j.ws();
		Object v = j.value(0);
		j.ws();
		if (j.p != text.length()) {
			throw j.err();
		}
		return v;
	}

	@SuppressWarnings("unchecked")
	public static Map<String, Object> obj(Object o) {
		return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<String, Object>();
	}

	@SuppressWarnings("unchecked")
	public static List<Object> arr(Object o) {
		return o instanceof List ? (List<Object>) o : new ArrayList<Object>();
	}

	/** Value of key as a string, or null when absent or not a string. */
	public static String str(Object o, String key) {
		Object v = obj(o).get(key);
		return v instanceof String ? (String) v : null;
	}

	public static String quote(String t) {
		StringBuilder b = new StringBuilder("\"");
		for (int i = 0; i < t.length(); i++) {
			char c = t.charAt(i);
			switch (c) {
				case '"': b.append("\\\""); break;
				case '\\': b.append("\\\\"); break;
				case '\n': b.append("\\n"); break;
				case '\r': b.append("\\r"); break;
				case '\t': b.append("\\t"); break;
				default:
					if (c < 0x20) {
						b.append(String.format("\\u%04x", (int) c));
					} else {
						b.append(c);
					}
			}
		}
		return b.append('"').toString();
	}

	private ShareException err() {
		return new ShareException(ShareException.Kind.INVALID, "Malformed JSON at position " + p);
	}

	private void ws() {
		while (p < s.length() && Character.isWhitespace(s.charAt(p))) {
			p++;
		}
	}

	private Object value(int depth) throws ShareException {
		if (depth > MAX_DEPTH || p >= s.length()) {
			throw err();
		}
		char c = s.charAt(p);
		if (c == '{') {
			p++;
			Map<String, Object> m = new LinkedHashMap<String, Object>();
			ws();
			if (peek('}')) {
				return m;
			}
			do {
				ws();
				if (p >= s.length() || s.charAt(p) != '"') {
					throw err();
				}
				String k = string();
				ws();
				expect(':');
				ws();
				m.put(k, value(depth + 1));
				ws();
			} while (comma());
			expect('}');
			return m;
		}
		if (c == '[') {
			p++;
			List<Object> l = new ArrayList<Object>();
			ws();
			if (peek(']')) {
				return l;
			}
			do {
				ws();
				l.add(value(depth + 1));
				ws();
			} while (comma());
			expect(']');
			return l;
		}
		if (c == '"') {
			return string();
		}
		if (s.startsWith("true", p)) {
			p += 4;
			return Boolean.TRUE;
		}
		if (s.startsWith("false", p)) {
			p += 5;
			return Boolean.FALSE;
		}
		if (s.startsWith("null", p)) {
			p += 4;
			return null;
		}
		int st = p;
		while (p < s.length() && "+-0123456789.eE".indexOf(s.charAt(p)) >= 0) {
			p++;
		}
		try {
			return Double.valueOf(s.substring(st, p));
		} catch (NumberFormatException e) {
			p = st;
			throw err();
		}
	}

	private boolean peek(char c) {
		if (p < s.length() && s.charAt(p) == c) {
			p++;
			return true;
		}
		return false;
	}

	private boolean comma() {
		return peek(',');
	}

	private void expect(char c) throws ShareException {
		if (!peek(c)) {
			throw err();
		}
	}

	private String string() throws ShareException {
		p++;
		StringBuilder b = new StringBuilder();
		while (p < s.length()) {
			char c = s.charAt(p++);
			if (c == '"') {
				return b.toString();
			}
			if (c == '\\') {
				if (p >= s.length()) {
					throw err();
				}
				char e = s.charAt(p++);
				switch (e) {
					case 'n': b.append('\n'); break;
					case 't': b.append('\t'); break;
					case 'r': b.append('\r'); break;
					case 'b': b.append('\b'); break;
					case 'f': b.append('\f'); break;
					case 'u':
						if (p + 4 > s.length()) {
							throw err();
						}
						try {
							b.append((char) Integer.parseInt(s.substring(p, p + 4), 16));
						} catch (NumberFormatException x) {
							throw err();
						}
						p += 4;
						break;
					default: b.append(e);
				}
			} else {
				b.append(c);
			}
		}
		throw err();
	}
}
