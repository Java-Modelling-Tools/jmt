package common.update;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the Textile release notes (README.textile) into an HTML fragment for a JEditorPane.
 * Only the subset our notes use: h1.-h3. headings, "* " bullets, paragraphs, @code@, *bold* and
 * "text":url links. The text is HTML-escaped first, so markup in the file is shown as text.
 */
public final class ReleaseNotesFormatter {

	private static final Pattern HEADING = Pattern.compile("h([1-3])\\.\\s+(.*)");
	private static final Pattern CODE = Pattern.compile("@([^@]+)@");
	private static final Pattern BOLD = Pattern.compile("\\*([^*\\s][^*]*?)\\*");
	private static final Pattern LINK = Pattern.compile("&quot;(.+?)&quot;:(https?://\\S+)");

	private ReleaseNotesFormatter() {
	}

	public static String toHtml(String textile) {
		if (textile == null || textile.trim().isEmpty()) {
			return "";
		}
		StringBuilder html = new StringBuilder();
		StringBuilder paragraph = new StringBuilder();
		boolean inList = false;
		for (String raw : textile.replace("\r", "").split("\n", -1)) {
			String line = escape(raw.trim());
			Matcher h = HEADING.matcher(line);
			boolean bullet = line.startsWith("* ");
			if (line.isEmpty() || h.matches() || bullet) {
				flush(html, paragraph);
			}
			if (inList && !bullet) {
				html.append("</ul>");
				inList = false;
			}
			if (h.matches()) {
				html.append("<h").append(h.group(1)).append('>').append(inline(h.group(2))).append("</h").append(h.group(1)).append('>');
			} else if (bullet) {
				if (!inList) {
					html.append("<ul>");
					inList = true;
				}
				html.append("<li>").append(inline(line.substring(2).trim())).append("</li>");
			} else if (!line.isEmpty()) {
				paragraph.append(paragraph.length() == 0 ? "" : " ").append(line);
			}
		}
		flush(html, paragraph);
		if (inList) {
			html.append("</ul>");
		}
		return html.toString();
	}

	private static void flush(StringBuilder html, StringBuilder paragraph) {
		if (paragraph.length() > 0) {
			html.append("<p>").append(inline(paragraph.toString())).append("</p>");
			paragraph.setLength(0);
		}
	}

	/** Applies links and bold outside @code@ spans, so names like open_1class or a*b stay untouched. */
	private static String inline(String text) {
		StringBuilder out = new StringBuilder();
		Matcher code = CODE.matcher(text);
		int last = 0;
		while (code.find()) {
			out.append(linksAndBold(text.substring(last, code.start()))).append("<code>").append(code.group(1)).append("</code>");
			last = code.end();
		}
		return out.append(linksAndBold(text.substring(last))).toString();
	}

	private static String linksAndBold(String text) {
		String linked = LINK.matcher(text).replaceAll("<a href=\"$2\">$1</a>");
		return BOLD.matcher(linked).replaceAll("<b>$1</b>");
	}

	private static String escape(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}
}
