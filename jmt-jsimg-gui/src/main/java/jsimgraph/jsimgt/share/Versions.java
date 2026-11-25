/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt.share;

/** Dotted numeric version comparison. */
public final class Versions {
	private Versions() {
	}

	public static int compare(String a, String b) {
		String[] x = a.split("\\."), y = b.split("\\.");
		for (int i = 0; i < Math.max(x.length, y.length); i++) {
			int c = Long.compare(seg(x, i), seg(y, i));
			if (c != 0) {
				return c;
			}
		}
		return 0;
	}

	private static long seg(String[] s, int i) {
		if (i >= s.length) {
			return 0;
		}
		try {
			return Long.parseLong(s[i].trim());
		} catch (NumberFormatException e) {
			return 0;
		}
	}
}
