/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt;

/** Error in a .jsimgt file or in the values given to it; the message is meant for the user. */
public class JsimgtException extends Exception {
	private static final long serialVersionUID = 1L;

	public JsimgtException(String msg) {
		super(msg);
	}

	public JsimgtException(String msg, Throwable cause) {
		super(msg, cause);
	}
}
