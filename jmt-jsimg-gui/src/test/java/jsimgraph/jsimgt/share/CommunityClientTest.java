package jsimgraph.jsimgt.share;

import static org.junit.Assert.*;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.sun.net.httpserver.HttpServer;

public class CommunityClientTest {
	private HttpServer server;
	private String base;
	private final Map<String, byte[]> files = new HashMap<String, byte[]>();
	private File dir;
	private byte[] parallel;

	static byte[] resource(String n) throws Exception {
		InputStream in = CommunityClientTest.class.getResourceAsStream("/jsimgraph/jsimgt/examples/" + n + ".jsimgt");
		ByteArrayOutputStream o = new ByteArrayOutputStream();
		byte[] b = new byte[4096];
		int k;
		while ((k = in.read(b)) > 0) {
			o.write(b, 0, k);
		}
		return o.toByteArray();
	}

	static String sha(byte[] d) throws Exception {
		StringBuilder s = new StringBuilder();
		for (byte x : MessageDigest.getInstance("SHA-256").digest(d)) {
			s.append(String.format("%02x", x));
		}
		return s.toString();
	}

	@Before
	public void up() throws Exception {
		parallel = resource("Parallel");
		dir = Files.createTempDirectory("tpl").toFile();
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", ex -> {
			byte[] r = files.get(ex.getRequestURI().getPath());
			if (r == null) {
				ex.sendResponseHeaders(404, -1);
			} else {
				ex.sendResponseHeaders(200, r.length);
				ex.getResponseBody().write(r);
			}
			ex.close();
		});
		server.start();
		base = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	@After
	public void down() {
		server.stop(0);
	}

	private CommunityClient client() {
		return new CommunityClient(new Http(true), base + "/index.xml", base + "/templates");
	}

	private TemplateIndex.Entry entry(String slug, String version, String sha) throws Exception {
		String xml = "<templates><template file=\"" + slug + ".jsimgt\" name=\"N\" author=\"A\" version=\"" + version
				+ "\" date=\"d\" description=\"D\" sha256=\"" + sha + "\"/></templates>";
		return TemplateIndex.parse(new java.io.ByteArrayInputStream(xml.getBytes("UTF-8"))).get(0);
	}

	@Test
	public void installsVerifiedFile() throws Exception {
		files.put("/templates/par.jsimgt", parallel);
		File f = client().install(entry("par", "1.0", sha(parallel)), dir);
		assertEquals(new File(dir, "par.jsimgt"), f);
		assertArrayEquals(parallel, Files.readAllBytes(f.toPath()));
	}

	@Test
	public void wrongShaWritesNothing() throws Exception {
		files.put("/templates/par.jsimgt", parallel);
		try {
			client().install(entry("par", "1.0", sha(new byte[] { 1 })), dir);
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.INVALID, e.kind);
		}
		assertEquals(0, dir.list().length);
	}

	@Test
	public void unparsableWritesNothing() throws Exception {
		byte[] junk = "<not-a-template/>".getBytes("UTF-8");
		files.put("/templates/bad.jsimgt", junk);
		try {
			client().install(entry("bad", "1.0", sha(junk)), dir);
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.INVALID, e.kind);
		}
		assertEquals(0, dir.list().length);
	}

	@Test
	public void missingAndOversize() throws Exception {
		try {
			client().install(entry("nope", "1.0", sha(parallel)), dir);
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.HTTP, e.kind);
		}
		byte[] big = new byte[1024 * 1024 + 1];
		files.put("/templates/big.jsimgt", big);
		try {
			client().install(entry("big", "1.0", sha(big)), dir);
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.TOO_LARGE, e.kind);
		}
	}

	@Test
	public void failedUpdateKeepsOldFile() throws Exception {
		files.put("/templates/par.jsimgt", parallel);
		File f = client().install(entry("par", "1.0", sha(parallel)), dir);
		files.put("/templates/par.jsimgt", "<x/>".getBytes("UTF-8"));
		try {
			client().install(entry("par", "2.0", sha("<x/>".getBytes("UTF-8"))), dir);
			fail();
		} catch (ShareException e) {
			// expected
		}
		assertArrayEquals(parallel, Files.readAllBytes(f.toPath()));
	}

	@Test
	public void fetchIndexAndStatus() throws Exception {
		files.put("/index.xml", ("<templates><template file=\"par.jsimgt\" name=\"P\" version=\"1.0\" sha256=\"" + sha(parallel) + "\"/></templates>").getBytes("UTF-8"));
		List<TemplateIndex.Entry> l = client().fetchIndex();
		assertEquals(1, l.size());
		TemplateIndex.Entry e = l.get(0);
		assertEquals(CommunityClient.Status.NEW, CommunityClient.status(e, dir));
		files.put("/templates/par.jsimgt", parallel);
		client().install(e, dir);
		String v = new String(parallel, "UTF-8");
		// installed version is whatever the bundled file declares; an index entry newer than it means UPDATE
		assertEquals(CommunityClient.Status.INSTALLED, CommunityClient.status(e, dir));
		assertEquals(CommunityClient.Status.UPDATE, CommunityClient.status(entry("par", "999", sha(parallel)), dir));
		Files.write(new File(dir, "par.jsimgt").toPath(), "junk".getBytes("UTF-8"));
		assertEquals(CommunityClient.Status.UPDATE, CommunityClient.status(e, dir));
	}
}
