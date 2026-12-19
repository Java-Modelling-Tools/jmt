/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt.share;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

/** GitHub OAuth device flow (no client secret). The token is returned to the caller and kept nowhere else. */
public final class GitHubDeviceFlow {
	public interface Sleeper {
		void sleep(long millis) throws InterruptedException;
	}

	public static final class Code {
		public final String userCode, verificationUri, deviceCode;
		public final int expiresIn, interval;

		Code(String userCode, String verificationUri, String deviceCode, int expiresIn, int interval) {
			this.userCode = userCode;
			this.verificationUri = verificationUri;
			this.deviceCode = deviceCode;
			this.expiresIn = expiresIn;
			this.interval = interval;
		}
	}

	private final Http http;
	private final String base, clientId;
	private final Sleeper sleeper;

	public GitHubDeviceFlow(Http http, String githubBase, String clientId, Sleeper sleeper) {
		this.http = http;
		this.base = githubBase;
		this.clientId = clientId;
		this.sleeper = sleeper;
	}

	private static Map<String, String> headers() {
		Map<String, String> h = new HashMap<String, String>();
		h.put("Accept", "application/json");
		h.put("Content-Type", "application/x-www-form-urlencoded");
		return h;
	}

	private static String enc(String s) {
		try {
			return URLEncoder.encode(s, "UTF-8");
		} catch (UnsupportedEncodingException e) {
			throw new IllegalStateException(e);
		}
	}

	public Code start() throws ShareException {
		Http.Response r = http.post(base + "/login/device/code", headers(), "client_id=" + enc(clientId) + "&scope=public_repo");
		Object j = r.status == 200 ? Json.parse(r.body) : null;
		String dc = Json.str(j, "device_code"), uc = Json.str(j, "user_code"), uri = Json.str(j, "verification_uri");
		if (dc == null || uc == null || uri == null) {
			throw new ShareException(ShareException.Kind.HTTP, "GitHub did not start the login (HTTP " + r.status + ")");
		}
		return new Code(uc, uri, dc, num(Json.obj(j).get("expires_in"), 900), num(Json.obj(j).get("interval"), 5));
	}

	private static int num(Object o, int dflt) {
		return o instanceof Double ? ((Double) o).intValue() : dflt;
	}

	public String awaitToken(Code c, BooleanSupplier cancelled) throws ShareException {
		long interval = c.interval;
		long waited = 0;
		String body = "client_id=" + enc(clientId) + "&device_code=" + enc(c.deviceCode)
				+ "&grant_type=" + enc("urn:ietf:params:oauth:grant-type:device_code");
		while (true) {
			if (cancelled.getAsBoolean()) {
				throw new ShareException(ShareException.Kind.CANCELLED, "Login cancelled");
			}
			if (waited >= c.expiresIn) {
				throw new ShareException(ShareException.Kind.EXPIRED, "The login code expired; start again");
			}
			try {
				sleeper.sleep(interval * 1000);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new ShareException(ShareException.Kind.CANCELLED, "Login cancelled");
			}
			waited += interval;
			Http.Response r = http.post(base + "/login/oauth/access_token", headers(), body);
			Object j = Json.parse(r.body);
			String token = Json.str(j, "access_token");
			if (token != null) {
				return token;
			}
			String error = Json.str(j, "error");
			if ("authorization_pending".equals(error)) {
				continue;
			} else if ("slow_down".equals(error)) {
				interval += 5;
			} else if ("access_denied".equals(error)) {
				throw new ShareException(ShareException.Kind.DENIED, "Login denied on GitHub");
			} else if ("expired_token".equals(error)) {
				throw new ShareException(ShareException.Kind.EXPIRED, "The login code expired; start again");
			} else {
				throw new ShareException(ShareException.Kind.HTTP, "Unexpected login response (HTTP " + r.status + ")");
			}
		}
	}
}
