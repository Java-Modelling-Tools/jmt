package jmt.framework.gui.report;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/** The one place that says where reports go and how much of the log they carry: report.properties. */
public class ReportConfig {

	final String repository;
	final String labels;
	final String email;
	final boolean includeLog;
	final int logLines;

	ReportConfig(String repository, String labels, String email, boolean includeLog, int logLines) {
		this.repository = repository.replaceAll("/+$", "");
		this.labels = labels;
		this.email = email;
		this.includeLog = includeLog;
		this.logLines = logLines;
	}

	/** @return the packaged configuration; anything missing or unreadable falls back to JMT's own */
	public static ReportConfig load() {
		Properties properties = new Properties();
		try (InputStream in = ReportConfig.class.getResourceAsStream("report.properties")) {
			if (in != null) {
				properties.load(in);
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
		int lines = 40;
		try {
			lines = Integer.parseInt(properties.getProperty("log.lines", "40").trim());
		} catch (NumberFormatException e) {
			e.printStackTrace();
		}
		return new ReportConfig(
				properties.getProperty("github.repository", "https://github.com/Java-Modelling-Tools/jmt").trim(),
				properties.getProperty("github.labels", "bug").trim(),
				properties.getProperty("email", "jmt@univaq.it").trim(),
				!"false".equalsIgnoreCase(properties.getProperty("log.include", "true").trim()), Math.max(0, lines));
	}

	String issuesUrl() {
		return repository + "/issues/new";
	}
}
