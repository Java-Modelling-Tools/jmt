package jmt.framework.gui.report;

/** Writes the report in Markdown, with the sections of .github/ISSUE_TEMPLATE/bug_report.md. */
public final class MarkdownReport {

	private MarkdownReport() {
	}

	/**
	 * @param details whether the user agreed to send the error, the log and the model; without that
	 *          only their own text and the versions go in
	 */
	static String of(Diagnostics d, String description, String steps, String expected, boolean details) {
		StringBuilder report = new StringBuilder();
		section(report, "Description", description);
		section(report, "Environment", d.environment());
		section(report, "Steps to reproduce", steps);
		section(report, "Expected behavior", expected);
		if (details) {
			String actual = (d.error == null ? "" : d.error + "\n") + d.stackTrace;
			section(report, "Actual behavior", actual.trim().isEmpty() ? "See the description." : block(actual));
			if (!d.logExcerpt.isEmpty()) {
				section(report, "Log", block(d.logExcerpt));
			}
			section(report, "Model file (if applicable)", d.source == null || d.source.modelExtension() == null
					? "This tool has no model." : "In the zip: attach it to this report.");
		}
		return report.toString();
	}

	private static void section(StringBuilder report, String heading, String text) {
		String body = text.trim();
		report.append("## ").append(heading).append("\n\n").append(body.isEmpty() ? "_Not given._" : body)
				.append("\n\n");
	}

	/** A code block whose fence the text cannot close. */
	private static String block(String text) {
		String fence = "```";
		while (text.contains(fence)) {
			fence += "`";
		}
		return fence + "\n" + text.trim() + "\n" + fence;
	}
}
