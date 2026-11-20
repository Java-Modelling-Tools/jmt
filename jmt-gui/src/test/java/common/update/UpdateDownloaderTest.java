package common.update;

import static common.update.UpdateChecker.InstallKind.INSTALLED;
import static common.update.UpdateChecker.InstallKind.SINGLEJAR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

class UpdateDownloaderTest {

	/** A small real jar with a manifest and some incompressible content. */
	private static final byte[] JAR = buildJar();

	private static byte[] buildJar() {
		try {
			java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
			java.util.jar.Manifest mf = new java.util.jar.Manifest();
			mf.getMainAttributes().put(java.util.jar.Attributes.Name.MANIFEST_VERSION, "1.0");
			try (java.util.jar.JarOutputStream jar = new java.util.jar.JarOutputStream(bytes, mf)) {
				jar.putNextEntry(new java.util.jar.JarEntry("data.bin"));
				byte[] data = new byte[100000];
				new java.util.Random(1).nextBytes(data);
				jar.write(data);
				jar.closeEntry();
			}
			return bytes.toByteArray();
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private HttpServer server;
	private UpdateDownloader dl;

	@BeforeEach
	void startServer() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", this::handle);
		server.start();
		String base = "http://127.0.0.1:" + server.getAddress().getPort();
		dl = new UpdateDownloader("1.5.0", base + "/rss", base + "/");
	}

	@AfterEach
	void stopServer() {
		server.stop(0);
	}

	private void handle(HttpExchange ex) throws IOException {
		String path = ex.getRequestURI().getPath();
		switch (path) {
		case "/rss":
			try (InputStream in = getClass().getResourceAsStream("/common/update/rss-sample.xml")) {
				byte[] rss = new byte[64 * 1024];
				int n = 0;
				for (int r; (r = in.read(rss, n, rss.length - n)) > 0;) {
					n += r;
				}
				reply(ex, 200, java.util.Arrays.copyOf(rss, n));
			}
			break;
		case "/JMT-1.5.1/README.textile/download":
			redirect(ex, "/mirror/README.textile");
			break;
		case "/mirror/README.textile":
			reply(ex, 200, "h2. Notes".getBytes(StandardCharsets.UTF_8));
			break;
		case "/JMT-1.5.1/JMT-singlejar-1.5.1.jar/download":
			redirect(ex, "/mirror/jar");
			break;
		case "/mirror/jar":
			reply(ex, 200, JAR);
			break;
		case "/JMT-1.5.3/JMT-singlejar-1.5.3.jar/download":
			reply(ex, 200, java.util.Arrays.copyOf(JAR, JAR.length / 2));
			break;
		case "/JMT-1.5.4/README.textile/download":
			reply(ex, 200, "<!DOCTYPE html><html><body>Please wait, your download will start</body></html>".getBytes(StandardCharsets.UTF_8));
			break;
		case "/JMT-1.5.2/JMT-singlejar-1.5.2.jar/download":
			reply(ex, 200, "<html>mirror chooser</html>".getBytes(StandardCharsets.UTF_8));
			break;
		default:
			reply(ex, 404, new byte[0]);
		}
	}

	private static void redirect(HttpExchange ex, String location) throws IOException {
		ex.getResponseHeaders().add("Location", location);
		ex.sendResponseHeaders(302, -1);
		ex.close();
	}

	private static void reply(HttpExchange ex, int status, byte[] body) throws IOException {
		ex.sendResponseHeaders(status, body.length == 0 ? -1 : body.length);
		try (OutputStream out = ex.getResponseBody()) {
			out.write(body);
		}
	}

	@Test
	void latestVersionAndNotesFollowRedirects() throws Exception {
		assertEquals(Optional.of("1.5.1"), dl.latestVersion());
		assertEquals("h2. Notes", dl.releaseNotes("1.5.1").trim());
	}

	@Test
	void missingNotesGiveEmptyText() {
		assertEquals("", dl.releaseNotes("9.9.9"));
	}

	@Test
	void downloadWritesTheJarAndReportsProgress(@TempDir Path dir) throws Exception {
		AtomicLong last = new AtomicLong();
		Path jar = dl.download("1.5.1", SINGLEJAR, dir, (done, total) -> {
			last.set(done);
			return true;
		});
		assertEquals(dir.resolve("JMT-singlejar-1.5.1.jar"), jar);
		assertEquals(JAR.length, Files.size(jar));
		assertEquals(JAR.length, last.get());
		assertFalse(Files.exists(dir.resolve("JMT-singlejar-1.5.1.jar.part")));
	}

	@Test
	void htmlInsteadOfAJarIsRejected(@TempDir Path dir) {
		IOException e = assertThrows(IOException.class, () -> dl.download("1.5.2", SINGLEJAR, dir, (d, t) -> true));
		assertEquals("not a JMT jar", e.getMessage());
		assertEquals(0, dir.toFile().list().length);
	}

	@Test
	void truncatedJarIsRejected(@TempDir Path dir) {
		IOException e = assertThrows(IOException.class, () -> dl.download("1.5.3", SINGLEJAR, dir, (d, t) -> true));
		assertEquals("not a JMT jar", e.getMessage());
		assertEquals(0, dir.toFile().list().length);
	}

	@Test
	void htmlPageInsteadOfNotesGivesEmptyText() {
		assertEquals("", dl.releaseNotes("1.5.4"));
	}

	@Test
	void cancelDeletesThePartialFile(@TempDir Path dir) {
		assertThrows(InterruptedIOException.class, () -> dl.download("1.5.1", SINGLEJAR, dir, (d, t) -> false));
		assertEquals(0, dir.toFile().list().length);
	}

	@Test
	void fileNamesAndUrls() {
		assertEquals("JMT-installer-1.5.1.jar", UpdateDownloader.fileName("1.5.1", INSTALLED));
		assertEquals("https://sourceforge.net/projects/jmt/files/jmt/JMT-1.5.1/README.textile/download",
				new UpdateDownloader("1.5.0").fileUrl("1.5.1", "README.textile"));
	}
}
