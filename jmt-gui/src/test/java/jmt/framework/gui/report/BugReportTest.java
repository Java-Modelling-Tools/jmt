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

public class BugReportTest {

	private static final String HOME = "/home/jane";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final Scrubber scrubber = new Scrubber(HOME, "jane", "janes-pc");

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

	private Map<String, String> zip(BugReport report, String description) throws IOException {
		File zip = new File(folder.getRoot(), "r" + System.nanoTime() + ".zip");
		report.writeZip(zip, description);
		Map<String, String> entries = new LinkedHashMap<String, String>();
		try (ZipFile open = new ZipFile(zip)) {
			Enumeration<? extends ZipEntry> all = open.entries();
			while (all.hasMoreElements()) {
				ZipEntry entry = all.nextElement();
				try (InputStream in = open.getInputStream(entry)) {
					entries.put(entry.getName(), new String(in.readAllBytes(), StandardCharsets.UTF_8));
				}
			}
		}
		return entries;
	}

	@Test
	public void zipHoldsTheReport() throws Exception {
		BugReport report = new BugReport(source("<sim/>"), "it broke", new IllegalStateException("boom"), scrubber,
				file("log", "line\n"), 0, file("conf", "fontSize=12\n"));
		Map<String, String> entries = zip(report, "I pressed Solve");
		assertEquals("[bug.md, model.jsimg, jmt.log, defaults.conf]", entries.keySet().toString());
		assertEquals(report.fileNames().toString(), entries.keySet().toString());
		String bug = entries.get("bug.md");
		for (String heading : new String[] { "## Description", "## Environment", "## Steps to reproduce",
				"## Expected behavior", "## Actual behavior", "## Model file" }) {
			assertTrue(heading, bug.contains(heading));
		}
		assertTrue(bug, bug.contains("I pressed Solve"));
		assertTrue(bug, bug.contains("IllegalStateException: boom"));
		assertTrue(bug, bug.contains("BugReportTest.zipHoldsTheReport"));
		assertTrue(entries.get("defaults.conf").contains("fontSize=12"));
	}

	@Test
	public void logStartsAtThisSession() throws Exception {
		File log = file("log", "old\nnew\n");
		assertEquals("new\n", zip(new BugReport(null, null, null, scrubber, log, 4, null), "d").get("jmt.log"));
		// the log was rolled over since the start: everything in it is newer
		assertEquals("old\nnew\n", zip(new BugReport(null, null, null, scrubber, log, 400, null), "d").get("jmt.log"));
	}

	@Test
	public void everythingInTheZipIsScrubbed() throws Exception {
		BugReport report = new BugReport(source("<a f=\"" + HOME + "/t.txt\"/>"), "cannot read " + HOME + "/t.txt",
				new IOException(HOME + "/t.txt"), scrubber, file("log", "opened " + HOME + "/m\n"), 0,
				file("conf", "csv=" + HOME + "/JMT\n"));
		for (Map.Entry<String, String> entry : zip(report, "see " + HOME + "/x").entrySet()) {
			assertTrue(entry.getKey() + ": " + entry.getValue(), !entry.getValue().contains("jane"));
		}
		assertTrue(report.description(), !report.description().contains("jane"));
	}

	@Test
	public void survivesAMissingModelAndLog() throws Exception {
		BugReport report = new BugReport(source(null), "x", null, scrubber, new File(folder.getRoot(), "none"), 0, null);
		Map<String, String> entries = zip(report, "d");
		assertEquals("[bug.md]", entries.keySet().toString());
		assertTrue(entries.get("bug.md"), entries.get("bug.md").contains("The model could not be written"));
	}

