package jmt.framework.gui.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Collecting diagnostics, writing the report and the zip, and making the links. */
public class BugReportTest {

	private static final String HOME = "/home/jane";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final Scrubber scrubber = new Scrubber(HOME, "jane", "janes-pc");
	private final ReportConfig config = ReportConfig.load();

	private static BugReportSource source(final String model) {
		return new BugReportSource() {
			public String toolName() {
				return "JSIMgraph";
			}

			public String modelExtension() {
				return "jsimg";
			}

			public void writeModel(File file) throws Exception {
				if (model == null) {
					throw new IOException("cannot write");
				}
				Files.write(file.toPath(), model.getBytes(StandardCharsets.UTF_8));
			}
		};
	}

	private File file(String name, String content) throws IOException {
		File file = folder.newFile(name);
		Files.write(file.toPath(), content.getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private DiagnosticCollector collector() {
		return new DiagnosticCollector(scrubber, config);
	}

	private Map<String, String> zip(Diagnostics diagnostics, String report) throws IOException {
		File zip = new File(folder.getRoot(), "r" + System.nanoTime() + ".zip");
		ReportZip.write(zip, diagnostics, report, scrubber);
		Map<String, String> entries = new LinkedHashMap<String, String>();
		try (ZipFile open = new ZipFile(zip)) {
			Enumeration<? extends ZipEntry> all = open.entries();
			while (all.hasMoreElements()) {
				ZipEntry entry = all.nextElement();
				try (InputStream in = open.getInputStream(entry)) {
					entries.put(entry.getName(), new String(readAll(in), StandardCharsets.UTF_8));
				}
			}
		}
		return entries;
	}

	@Test
	public void collectsWhatIsNeededToReproduce() throws Exception {
		Diagnostics d = collector().source(source("<sim/>")).failure("it broke", new IllegalStateException("boom"))
				.log(file("log", "one\ntwo\n"), 0, null).settings(file("conf", "fontSize=12\n")).collect();
		assertEquals("JSIMgraph", d.tool);
		assertTrue(d.environment(), d.environment().contains("JMT - Java Modelling Tools"));
		assertTrue(d.environment(), d.environment().contains(System.getProperty("os.name")));
		assertTrue(d.environment(), d.environment().contains(System.getProperty("java.version")));
		assertTrue(d.environment(), d.environment().contains(System.getProperty("os.arch")));
		assertTrue(d.stackTrace, d.stackTrace.contains("IllegalStateException: boom"));
		assertEquals("one\ntwo\n", d.log);
		assertEquals("fontSize=12\n", d.settings);
		assertEquals("[bug.md, model.jsimg, jmt.log, defaults.conf]", d.fileNames().toString());
	}

	@Test
	public void theReportHasTheSectionsOfTheTemplate() throws Exception {
		Diagnostics d = collector().source(source("<sim/>")).failure("it broke", new IllegalStateException("boom"))
				.log(file("log", "a log line\n"), 0, null).collect();
		String full = MarkdownReport.of(d, "I pressed Solve", "1. open\n2. solve", "a result", true);
		for (String part : new String[] { "## Description", "## Environment", "## Steps to reproduce",
				"## Expected behavior", "## Actual behavior", "## Log", "## Model file", "I pressed Solve", "2. solve",
				"a result", "IllegalStateException: boom", "a log line" }) {
			assertTrue(part, full.contains(part));
		}
		String bare = MarkdownReport.of(d, "I pressed Solve", "", "", false);
		assertTrue(bare, bare.contains("I pressed Solve") && bare.contains("## Environment"));
		for (String part : new String[] { "boom", "it broke", "a log line", "## Log", "## Model file" }) {
			assertTrue(part, !bare.contains(part));
		}
	}

	@Test
	public void onlyTheEndOfTheLogGoesIntoTheReport() throws Exception {
		StringBuilder log = new StringBuilder();
		for (int i = 1; i <= 500; i++) {
			log.append("line").append(i).append('\n');
		}
		Diagnostics d = collector().log(file("log", log.toString()), 0, null).collect();
		String report = MarkdownReport.of(d, "d", "", "", true);
		assertTrue(report.contains("line500\n") && report.contains("line" + (501 - config.logLines) + "\n"));
		assertTrue(!report.contains("line" + (500 - config.logLines) + "\n"));
		assertTrue("the zip keeps it whole", zip(d, report).get("jmt.log").contains("line1\n"));
	}

	@Test
	public void logStartsAtThisSession() throws Exception {
		File log = file("log", "old\nnew\n");
		assertEquals("new\n", collector().log(log, 4, null).collect().log);
		// the log was rolled over since the start: everything in it is newer
		assertEquals("old\nnew\n", collector().log(log, 400, null).collect().log);
	}

	@Test
	public void followsTheSessionAcrossARolledLog() throws Exception {
		File rolled = file("JSIM.log.1", "old\nINFO - session abc\nnew1\n");
		File current = file("JSIM.log", "new2\n");
		rolled.setLastModified(1000000);
		current.setLastModified(2000000);
		assertEquals("new1\nnew2\n", collector().log(current, 0, "session abc").collect().log);
		// without the mark nothing older is picked up
		assertEquals("new2\n", collector().log(current, 0, "session zzz").collect().log);
	}

	@Test
	public void everythingIsScrubbed() throws Exception {
		Diagnostics d = collector().source(source("<a f=\"" + HOME + "/t.txt\"/>"))
				.failure("cannot read " + HOME + "/t.txt", new IOException("password=hunter2 " + HOME))
				.log(file("log", "opened " + HOME + "/m token=abc\n"), 0, null)
				.settings(file("conf", "csv=" + HOME + "/JMT\napiKey=zzz\n")).collect();
		String report = MarkdownReport.of(d, "d", "", "", true);
		for (Map.Entry<String, String> entry : zip(d, report).entrySet()) {
			for (String secret : new String[] { "jane", "hunter2", "abc\n", "zzz" }) {
				assertTrue(entry.getKey() + " holds " + secret, !entry.getValue().contains(secret));
			}
		}
		assertTrue(d.title(), !d.title().contains("jane"));
	}

	@Test
	public void survivesAMissingModelAndLog() throws Exception {
		Diagnostics d = collector().source(source(null)).log(new File(folder.getRoot(), "none"), 0, null).collect();
		Map<String, String> entries = zip(d, "the report");
		assertEquals("[bug.md]", entries.keySet().toString());
		assertTrue(entries.get("bug.md"), entries.get("bug.md").startsWith("the report"));
		assertTrue(entries.get("bug.md"), entries.get("bug.md").contains("The model could not be written"));
	}

	@Test
	public void namesExternalFiles() throws Exception {
		Diagnostics d = collector()
				.source(source("<p value=\"" + HOME + "/data/trace.txt\"/><n>jmt.engine.X</n>")).collect();
		String bug = zip(d, "r").get("bug.md");
		assertTrue(bug, bug.contains("trace.txt"));
		assertTrue(bug, !bug.contains("jmt.engine.X"));
	}

	@Test
	public void keepsTheCharactersOfALatin1Model() throws Exception {
		final String model = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?><s name=\"Citt\u00e0\"/>";
		final File[] written = new File[1];
		BugReportSource latin = new BugReportSource() {
			public String toolName() {
				return "JSIMgraph";
			}

			public String modelExtension() {
				return "jsimg";
			}

			public void writeModel(File file) throws Exception {
				Files.write(file.toPath(), model.getBytes(StandardCharsets.ISO_8859_1));
				// as the real writer does: a second, older-format copy beside it
				Files.write(new File(file.getParentFile(), "extra.legacy.jsimg").toPath(), new byte[] { 1 });
				written[0] = file;
			}
		};
		File zip = folder.newFile("latin.zip");
		ReportZip.write(zip, collector().source(latin).collect(), "r", scrubber);
		try (ZipFile open = new ZipFile(zip); InputStream in = open.getInputStream(open.getEntry("model.jsimg"))) {
			assertEquals(model, new String(readAll(in), StandardCharsets.ISO_8859_1));
		}
		assertTrue("the unscrubbed copies stayed behind", !written[0].getParentFile().exists());
	}

	@Test
	public void titleIsShortAndOneLine() {
		StringBuilder message = new StringBuilder("première ligne\n");
		for (int i = 0; i < 500; i++) {
			message.append('é');
		}
		String title = collector().source(source("<sim/>")).failure(message.toString(), null).collect().title();
		assertTrue(title, title.startsWith("[JMT "));
		assertTrue(title, title.contains("bug] JSIMgraph: première ligne"));
		assertTrue(title, title.length() <= 120 && !title.contains("\n"));
	}

	@Test
	public void theRepositoryComesFromTheConfiguration() throws Exception {
		assertEquals("https://github.com/Java-Modelling-Tools/jmt", config.repository);
		assertEquals("bug", config.labels);
		ReportConfig other = new ReportConfig("https://github.com/o/r/", "bug,gui", "a@b.cd", false, 5);
		String link = ReportLinks.github(other, "t", "b").toString();
		assertTrue(link, link.startsWith("https://github.com/o/r/issues/new?title=t&labels=bug%2Cgui&body=b"));
		assertTrue(ReportLinks.mail(other, "t", "b").toString().startsWith("mailto:a@b.cd?subject=t"));
	}

	@Test
	public void linksAreEncodedAndBounded() throws Exception {
		StringBuilder body = new StringBuilder("a & b # é\n");
		for (int i = 0; i < 2000; i++) {
			body.append("0123456 & ");
		}
		String title = "[JMT 1 bug] X: a & b";
		URI github = ReportLinks.github(config, title, body.toString());
		assertTrue(github.toString().startsWith("https://github.com/Java-Modelling-Tools/jmt/issues/new?title="));
		assertTrue("" + github.toString().length(), github.toString().length() <= 6000);
		String raw = github.getRawQuery();
		assertEquals(title, URLDecoder.decode(raw.substring("title=".length(), raw.indexOf("&labels=")), "UTF-8"));
		assertTrue(URLDecoder.decode(raw, "UTF-8").endsWith("(shortened; full text in bug.md)"));
		URI mail = ReportLinks.mail(config, title, body.toString());
		assertTrue("" + mail.toString().length(), mail.toString().length() <= 1800);
		assertTrue(mail.toString(), mail.toString().contains("%20") && !mail.toString().contains("+"));
		assertTrue(!URLDecoder.decode(ReportLinks.mail(config, "t", "short").toString(), "UTF-8").contains("shortened"));
		String pasted = new String(new char[20000]).replace('\0', 'x');
		assertTrue(ReportLinks.github(config, pasted, "b").toString().length() <= 6000);
		assertTrue(ReportLinks.mail(config, pasted, "b").toString().length() <= 1800);
	}

	@Test
	public void findsTheComputerNameWithoutANameLookup() {
		String name = Scrubber.computerName();
		assertTrue(name, name != null && name.length() > 0 && name.equals(name.trim()));
	}

	private static byte[] readAll(InputStream in) throws IOException {
		java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
		byte[] buffer = new byte[4096];
		for (int n = in.read(buffer); n >= 0; n = in.read(buffer)) {
			bytes.write(buffer, 0, n);
		}
		return bytes.toByteArray();
	}
}
