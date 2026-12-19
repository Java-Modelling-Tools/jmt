package jsimgraph.jsimgt.share;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.util.List;

import org.junit.Test;

public class TemplateIndexTest {
	private static final String H = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

	private static List<TemplateIndex.Entry> parse(String xml) throws Exception {
		return TemplateIndex.parse(new ByteArrayInputStream(xml.getBytes("UTF-8")));
	}

	private static String t(String file, String sha) {
		return "<template file=\"" + file + "\" name=\"N " + file + "\" author=\"A\" version=\"1.0\" date=\"2026-01-01\" description=\"D\" sha256=\"" + sha + "\"/>";
	}

	@Test
	public void parsesValidEntries() throws Exception {
		List<TemplateIndex.Entry> l = parse("<templates>" + t("a.jsimgt", H) + t("b-1.jsimgt", H) + "</templates>");
		assertEquals(2, l.size());
		assertEquals("a", l.get(0).slug);
		assertEquals("1.0", l.get(0).version);
		assertEquals(H, l.get(0).sha256);
	}

	@Test
	public void skipsBadEntries() throws Exception {
		String xml = "<templates>" + t("../x.jsimgt", H) + t("A.jsimgt", H) + t("c.jsimgt", "abc") + t("ok.jsimgt", H)
				+ t("ok.jsimgt", H) + "<template file=\"m.jsimgt\" name=\"&lt;html&gt;\" version=\"1\" sha256=\"" + H + "\"/></templates>";
		List<TemplateIndex.Entry> l = parse(xml);
		assertEquals(1, l.size());
		assertEquals("ok", l.get(0).slug);
	}

	@Test
	public void rejectsDoctype() throws Exception {
		try {
			parse("<!DOCTYPE templates [<!ENTITY x \"y\">]><templates/>");
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.INVALID, e.kind);
		}
	}

	@Test
	public void versionsAndSlugs() throws Exception {
		assertTrue(Versions.compare("1.2", "1.10") < 0);
		assertEquals(0, Versions.compare("1", "1.0"));
		assertTrue(Versions.compare("2", "1.9.9") > 0);
		assertTrue(Slug.valid("a-b1"));
		assertFalse(Slug.valid("-a"));
		assertFalse(Slug.valid(new String(new char[65]).replace('\0', 'a')));
		assertEquals("a-b", Slug.fromFileName("a-b.jsimgt"));
		for (String bad : new String[] { "a.txt", "../a.jsimgt", "A.jsimgt", "a/b.jsimgt", ".jsimgt" }) {
			try {
				Slug.fromFileName(bad);
				fail(bad);
			} catch (ShareException e) {
				assertEquals(ShareException.Kind.INVALID, e.kind);
			}
		}
	}
}
