package jmt.framework.gui.report;

import java.io.File;
import java.io.FileInputStream;
import java.io.FilenameFilter;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Properties;
import java.util.TreeSet;
import java.util.regex.Pattern;

import jmt.common.GlobalSettings;

/**
 * Gathers the diagnostics of one problem. It reads files and may take a moment, so it is meant to
 * run off the event thread. It reads only what it is given: no folders, no environment variables.
 */
public class DiagnosticCollector {

	private final Scrubber scrubber;
	private final ReportConfig config;
	private BugReportSource source;
	private String error;
	private Throwable cause;
	private File logFile;
	private long logStart;
	private String mark;
	private File settingsFile;

	public DiagnosticCollector(Scrubber scrubber, ReportConfig config) {
		this.scrubber = scrubber;
		this.config = config;
	}

	DiagnosticCollector source(BugReportSource source) {
		this.source = source;
		return this;
	}

	DiagnosticCollector failure(String error, Throwable cause) {
		this.error = error != null ? error : cause != null ? cause.toString() : null;
		this.cause = cause;
		return this;
	}

	/**
	 * @param start length of the log when JMT started
	 * @param mark a line written to the log then, to find the session again after a rollover
	 */
	DiagnosticCollector log(File file, long start, String mark) {
		this.logFile = file;
		this.logStart = start;
		this.mark = mark;
		return this;
	}

	DiagnosticCollector settings(File file) {
		this.settingsFile = file;
		return this;
	}

	Diagnostics collect() {
		Diagnostics d = new Diagnostics();
		d.source = source;
		d.tool = source == null ? "JMT" : source.toolName();
		String version = GlobalSettings.getSetting(GlobalSettings.VERSION);
		d.version = version == null ? "unknown" : version;
		d.os = System.getProperty("os.name") + " " + System.getProperty("os.version");
		d.runtime = System.getProperty("java.version") + " (" + System.getProperty("java.vendor") + ")";
		d.architecture = System.getProperty("os.arch");
		d.error = error == null ? null : scrubber.text(error);
		if (cause != null) {
			StringWriter trace = new StringWriter();
			cause.printStackTrace(new PrintWriter(trace, true));
			d.stackTrace = scrubber.text(trace.toString());
		}
		String log = config.includeLog ? readLog() : null;
		if (log != null) {
			d.log = scrubber.text(log);
			d.logExcerpt = lastLines(d.log, config.logLines);
		}
		String settings = readSettings();
		d.settings = settings == null ? null : scrubber.text(settings);
		return d;
	}

	private static String lastLines(String text, int count) {
		int from = text.length();
		for (int found = 0; found < count && from > 0; found++) {
			from = text.lastIndexOf('\n', from - 2) + 1;
		}
		return text.substring(from);
	}

	private String readLog() {
		if (logFile == null || !logFile.isFile()) {
			return null;
		}
		String session = afterMark();
		if (session != null) {
			return session;
		}
		try {
			byte[] bytes = Files.readAllBytes(logFile.toPath());
			// shorter than at the start: it was rolled over, so all of it is newer than that
			int from = bytes.length < logStart ? 0 : (int) logStart;
			return new String(bytes, from, bytes.length - from, StandardCharsets.UTF_8);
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
}
