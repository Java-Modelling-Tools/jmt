package jsimgraph.jsimgt.share;

import static org.junit.Assert.*;

import java.io.InputStream;
import java.net.InetSocketAddress;
import java.util.Collections;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.sun.net.httpserver.HttpServer;

public class HttpTest {
	private HttpServer server;
	private String base;
	private String lastBody;

	@Before
	public void up() throws Exception {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/ok", ex -> {
			InputStream in = ex.getRequestBody();
			byte[] b = new byte[4096];
			int n = in.read(b);
			lastBody = n > 0 ? new String(b, 0, n, "UTF-8") : "";
			ex.getResponseHeaders().add("X-Thing", "v");
			byte[] r = "hello".getBytes("UTF-8");
			ex.sendResponseHeaders(200, r.length);
			ex.getResponseBody().write(r);
			ex.close();
		});
		server.createContext("/404", ex -> {
			ex.sendResponseHeaders(404, -1);
			ex.close();
		});
		server.createContext("/big", ex -> {
			byte[] r = new byte[1024 * 1024 + 1];
			ex.sendResponseHeaders(200, r.length);
			ex.getResponseBody().write(r);
			ex.close();
		});
		server.start();
		base = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	@After
	public void down() {
		server.stop(0);
	}

	@Test
	public void getAndPost() throws Exception {
		Http h = new Http(true);
		Http.Response r = h.get(base + "/ok", Collections.<String, String> emptyMap());
		assertEquals(200, r.status);
		assertEquals("hello", r.body);
		assertEquals("v", r.headers.get("x-thing"));
		h.post(base + "/ok", Collections.<String, String> emptyMap(), "a=b");
		assertEquals("a=b", lastBody);
		assertEquals(404, h.get(base + "/404", Collections.<String, String> emptyMap()).status);
	}

	@Test
	public void tooLarge() {
		try {
			new Http(true).get(base + "/big", Collections.<String, String> emptyMap());
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.TOO_LARGE, e.kind);
		}
	}

	@Test
	public void insecureRejected() {
		try {
			new Http(false).get(base + "/ok", Collections.<String, String> emptyMap());
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.INVALID, e.kind);
		}
	}

	@Test
	public void offline() {
		server.stop(0);
		try {
			new Http(true).get(base + "/ok", Collections.<String, String> emptyMap());
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.OFFLINE, e.kind);
		}
	}
}
