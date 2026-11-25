/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt.share;

/** Failure in the template sharing/community code; the message is meant for the user and never contains secrets. */
public class ShareException extends Exception {
	private static final long serialVersionUID = 1L;

	public enum Kind { OFFLINE, HTTP, DENIED, EXPIRED, RATE_LIMIT, EXISTS, TOO_LARGE, INVALID, CANCELLED }

	public final Kind kind;

	public ShareException(Kind kind, String msg) {
		super(msg);
		this.kind = kind;
	}
}
