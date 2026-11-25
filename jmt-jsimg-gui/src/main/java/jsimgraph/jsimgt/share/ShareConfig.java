/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt.share;

/** Fixed endpoints and identifiers of the community template repository. */
public final class ShareConfig {
	private ShareConfig() {
	}

	/** Public OAuth App client id (device flow needs no secret). */
	public static final String CLIENT_ID = "Ov23lis3ej9iibldWPKt";
	public static final String OWNER = "danieledipompeo";
	public static final String REPO = "jmt-templates";
	public static final String INDEX_URL = "https://danieledipompeo.github.io/jmt-templates/index.xml";
	public static final String TEMPLATES_URL = "https://danieledipompeo.github.io/jmt-templates/templates";
	public static final String API_BASE = "https://api.github.com";
	public static final String GITHUB_BASE = "https://github.com";
}
