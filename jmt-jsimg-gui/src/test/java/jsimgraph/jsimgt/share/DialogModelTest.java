package jsimgraph.jsimgt.share;

import static org.junit.Assert.*;

import java.io.File;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.sun.net.httpserver.HttpServer;

import jsimgraph.jsimgt.TemplateSpec;

public class DialogModelTest {
	private HttpServer server;
	private String base;
	private final Map<String, byte[]> files = new HashMap<String, byte[]>();
	private File dir;
	private byte[] parallel;

	@Before
	public void up() throws Exception {
		parallel = CommunityClientTest.resource("Parallel");
		dir = Files.createTempDirectory("dlg").toFile();
		files.put("/index.xml", ("<templates><template file=\"par.jsimgt\" name=\"P\" version=\"1.0\" sha256=\"" + CommunityClientTest.sha(parallel) + "\"/></templates>").getBytes("UTF-8"));
		files.put("/templates/par.jsimgt", parallel);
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

	private CommunityDialog dialog() {
		return new CommunityDialog(dir, new CommunityClient(new Http(true), base + "/index.xml", base + "/templates"));
	}

	@Test
	public void listsAndInstalls() throws Exception {
		CommunityDialog d = dialog();
		List<CommunityDialog.Row> rows = d.loadForTest();
		assertEquals(1, rows.size());
		assertEquals(CommunityClient.Status.NEW, rows.get(0).status);
		d.installForTest(rows.get(0));
		assertTrue(new File(dir, "par.jsimgt").isFile());
		assertEquals(CommunityClient.Status.INSTALLED, d.loadForTest().get(0).status);
		assertNull(d.lastError());
	}

	@Test
	public void installsEverySelectedTemplateAndNamesTheOneThatFails() throws Exception {
		String ok = "<template file=\"%s.jsimgt\" name=\"%s\" version=\"1.0\" sha256=\"%s\"/>";
		String sha = CommunityClientTest.sha(parallel);
		files.put("/index.xml", ("<templates>" + String.format(ok, "one", "One", sha) + String.format(ok, "broken", "Broken", sha)
				+ String.format(ok, "two", "Two", sha) + "</templates>").getBytes("UTF-8"));
		files.put("/templates/one.jsimgt", parallel);
		files.put("/templates/two.jsimgt", parallel); // "broken" is not on the server
		CommunityDialog d = dialog();
		d.loadForTest();
		d.model.fireTableDataChanged();
		d.table.selectAll();
		assertEquals(3, d.selectedRows().size());
		String problems = d.installAll(d.selectedRows());
		assertTrue(problems, problems.contains("Broken"));
		assertTrue(new File(dir, "one.jsimgt").isFile());
		assertTrue(new File(dir, "two.jsimgt").isFile());
		assertNull(d.installAll(d.loadForTest().subList(0, 1)));
	}

	@Test
	public void offlineShowsErrorNotRows() throws Exception {
		CommunityDialog d = dialog();
		server.stop(0);
		assertTrue(d.loadForTest().isEmpty());
		assertNotNull(d.lastError());
	}

	@Test
	public void shareValidation() throws Exception {
		File ok = new File(dir, "my-par.jsimgt");
		Files.write(ok.toPath(), parallel);
		TemplateSpec.Meta m = ShareDialog.validate(ok);
		assertEquals("Parallel", m.name);
		File badName = new File(dir, "Bad_Name.jsimgt");
		Files.write(badName.toPath(), parallel);
		File junk = new File(dir, "junk.jsimgt");
		Files.write(junk.toPath(), "<x/>".getBytes("UTF-8"));
		for (File f : new File[] { badName, junk }) {
			try {
				ShareDialog.validate(f);
				fail(f.getName());
			} catch (ShareException e) {
				assertEquals(ShareException.Kind.INVALID, e.kind);
			}
		}
	}
}
