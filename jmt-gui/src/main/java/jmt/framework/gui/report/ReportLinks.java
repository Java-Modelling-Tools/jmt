package jmt.framework.gui.report;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLEncoder;

/** The links that open a filled-in GitHub issue or email draft. No credentials, no API. */
public final class ReportLinks {

	private static final String CUT = "\n(shortened; full text in bug.md)";

	private ReportLinks() {
	}

	static URI github(ReportConfig config, String title, String body) {
		return link(config.issuesUrl() + "?title=" + encode(shorten(title)) + "&labels=" + encode(config.labels)
				+ "&template=bug_report.md&body=", body, 6000);
	}

	static URI mail(ReportConfig config, String subject, String body) {
		// mail programs expect CRLF and often refuse long links
		return link("mailto:" + config.email + "?subject=" + encode(shorten(subject)) + "&body=",
				body.replace("\r\n", "\n").replace("\n", "\r\n"), 1800);
	}

	/** The title made here is short; one pasted over it may not be. */
	private static String shorten(String title) {
		return title.length() <= 120 ? title : title.substring(0, 117) + "...";
	}

	/** @return true iff the whole body fits into the link */
	static boolean fits(URI link) {
		return !link.toString().contains(encode("(shortened; full text in bug.md)"));
	}

	private static URI link(String start, String body, int limit) {
		String encoded = encode(body);
		int keep = body.length();
		while (start.length() + encoded.length() > limit && keep > 0) {
			keep = keep * 9 / 10;
			if (keep > 0 && Character.isHighSurrogate(body.charAt(keep - 1))) {
				keep--;
			}
			encoded = encode(body.substring(0, keep) + CUT);
		}
		return URI.create(start + encoded);
	}

	private static String encode(String text) {
		try {
			return URLEncoder.encode(text, "UTF-8").replace("+", "%20");
		} catch (UnsupportedEncodingException e) {
			throw new AssertionError(e);
		}
	}
}
