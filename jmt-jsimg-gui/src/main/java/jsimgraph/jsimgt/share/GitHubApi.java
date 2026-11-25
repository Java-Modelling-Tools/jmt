/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt.share;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

import jsimgraph.jsimgt.JsimgtException;
import jsimgraph.jsimgt.JsimgtParser;
import jsimgraph.jsimgt.Limits;
import jsimgraph.jsimgt.TemplateSpec;

/** Submits a template to the community repo as a pull request from the user's fork. */
public final class GitHubApi {
	private final Http http;
	private final String api, owner, repo, token;
	private final GitHubDeviceFlow.Sleeper sleeper;

	public GitHubApi(Http http, String apiBase, String owner, String repo, String token, GitHubDeviceFlow.Sleeper sleeper) {
		this.http = http;
		this.api = apiBase;
		this.owner = owner;
		this.repo = repo;
		this.token = token;
		this.sleeper = sleeper;
	}

	private Map<String, String> headers() {
		Map<String, String> h = new HashMap<String, String>();
		h.put("Authorization", "Bearer " + token);
		h.put("Accept", "application/vnd.github+json");
		h.put("Content-Type", "application/json");
		return h;
	}

	/** Maps failures to ShareException; messages never include the token. */
	private Http.Response check(Http.Response r, String what, int... ok) throws ShareException {
		for (int s : ok) {
			if (r.status == s) {
				return r;
			}
		}
		String gh = "";
		try {
			String m = Json.str(Json.parse(r.body), "message");
			gh = m == null ? "" : ": " + m;
		} catch (ShareException e) {
			// non-JSON body: status alone is enough
		}
		if (r.status == 401) {
			throw new ShareException(ShareException.Kind.DENIED, "GitHub rejected the login (" + what + ")" + gh);
		}
		if ((r.status == 403 || r.status == 429) && "0".equals(r.headers.get("x-ratelimit-remaining"))) {
			throw new ShareException(ShareException.Kind.RATE_LIMIT, "GitHub rate limit reached; try again later");
		}
		throw new ShareException(ShareException.Kind.HTTP, what + " failed (HTTP " + r.status + ")" + gh);
	}

	/** @return the URL of the opened pull request */
	public String submit(File template, String slug, TemplateSpec.Meta meta, String branchSuffix) throws ShareException {
		return submit(template, slug, meta, branchSuffix, () -> false);
	}

