/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tiny expression evaluator for .jsimgt files. Grammar (nothing else is accepted):
 * <pre>
 * int  := term (('+'|'-') term)*      term := atom ('*' atom)*      atom := integer | ${name}
 * bool := operand ('=' | '!=') operand      operand := ${name} | word | int
 * </pre>
 * No scripting engine and no reflection are involved.
 */
public final class Expr {

	private static final Pattern VAR = Pattern.compile("\\$\\{([A-Za-z][A-Za-z0-9_]*)\\}");
	private static final Pattern WORD = Pattern.compile("[A-Za-z][A-Za-z0-9_]*");

	private final String src;
	private final Map<String, String> vars;
	private int pos;

	private Expr(String src, Map<String, String> vars) {
		this.src = src;
		this.vars = vars;
	}

	public static int evalInt(String expr, Map<String, String> vars) throws JsimgtException {
		Expr p = new Expr(expr, vars);
		int v = p.sum();
		p.skip();
		if (p.pos != expr.length()) {
			throw p.bad();
		}
		return v;
	}

	public static boolean evalBool(String test, Map<String, String> vars) throws JsimgtException {
		boolean neq = test.contains("!=");
		int i = test.indexOf(neq ? "!=" : "=");
		if (i < 0 || test.indexOf('=', i + (neq ? 2 : 1)) >= 0) {
			throw new JsimgtException("Invalid expression: '" + test + "'");
		}
		String l = operand(test.substring(0, i).trim(), vars), r = operand(test.substring(i + (neq ? 2 : 1)).trim(), vars);
		return neq != l.equals(r);
	}

	/** Replaces every ${name} in text with its value. */
	public static String interpolate(String text, Map<String, String> vars) throws JsimgtException {
		Matcher m = VAR.matcher(text);
		StringBuffer sb = new StringBuffer();
		while (m.find()) {
			m.appendReplacement(sb, Matcher.quoteReplacement(lookup(m.group(1), vars)));
		}
		m.appendTail(sb);
		return sb.toString();
	}

	private static String operand(String s, Map<String, String> vars) throws JsimgtException {
		Matcher m = VAR.matcher(s);
		String v = m.matches() ? lookup(m.group(1), vars) : WORD.matcher(s).matches() ? s : Integer.toString(evalInt(s, vars));
		try {
			return Integer.toString(Integer.parseInt(v.trim()));
		} catch (NumberFormatException e) {
			return v;
		}
	}

	private static String lookup(String name, Map<String, String> vars) throws JsimgtException {
		String v = vars.get(name);
		if (v == null) {
			throw new JsimgtException("Unknown variable '" + name + "' in expression");
		}
		return v;
	}

	private int sum() throws JsimgtException {
		long v = product();
		for (;;) {
			skip();
			if (peek('+')) {
				pos++;
				v = check(v + product());
			} else if (peek('-')) {
				pos++;
				v = check(v - product());
			} else {
				return (int) v;
			}
		}
	}

	private long product() throws JsimgtException {
		long v = atom();
		for (;;) {
			skip();
			if (!peek('*')) {
				return v;
			}
			pos++;
			v = check(v * atom());
		}
	}

	private long atom() throws JsimgtException {
		skip();
		Matcher m = VAR.matcher(src);
		if (m.find(pos) && m.start() == pos) {
			pos = m.end();
			String name = m.group(1), v = lookup(name, vars);
			try {
				return Integer.parseInt(v.trim());
			} catch (NumberFormatException e) {
				throw new JsimgtException("Variable '" + name + "' is not a number: '" + v + "'");
			}
		}
		int start = pos;
		while (pos < src.length() && Character.isDigit(src.charAt(pos))) {
			pos++;
		}
		if (start == pos) {
			throw bad();
		}
		return check(Long.parseLong(src.substring(start, pos)));
	}

	private static long check(long v) throws JsimgtException {
		if (v > Integer.MAX_VALUE || v < Integer.MIN_VALUE) {
			throw new JsimgtException("Number too large in expression");
		}
		return v;
	}

	private boolean peek(char c) {
		return pos < src.length() && src.charAt(pos) == c;
	}

	private void skip() {
		while (pos < src.length() && src.charAt(pos) == ' ') {
			pos++;
		}
	}

	private JsimgtException bad() {
		return new JsimgtException("Invalid expression: '" + src + "'");
	}
}
