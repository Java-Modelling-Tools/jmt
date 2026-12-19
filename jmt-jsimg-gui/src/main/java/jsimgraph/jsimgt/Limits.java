/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt;

/** Hard limits applied to every .jsimgt file and expansion. */
public final class Limits {
	public static final int MAX_STATIONS = 2000;
	public static final int MAX_EDGES = 20000;
	public static final int MAX_CONNECTS = 1000;
	public static final int MAX_FIELDS = 200;
	public static final int MAX_FILE_BYTES = 1024 * 1024;
	public static final int MAX_IMAGE_BYTES = 256 * 1024;
	public static final int MAX_NESTING = 4;

	private Limits() {
	}
}
