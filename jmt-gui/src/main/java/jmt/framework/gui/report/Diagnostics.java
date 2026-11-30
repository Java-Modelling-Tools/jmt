package jmt.framework.gui.report;

import java.util.ArrayList;
import java.util.List;

/** What was collected about a problem. Every text in here has been scrubbed. */
public class Diagnostics {

	static final String APPLICATION = "JMT - Java Modelling Tools";

	/** The window that can write its model, or null; the model is only written if the user agrees. */
	BugReportSource source;
	String tool;
	String version;
	String os;
	String runtime;
	String architecture;
	/** What the user was told, or null. */
	String error;
	/** Empty without an exception. */
	String stackTrace = "";
	/** The session's log, or null. */
	String log;
	/** The end of the log, empty if reports carry none. */
	String logExcerpt = "";
	/** JMT's settings, or null. */
	String settings;

	String environment() {
		return "- **Application**: " + APPLICATION + " " + version + "\n- **OS**: " + os + "\n- **Java runtime**: "
				+ runtime + "\n- **Architecture**: " + architecture + "\n- **Affected tool**: " + tool + "\n";
	}

	/** @return the proposed issue title, one short line */
	String title() {
		String shortError = error == null ? "problem report" : error.replaceAll("<[^>]*>", " ").trim();
		int end = shortError.indexOf('\n');
		if (end >= 0) {
			shortError = shortError.substring(0, end);
		}
		String title = "[JMT " + version + " bug] " + tool + ": " + shortError.trim();
		return title.length() <= 120 ? title : title.substring(0, 117) + "...";
	}

	/** @return the names of the files the zip will hold, as far as can be told before writing it */
	List<String> fileNames() {
		List<String> names = new ArrayList<String>();
		names.add("bug.md");
		if (source != null && source.modelExtension() != null) {
			names.add("model." + source.modelExtension());
		}
		if (log != null) {
			names.add("jmt.log");
		}
		if (settings != null) {
			names.add("defaults.conf");
		}
		return names;
	}
}