	/** Like {@link #submit(File, String, TemplateSpec.Meta, String)}; stops with CANCELLED between steps once {@code cancelled} is true. */
	public String submit(File template, String slug, TemplateSpec.Meta meta, String branchSuffix, java.util.function.BooleanSupplier cancelled) throws ShareException {
		if (!Slug.valid(slug)) {
			throw new ShareException(ShareException.Kind.INVALID, "Invalid template name \"" + slug + "\"");
		}
		byte[] data;
		try {
			if (template.length() > Limits.MAX_FILE_BYTES) {
				throw new ShareException(ShareException.Kind.TOO_LARGE, "The template file is too large to share");
			}
			data = Files.readAllBytes(template.toPath());
		} catch (IOException e) {
			throw new ShareException(ShareException.Kind.INVALID, "Cannot read the template file");
		}
		try {
			JsimgtParser.parse(new ByteArrayInputStream(data));
		} catch (JsimgtException e) {
			throw new ShareException(ShareException.Kind.INVALID, "Not a valid template: " + e.getMessage());
		}

		String up = api + "/repos/" + owner + "/" + repo;
		String path = "templates/" + slug + ".jsimgt";
		String login = Json.str(Json.parse(check(http.get(api + "/user", headers()), "Reading your GitHub account", 200).body), "login");
		if (login == null) {
			throw new ShareException(ShareException.Kind.HTTP, "GitHub returned no user name");
		}
		stopIf(cancelled);
		String forkName = Json.str(Json.parse(check(http.post(up + "/forks", headers(), "{}"), "Forking " + owner + "/" + repo, 200, 202).body), "full_name");
		// GitHub names the fork differently when the user already has an unrelated repo of that name
		String fork = api + "/repos/" + (forkName != null && forkName.indexOf('/') > 0 ? forkName : login + "/" + repo);
		boolean ready = false;
		for (int i = 0; i < 10 && !ready; i++) {
			stopIf(cancelled);
			ready = http.get(fork, headers()).status == 200;
			if (!ready) {
				sleep(3000);
			}
		}
		if (!ready) {
			throw new ShareException(ShareException.Kind.HTTP, "Your fork is not ready yet; try again in a minute");
		}
		stopIf(cancelled);
		String base = Json.str(Json.obj(Json.parse(check(http.get(up + "/git/ref/heads/main", headers()), "Reading main", 200).body)).get("object"), "sha");
		if (base == null) {
			throw new ShareException(ShareException.Kind.HTTP, "GitHub returned no commit for main");
		}
		String branch = "add-" + slug + "-" + branchSuffix;
		Http.Response ref = http.post(fork + "/git/refs", headers(),
				"{\"ref\":" + Json.quote("refs/heads/" + branch) + ",\"sha\":" + Json.quote(base) + "}");
		stopIf(cancelled);
		if (ref.status == 422 && ref.body.contains("already exists")) {
			throw new ShareException(ShareException.Kind.EXISTS, "A branch named " + branch + " already exists in your fork");
		}
		check(ref, "Creating a branch", 201);

		String blobSha = null;
		boolean update = false;
		Http.Response cur = http.get(up + "/contents/" + path + "?ref=main", headers());
		if (cur.status == 200) {
			Object j = Json.parse(cur.body);
			blobSha = Json.str(j, "sha");
			String old = Json.str(j, "content");
			String oldVersion = null;
			try {
				byte[] ob = Base64.getMimeDecoder().decode(old == null ? "" : old);
				oldVersion = JsimgtParser.parse(new ByteArrayInputStream(ob)).meta().version;
			} catch (IllegalArgumentException | JsimgtException e) {
				// unreadable upstream file: treat as replaceable
			}
			if (oldVersion != null && Versions.compare(meta.version, oldVersion) <= 0) {
				throw new ShareException(ShareException.Kind.EXISTS, "\"" + slug + "\" is already published at version " + oldVersion
						+ "; raise the version in your file to propose an update");
			}
			update = true;
		} else if (cur.status != 404) {
			check(cur, "Looking for an existing template", 200);
		}

		String put = "{\"message\":" + Json.quote((update ? "Update " : "Add ") + slug + " " + meta.version) + ",\"content\":"
				+ Json.quote(Base64.getEncoder().encodeToString(data)) + ",\"branch\":" + Json.quote(branch)
				+ (blobSha != null && update ? ",\"sha\":" + Json.quote(blobSha) : "") + "}";
		stopIf(cancelled);
		check(http.put(fork + "/contents/" + path, headers(), put), "Uploading the template", 200, 201);

		String title = update ? "Update template: " + meta.name + " to " + meta.version : "Add template: " + meta.name;
		String body = "Submitted from JMT (JSIMgraph).\n\nName: " + meta.name + "\nAuthor: " + meta.author + "\nVersion: " + meta.version
				+ "\nDescription: " + meta.description + "\n";
		String pr = "{\"title\":" + Json.quote(title) + ",\"head\":" + Json.quote(login + ":" + branch) + ",\"base\":\"main\",\"body\":"
				+ Json.quote(body) + "}";
		stopIf(cancelled);
		String url = Json.str(Json.parse(check(http.post(up + "/pulls", headers(), pr), "Opening the pull request", 201).body), "html_url");
		if (url == null) {
			throw new ShareException(ShareException.Kind.HTTP, "GitHub returned no pull request link");
		}
		return url;
	}

	private static void stopIf(java.util.function.BooleanSupplier cancelled) throws ShareException {
		if (cancelled.getAsBoolean()) {
			throw new ShareException(ShareException.Kind.CANCELLED, "Sharing cancelled");
		}
	}

	private void sleep(long ms) throws ShareException {
		try {
			sleeper.sleep(ms);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new ShareException(ShareException.Kind.CANCELLED, "Cancelled");
		}
	}
}
