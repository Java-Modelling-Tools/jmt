package jsimgraph.jsimgt.share;

import static org.junit.Assert.*;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.sun.net.httpserver.HttpServer;

public class GitHubDeviceFlowTest {
	private HttpServer server;
	private String base;
	private final LinkedList<String> tokenReplies = new LinkedList<String>();
	private final List<String> requests = new ArrayList<String>();
	private final List<Long> sleeps = new ArrayList<Long>();
	private int tokenStatus = 200;

	@Before
	public void up() throws Exception {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/login/device/code", ex -> {
			requests.add("code " + body(ex.getRequestBody()));
			reply(ex, 200, "{\"device_code\":\"DEV123\",\"user_code\":\"AB-CD\",\"verification_uri\":\"https://github.com/login/device\",\"expires_in\":900,\"interval\":5}");
		});
		server.createContext("/login/oauth/access_token", ex -> {
			requests.add("token " + body(ex.getRequestBody()));
			reply(ex, tokenStatus, tokenReplies.isEmpty() ? "{\"error\":\"authorization_pending\"}" : tokenReplies.removeFirst());
		});
		server.start();
		base = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	@After
	public void down() {
		server.stop(0);
	}

	private static String body(InputStream in) throws java.io.IOException {
		ByteArrayOutputStream o = new ByteArrayOutputStream();
		byte[] b = new byte[2048];
		int n;
		while ((n = in.read(b)) > 0) {
			o.write(b, 0, n);
		}
		return o.toString("UTF-8");
	}

	private static void reply(com.sun.net.httpserver.HttpExchange ex, int st, String s) throws java.io.IOException {
		byte[] r = s.getBytes("UTF-8");
		ex.sendResponseHeaders(st, r.length);
		ex.getResponseBody().write(r);
		ex.close();
	}

	private GitHubDeviceFlow flow() {
		return new GitHubDeviceFlow(new Http(true), base, "CID", ms -> sleeps.add(ms));
	}

	private static String err(ShareException e) {
		return e.getMessage();
	}

	@Test
	public void startAndSuccessAfterPending() throws Exception {
		tokenReplies.addAll(Arrays.asList("{\"error\":\"authorization_pending\"}", "{\"error\":\"authorization_pending\"}", "{\"access_token\":\"gho_SECRET\"}"));
		GitHubDeviceFlow f = flow();
		GitHubDeviceFlow.Code c = f.start();
		assertEquals("AB-CD", c.userCode);
		assertEquals("https://github.com/login/device", c.verificationUri);
		assertTrue(requests.get(0).contains("client_id=CID") && requests.get(0).contains("scope=public_repo"));
		assertEquals("gho_SECRET", f.awaitToken(c, () -> false));
		assertEquals(Arrays.asList(5000L, 5000L, 5000L), sleeps);
		assertTrue(requests.get(1).contains("device_code=DEV123"));
		assertTrue(requests.get(1).contains("grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Adevice_code"));
	}

	@Test
	public void slowDownAddsFive() throws Exception {
		tokenReplies.addAll(Arrays.asList("{\"error\":\"slow_down\"}", "{\"access_token\":\"t\"}"));
		GitHubDeviceFlow f = flow();
		f.awaitToken(f.start(), () -> false);
		assertEquals(Arrays.asList(5000L, 10000L), sleeps);
	}

	@Test
	public void deniedAndExpired() throws Exception {
		tokenReplies.add("{\"error\":\"access_denied\"}");
		GitHubDeviceFlow f = flow();
		GitHubDeviceFlow.Code c = f.start();
		try {
			f.awaitToken(c, () -> false);
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.DENIED, e.kind);
			assertFalse(err(e).contains("DEV123"));
		}
		tokenReplies.add("{\"error\":\"expired_token\"}");
		try {
			f.awaitToken(c, () -> false);
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.EXPIRED, e.kind);
		}
	}

	@Test
	public void cancelStopsPolling() throws Exception {
		GitHubDeviceFlow f = flow();
		final int[] polls = { 0 };
		try {
			f.awaitToken(f.start(), () -> polls[0]++ >= 1);
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.CANCELLED, e.kind);
		}
		assertEquals(1, requests.size() - 1);
	}

	@Test
	public void localExpiry() throws Exception {
		GitHubDeviceFlow f = flow();
		try {
			f.awaitToken(f.start(), () -> false); // endless pending, 5 s steps, 900 s limit
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.EXPIRED, e.kind);
		}
		assertEquals(180, sleeps.size());
	}

	@Test
	public void serverErrorAndGarbage() throws Exception {
		tokenStatus = 500;
		tokenReplies.add("oops");
		GitHubDeviceFlow f = flow();
		try {
			f.awaitToken(f.start(), () -> false);
			fail();
		} catch (ShareException e) {
			assertTrue(e.kind == ShareException.Kind.HTTP || e.kind == ShareException.Kind.INVALID);
		}
	}
}
