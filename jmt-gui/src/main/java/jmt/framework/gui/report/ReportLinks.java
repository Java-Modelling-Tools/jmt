package jmt.framework.gui.report;

import java.io.UnsupportedEncodingException;
import java.net.URI;
import java.net.URLEncoder;

/** The links that open a filled-in GitHub issue or email draft. */
public final class ReportLinks {

	public static final String ISSUES = "https://github.com/Java-Modelling-Tools/jmt/issues/new";
	public static final String ADDRESS = "jmt@univaq.it";
	private static final String CUT = "\n(shortened; full text in bug.md)";

	private ReportLinks() {
	}

	public static URI github(String title, String body) {
		return link(ISSUES + "?title=" + encode(title) + "&body=", body, 6000);
	}

	public static URI mail(String subject, String body) {
		// mail programs expect CRLF and often refuse long links
		return link("mailto:" + ADDRESS + "?subject=" + encode(subject) + "&body=",
				body.replace("\r\n", "\n").replace("\n", "\r\n"), 1800);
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
