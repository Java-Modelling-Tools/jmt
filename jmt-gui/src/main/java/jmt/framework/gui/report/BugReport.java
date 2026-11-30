package jmt.framework.gui.report;

import java.io.File;
import java.io.FileInputStream;
import java.io.FilenameFilter;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import jmt.common.GlobalSettings;

/** What goes into one bug report. Every text that leaves this class has been through the scrubber. */
public class BugReport {

	/** Files a model reads or writes, found in its attribute values and element texts. */
	private static final Pattern EXTERNAL = Pattern.compile("[\">]([^\"<>\\r\\n]+\\.(?:txt|csv|dat|log))[\"<]",
			Pattern.CASE_INSENSITIVE);

	private static final Pattern ENCODING = Pattern.compile("encoding=[\"']([A-Za-z0-9._-]+)");

	private final BugReportSource source;
	private final String error;
	private final Throwable cause;
	private final Scrubber scrubber;
	private final File logFile;
	private final long logStart;
	private final File settingsFile;
	private String mark;

	/**
	 * @param source the tool that failed, or null
	 * @param error what the user was told, or null
	 * @param cause the exception behind it, or null
	 * @param logStart length of the log when JMT started
	 */
	public BugReport(BugReportSource source, String error, Throwable cause, Scrubber scrubber, File logFile,
			long logStart, File settingsFile) {
		this.source = source;
		this.error = error != null ? error : cause != null ? cause.toString() : null;
		this.cause = cause;
		this.scrubber = scrubber;
		this.logFile = logFile;
		this.logStart = logStart;
		this.settingsFile = settingsFile;
	}

	/** @param mark a line written to the log when JMT started, to find the session again after a rollover */
	BugReport since(String mark) {
		this.mark = mark;
		return this;
	}

	/** @return the text the user starts from, and can change */
	public String description() {
		return scrubber.text("What happened:\n" + (error == null ? "(please describe)" : error)
				+ "\n\nWhat I was doing:\n\n\nTool: " + tool() + "\nJMT: " + version() + "\nJava: "
				+ System.getProperty("java.version") + "\nOS: " + os() + "\n");
	}

	/** @return a text the user typed or changed, scrubbed like the rest */
	String clean(String text) {
		return scrubber.text(text);
	}

	public String subject() {
		String shortError = error == null ? "problem report" : error.replaceAll("<[^>]*>", " ").trim();
		int end = shortError.indexOf('\n');
		if (end >= 0) {
			shortError = shortError.substring(0, end);
		}
		String subject = scrubber.text("[JMT " + version() + " bug] " + tool() + ": " + shortError.trim());
		return subject.length() <= 120 ? subject : subject.substring(0, 117) + "...";
	}

	/** @return the names of the files the zip will hold, as far as can be told before writing it */
	public List<String> fileNames() {
		List<String> names = new ArrayList<String>();
		names.add("bug.md");
		if (source != null && source.modelExtension() != null) {
			names.add("model." + source.modelExtension());
		}
		if (logFile != null && logFile.isFile()) {
			names.add("jmt.log");
		}
		if (settingsFile != null && settingsFile.isFile()) {
			names.add("defaults.conf");
		}
		return names;
	}

