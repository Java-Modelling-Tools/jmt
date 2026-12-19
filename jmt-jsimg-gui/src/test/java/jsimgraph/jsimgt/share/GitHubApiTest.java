package jsimgraph.jsimgt.share;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.sun.net.httpserver.HttpServer;

import jsimgraph.jsimgt.JsimgtParser;
import jsimgraph.jsimgt.TemplateSpec;

public class GitHubApiTest {
	private static final String TOKEN = "gho_TOPSECRET";
	private HttpServer server;
	private String base;
	private final Map<String, LinkedList<Object[]>> routes = new HashMap<String, LinkedList<Object[]>>();
	private final List<String> log = new ArrayList<String>();
	private final List<String> bodies = new ArrayList<String>();
	private final List<Long> sleeps = new ArrayList<Long>();
	private String text;
	private File file;
	private TemplateSpec.Meta meta;

	private void route(String key, int status, String body, String... hdr) {
		LinkedList<Object[]> q = routes.get(key);
		if (q == null) {
			q = new LinkedList<Object[]>();
			routes.put(key, q);
		}
		q.add(new Object[] { status, body, hdr });
	}

	@Before
	public void up() throws Exception {
		byte[] b = CommunityClientTest.resource("Parallel");
		text = new String(b, "UTF-8");
		file = File.createTempFile("par", ".jsimgt");
		Files.write(file.toPath(), b);
		meta = JsimgtParser.parse(new ByteArrayInputStream(b)).meta();
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", ex -> {
			String key = ex.getRequestMethod() + " " + ex.getRequestURI().getPath();
			log.add(key);
			bodies.add(read(ex.getRequestBody()));
			LinkedList<Object[]> q = routes.get(key);
			Object[] r = q == null ? new Object[] { 404, "{\"message\":\"Not Found\"}", new String[0] }
					: (q.size() > 1 ? q.removeFirst() : q.getFirst());
			String[] h = (String[]) r[2];
			for (int i = 0; i + 1 < h.length; i += 2) {
				ex.getResponseHeaders().add(h[i], h[i + 1]);
			}
			assertEquals("Bearer " + TOKEN, ex.getRequestHeaders().getFirst("Authorization"));
			byte[] out = ((String) r[1]).getBytes("UTF-8");
			ex.sendResponseHeaders((Integer) r[0], out.length);
			ex.getResponseBody().write(out);
			ex.close();
		});
		server.start();
		base = "http://127.0.0.1:" + server.getAddress().getPort();
		route("GET /user", 200, "{\"login\":\"bob\"}");
		route("POST /repos/danieledipompeo/jmt-templates/forks", 202, "{}");
		route("GET /repos/bob/jmt-templates", 200, "{}");
		route("GET /repos/danieledipompeo/jmt-templates/git/ref/heads/main", 200, "{\"object\":{\"sha\":\"BASE\"}}");
		route("POST /repos/bob/jmt-templates/git/refs", 201, "{}");
		route("PUT /repos/bob/jmt-templates/contents/templates/par.jsimgt", 201, "{}");
		route("POST /repos/danieledipompeo/jmt-templates/pulls", 201, "{\"html_url\":\"https://github.com/danieledipompeo/jmt-templates/pull/7\"}");
	}

	@After
	public void down() {
		server.stop(0);
	}

	private static String read(InputStream in) throws IOException {
		ByteArrayOutputStream o = new ByteArrayOutputStream();
		byte[] b = new byte[4096];
		int n;
		while ((n = in.read(b)) > 0) {
			o.write(b, 0, n);
		}
		return o.toString("UTF-8");
	}

	private GitHubApi api() {
		return new GitHubApi(new Http(true), base, "danieledipompeo", "jmt-templates", TOKEN, ms -> sleeps.add(ms));
	}

	private static final String CONTENTS = "GET /repos/danieledipompeo/jmt-templates/contents/templates/par.jsimgt";

	private String upstream(String version) throws Exception {
		String t = text.replace("version=\"" + meta.version + "\"", "version=\"" + version + "\"");
		String b64 = Base64.getMimeEncoder().encodeToString(t.getBytes("UTF-8"));
		return "{\"sha\":\"BLOB\",\"content\":" + Json.quote(b64) + "}";
	}

	@Test
	public void newTemplateHappyPath() throws Exception {
		String url = api().submit(file, "par", meta, "202611251200");
		assertEquals("https://github.com/danieledipompeo/jmt-templates/pull/7", url);
		int ref = log.indexOf("POST /repos/bob/jmt-templates/git/refs");
		assertTrue(log.indexOf("GET /user") < log.indexOf("POST /repos/danieledipompeo/jmt-templates/forks"));
		assertTrue(log.indexOf("POST /repos/danieledipompeo/jmt-templates/forks") < ref);
		assertTrue(ref < log.indexOf("PUT /repos/bob/jmt-templates/contents/templates/par.jsimgt"));
		assertTrue(log.indexOf("PUT /repos/bob/jmt-templates/contents/templates/par.jsimgt") < log.indexOf("POST /repos/danieledipompeo/jmt-templates/pulls"));
		assertTrue(bodies.get(ref).contains("refs/heads/add-par-202611251200") && bodies.get(ref).contains("\"sha\":\"BASE\""));
		String put = bodies.get(log.indexOf("PUT /repos/bob/jmt-templates/contents/templates/par.jsimgt"));
		Map<String, Object> pj = Json.obj(Json.parse(put));
		assertArrayEquals(Files.readAllBytes(file.toPath()), Base64.getMimeDecoder().decode(Json.str(pj, "content")));
		assertNull(pj.get("sha"));
		assertEquals("add-par-202611251200", Json.str(pj, "branch"));
		String pr = bodies.get(log.indexOf("POST /repos/danieledipompeo/jmt-templates/pulls"));
		assertTrue(pr.contains("\"head\":\"bob:add-par-202611251200\"") && pr.contains("\"base\":\"main\""));
	}

	@Test
	public void waitsForFork() throws Exception {
		routes.get("GET /repos/bob/jmt-templates").clear();
		route("GET /repos/bob/jmt-templates", 404, "{}");
		route("GET /repos/bob/jmt-templates", 404, "{}");
		route("GET /repos/bob/jmt-templates", 200, "{}");
		api().submit(file, "par", meta, "s");
		assertEquals(2, sleeps.size());
		assertEquals(3000L, (long) sleeps.get(0));
	}

	@Test
	public void higherVersionIsUpdateWithSha() throws Exception {
		route(CONTENTS, 200, upstream("1.0"));
		api().submit(file, "par", meta, "s");
		String put = bodies.get(log.indexOf("PUT /repos/bob/jmt-templates/contents/templates/par.jsimgt"));
		assertEquals("BLOB", Json.str(Json.parse(put), "sha"));
		assertTrue(bodies.get(log.indexOf("POST /repos/danieledipompeo/jmt-templates/pulls")).contains("Update template"));
	}

	@Test
	public void sameVersionRefused() throws Exception {
		route(CONTENTS, 200, upstream(meta.version));
		try {
			api().submit(file, "par", meta, "s");
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.EXISTS, e.kind);
		}
		assertFalse(log.contains("PUT /repos/bob/jmt-templates/contents/templates/par.jsimgt"));
	}

	@Test
	public void branchExists() throws Exception {
		routes.get("POST /repos/bob/jmt-templates/git/refs").clear();
		route("POST /repos/bob/jmt-templates/git/refs", 422, "{\"message\":\"Reference already exists\"}");
		try {
			api().submit(file, "par", meta, "s");
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.EXISTS, e.kind);
		}
	}

	@Test
	public void unauthorizedAndRateLimit() throws Exception {
		routes.get("GET /user").clear();
		route("GET /user", 401, "{\"message\":\"Bad credentials\"}");
		try {
			api().submit(file, "par", meta, "s");
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.DENIED, e.kind);
			assertFalse(e.getMessage().contains(TOKEN));
		}
		routes.get("GET /user").clear();
		route("GET /user", 403, "{\"message\":\"API rate limit exceeded\"}", "X-RateLimit-Remaining", "0");
		try {
			api().submit(file, "par", meta, "s");
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.RATE_LIMIT, e.kind);
			assertFalse(e.getMessage().contains(TOKEN));
		}
	}

	@Test
	public void tooLargeMakesNoRequest() throws Exception {
		File big = File.createTempFile("big", ".jsimgt");
		Files.write(big.toPath(), new byte[1024 * 1024 + 1]);
		try {
			api().submit(big, "par", meta, "s");
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.TOO_LARGE, e.kind);
		}
		assertTrue(log.isEmpty());
	}

	@Test
	public void badSlugAndNonTemplate() throws Exception {
		try {
			api().submit(file, "Bad_Slug", meta, "s");
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.INVALID, e.kind);
		}
		File junk = File.createTempFile("junk", ".jsimgt");
		Files.write(junk.toPath(), "<x/>".getBytes("UTF-8"));
		try {
			api().submit(junk, "par", meta, "s");
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.INVALID, e.kind);
		}
		assertTrue(log.isEmpty());
	}

	@Test
	public void cancelBetweenStepsStopsBeforeUpload() throws Exception {
		final int[] polls = { 0 };
		try {
			api().submit(file, "par", meta, "s", () -> ++polls[0] > 3);
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.CANCELLED, e.kind);
		}
		assertFalse(log.contains("PUT /repos/bob/jmt-templates/contents/templates/par.jsimgt"));
		assertFalse(log.contains("POST /repos/danieledipompeo/jmt-templates/pulls"));
	}

	@Test
	public void renamedForkIsUsed() throws Exception {
		routes.get("POST /repos/danieledipompeo/jmt-templates/forks").clear();
		route("POST /repos/danieledipompeo/jmt-templates/forks", 202, "{\"full_name\":\"bob/jmt-templates-1\"}");
		route("GET /repos/bob/jmt-templates-1", 200, "{}");
		route("POST /repos/bob/jmt-templates-1/git/refs", 201, "{}");
		route("PUT /repos/bob/jmt-templates-1/contents/templates/par.jsimgt", 201, "{}");
		api().submit(file, "par", meta, "s");
		assertTrue(log.contains("PUT /repos/bob/jmt-templates-1/contents/templates/par.jsimgt"));
		assertFalse(log.contains("PUT /repos/bob/jmt-templates/contents/templates/par.jsimgt"));
	}

	@Test
	public void unrelated422IsNotReportedAsExisting() throws Exception {
		routes.get("POST /repos/bob/jmt-templates/git/refs").clear();
		route("POST /repos/bob/jmt-templates/git/refs", 422, "{\"message\":\"Object does not exist\"}");
		try {
			api().submit(file, "par", meta, "s");
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.HTTP, e.kind);
		}
	}
}