	@Test
	public void keepsTheCharactersOfALatin1Model() throws Exception {
		final String model = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\"?><s name=\"Citt\u00e0\"/>";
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
				written = file;
			}
		};
		File zip = folder.newFile("latin.zip");
		new BugReport(latin, "x", null, scrubber, null, 0, null).writeZip(zip, "d");
		try (ZipFile open = new ZipFile(zip); InputStream in = open.getInputStream(open.getEntry("model.jsimg"))) {
			assertEquals(model, new String(in.readAllBytes(), StandardCharsets.ISO_8859_1));
		}
		assertTrue("the unscrubbed copies stayed behind", !written.getParentFile().exists());
	}

	private File written;

	@Test
	public void namesExternalFiles() throws Exception {
		BugReport report = new BugReport(source("<p value=\"" + HOME + "/data/trace.txt\"/><n>jmt.engine.X</n>"), "x",
				null, scrubber, null, 0, null);
		String bug = zip(report, "d").get("bug.md");
		assertTrue(bug, bug.contains("trace.txt"));
		assertTrue(bug, !bug.contains("jmt.engine.X"));
	}

	@Test
	public void subjectIsShortAndOneLine() {
		StringBuilder message = new StringBuilder("première ligne\n");
		for (int i = 0; i < 500; i++) {
			message.append('é');
		}
		String subject = new BugReport(source("<sim/>"), message.toString(), null, scrubber, null, 0, null).subject();
		assertTrue(subject, subject.startsWith("[JMT "));
		assertTrue(subject, subject.contains("bug] JSIMgraph: première ligne"));
		assertTrue(subject, subject.length() <= 120 && !subject.contains("\n"));
	}

	@Test
	public void linksAreEncodedAndBounded() throws Exception {
		StringBuilder body = new StringBuilder("a & b # é\n");
		for (int i = 0; i < 2000; i++) {
			body.append("0123456 & ");
		}
		String title = "[JMT 1 bug] X: a & b";
		URI github = ReportLinks.github(title, body.toString());
		assertTrue(github.toString().startsWith("https://github.com/Java-Modelling-Tools/jmt/issues/new?title="));
		assertTrue("" + github.toString().length(), github.toString().length() <= 6000);
		String raw = github.getRawQuery();
		assertEquals(title, URLDecoder.decode(raw.substring("title=".length(), raw.indexOf("&body=")), "UTF-8"));
		assertTrue(URLDecoder.decode(raw, "UTF-8").endsWith("(shortened; full text in bug.md)"));
		URI mail = ReportLinks.mail(title, body.toString());
		assertTrue(mail.toString().startsWith("mailto:jmt@univaq.it?subject="));
		assertTrue("" + mail.toString().length(), mail.toString().length() <= 1800);
		assertTrue(mail.toString(), mail.toString().contains("%20") && !mail.toString().contains("+"));
		assertTrue(URLDecoder.decode(mail.toString(), "UTF-8").endsWith("(shortened; full text in bug.md)"));
		assertTrue(!URLDecoder.decode(ReportLinks.mail("t", "short").toString(), "UTF-8").contains("shortened"));
	}

	@Test
	public void followsTheSessionAcrossARolledLog() throws Exception {
		File rolled = file("JSIM.log.1", "old\nINFO - session abc\nnew1\n");
		File current = file("JSIM.log", "new2\n");
		rolled.setLastModified(1000000);
		current.setLastModified(2000000);
		BugReport report = new BugReport(null, null, null, scrubber, current, 0, null).since("session abc");
		assertEquals("new1\nnew2\n", zip(report, "d").get("jmt.log"));
		// without the mark nothing older is picked up
		report = new BugReport(null, null, null, scrubber, current, 0, null).since("session zzz");
		assertEquals("new2\n", zip(report, "d").get("jmt.log"));
	}

	@Test
	public void aPastedTitleIsShortened() {
		String title = new String(new char[20000]).replace('\0', 'x');
		assertTrue(ReportLinks.github(title, "b").toString().length() <= 6000);
		assertTrue(ReportLinks.mail(title, "b").toString().length() <= 1800);
	}

	@Test
	public void findsTheComputerNameWithoutANameLookup() {
		String name = Scrubber.computerName();
		assertTrue(name, name != null && name.length() > 0 && name.equals(name.trim()));
	}
}