	/** Writes bug.md with whatever else can be had; a missing part does not stop the report. */
	public void writeZip(File zip, String description) throws IOException {
		String model = null;
		Charset encoding = StandardCharsets.UTF_8;
		String modelNote = "This tool has no model.";
		Set<String> external = new LinkedHashSet<String>();
		if (source != null && source.modelExtension() != null) {
			try {
				byte[] bytes = readModel();
				encoding = encodingOf(bytes);
				model = scrubber.model(new String(bytes, encoding));
				modelNote = "Attached as model." + source.modelExtension() + ".";
				Matcher matcher = EXTERNAL.matcher(model);
				while (matcher.find()) {
					external.add(matcher.group(1));
				}
			} catch (Exception e) {
				e.printStackTrace();
				modelNote = "The model could not be written: " + e;
			}
		}
		String log = readLog();
		String settings = readSettings();
		if (!external.isEmpty()) {
			modelNote += "\nFiles the model refers to, not included: " + String.join(", ", external);
		}

		try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zip))) {
			put(out, "bug.md", scrubber.text(markdown(description, modelNote)), StandardCharsets.UTF_8);
			if (model != null) {
				put(out, "model." + source.modelExtension(), model, encoding);
			}
			if (log != null) {
				put(out, "jmt.log", scrubber.text(log), StandardCharsets.UTF_8);
			}
			if (settings != null) {
				put(out, "defaults.conf", scrubber.text(settings), StandardCharsets.UTF_8);
			}
		}
	}

	private String markdown(String description, String modelNote) {
		StringWriter actual = new StringWriter();
		actual.write(error == null ? "(see the description)\n" : error + "\n");
		if (cause != null) {
			cause.printStackTrace(new PrintWriter(actual, true));
		}
		return "## Description\n\n" + description + "\n\n## Environment\n\n- **OS**: " + os()
				+ "\n- **JDK version**: " + System.getProperty("java.version") + " (" + System.getProperty("java.vendor")
				+ ")\n- **JMT version / commit**: " + version() + "\n- **Affected tool**: " + tool()
				+ "\n\n## Steps to reproduce\n\nSee the description.\n\n## Expected behavior\n\nSee the description."
				+ "\n\n## Actual behavior\n\n```\n" + actual + "```\n\n## Model file (if applicable)\n\n" + modelNote
				+ "\n\n## Additional context\n\njmt.log holds the log since JMT started; defaults.conf the settings.\n";
	}

	/** A folder of its own, because a writer may leave further, unscrubbed, copies beside the file. */
	private byte[] readModel() throws Exception {
		File folder = Files.createTempDirectory("jmt-report").toFile();
		try {
			File temp = new File(folder, "model." + source.modelExtension());
			source.writeModel(temp);
			byte[] model = Files.readAllBytes(temp.toPath());
			if (model.length == 0) {
				throw new IOException("nothing was written");
			}
			return model;
		} finally {
			File[] left = folder.listFiles();
			if (left != null) {
				for (File file : left) {
					file.delete();
				}
			}
			folder.delete();
		}
	}

	/** The encoding the XML declares: JSIM models are Latin-1, the others UTF-8. */
	private static Charset encodingOf(byte[] model) {
		Matcher declared = ENCODING.matcher(new String(model, 0, Math.min(model.length, 200), StandardCharsets.ISO_8859_1));
		return declared.find() && Charset.isSupported(declared.group(1)) ? Charset.forName(declared.group(1))
				: StandardCharsets.UTF_8;
	}

	private String readLog() {
		if (logFile == null || !logFile.isFile()) {
			return null;
		}
		String session = afterMark();
		if (session != null) {
			return session;
		}
		try (InputStream in = new FileInputStream(logFile)) {
			// shorter than at the start: it was rolled over, so all of it is newer than that
			in.skipNBytes(logFile.length() < logStart ? 0 : logStart);
			return new String(in.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			e.printStackTrace();
			return null;
		}
	}

	/** @return everything logged after the mark, in the log and its rolled copies, or null without it */
	private String afterMark() {
		final String name = logFile.getName();
		File[] logs = logFile.getAbsoluteFile().getParentFile().listFiles(new FilenameFilter() {
			public boolean accept(File folder, String file) {
				return file.equals(name) || file.matches(Pattern.quote(name) + "\\.\\d+");
			}
		});
		if (mark == null || logs == null) {
			return null;
		}
		// oldest first; renaming a log keeps its time
		Arrays.sort(logs, new Comparator<File>() {
			public int compare(File a, File b) {
				return Long.compare(a.lastModified(), b.lastModified());
			}
		});
		try {
			StringBuilder all = new StringBuilder();
			for (File log : logs) {
				all.append(new String(Files.readAllBytes(log.toPath()), StandardCharsets.UTF_8));
			}
			int at = all.lastIndexOf(mark);
			int end = at < 0 ? -1 : all.indexOf("\n", at);
			return end < 0 ? null : all.substring(end + 1);
		} catch (IOException e) {
			e.printStackTrace();
			return null;
		}
	}

	/** Read as properties, so that escapes are undone before the personal data is looked for. */
	private String readSettings() {
		if (settingsFile == null || !settingsFile.isFile()) {
			return null;
		}
		try (InputStream in = new FileInputStream(settingsFile)) {
			Properties properties = new Properties();
			properties.load(in);
			StringBuilder text = new StringBuilder();
			for (String key : new TreeSet<String>(properties.stringPropertyNames())) {
				text.append(key).append('=').append(properties.getProperty(key)).append('\n');
			}
			return text.toString();
		} catch (IOException e) {
			e.printStackTrace();
			return null;
		}
	}

	private static void put(ZipOutputStream out, String name, String content, Charset encoding) throws IOException {
		out.putNextEntry(new ZipEntry(name));
		out.write(content.getBytes(encoding));
		out.closeEntry();
	}

	private String tool() {
		return source == null ? "JMT" : source.toolName();
	}

	private static String version() {
		String version = GlobalSettings.getSetting(GlobalSettings.VERSION);
		return version == null ? "unknown" : version;
	}

	private static String os() {
		return System.getProperty("os.name") + " " + System.getProperty("os.version") + " ("
				+ System.getProperty("os.arch") + ")";
	}
}
