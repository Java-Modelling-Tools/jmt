/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt.share;

import java.util.regex.Pattern;

/** Template identifiers: the file name without extension, restricted to a safe alphabet. */
public final class Slug {
	private static final Pattern P = Pattern.compile("[a-z0-9][a-z0-9-]{0,63}");
	private static final String EXT = ".jsimgt";

	private Slug() {
	}

	public static boolean valid(String s) {
		return s != null && P.matcher(s).matches();
	}

	public static String fromFileName(String f) throws ShareException {
		if (f == null || !f.endsWith(EXT) || !valid(f.substring(0, f.length() - EXT.length()))) {
			throw new ShareException(ShareException.Kind.INVALID,
					"Template file names must be lower-case letters, digits and '-' followed by " + EXT);
		}
		return f.substring(0, f.length() - EXT.length());
	}
}
