package common.update;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ReleaseNotesFormatterTest {

	@Test
	void headingsBulletsAndCode() {
		String html = ReleaseNotesFormatter.toHtml("h2. What's new\n\nh3. JSIM\n\n* Fixed @.jsimg@ loading\n* Second\n\nPlain text.");
		assertTrue(html.contains("<h2>What's new</h2>"), html);
		assertTrue(html.contains("<h3>JSIM</h3>"), html);
		assertTrue(html.contains("<ul><li>Fixed <code>.jsimg</code> loading</li><li>Second</li></ul>"), html);
		assertTrue(html.contains("<p>Plain text.</p>"), html);
	}

	@Test
	void underscoresInCodeAreKept() {
		assertTrue(ReleaseNotesFormatter.toHtml("* @open_1class_3stat_fork@").contains("<code>open_1class_3stat_fork</code>"));
	}

	@Test
	void boldAndLinks() {
		String html = ReleaseNotesFormatter.toHtml("Please *uninstall* first. See \"the site\":https://jmt.sourceforge.net/ now.");
		assertTrue(html.contains("<b>uninstall</b>"), html);
		assertTrue(html.contains("<a href=\"https://jmt.sourceforge.net/\">the site</a>"), html);
	}

	@Test
	void markupInTheFileIsEscaped() {
		String html = ReleaseNotesFormatter.toHtml("* <script>alert(1)</script> & co");
		assertFalse(html.contains("<script>"), html);
		assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt; &amp; co"), html);
	}

	@Test
	void emptyInput() {
		assertEquals("", ReleaseNotesFormatter.toHtml(null));
		assertEquals("", ReleaseNotesFormatter.toHtml("  \n"));
	}
}
