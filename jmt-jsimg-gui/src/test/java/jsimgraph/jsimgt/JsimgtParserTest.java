package jsimgraph.jsimgt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import org.junit.Test;

public class JsimgtParserTest {

	static final String PARALLEL = "<jsimgt version=\"1\"><meta name=\"Parallel\" author=\"a\"/>"
			+ "<parameters><int name=\"n\" label=\"Number of queue stations\" default=\"2\" min=\"1\" max=\"100\"/></parameters>"
			+ "<stations><station id=\"fork\" kind=\"Fork\"/>"
			+ "<repeat id=\"q\" count=\"${n}\" index=\"i\"><station id=\"srv\" kind=\"Server\" name=\"Queue ${i}\"/></repeat>"
			+ "<station id=\"join\" kind=\"Join\"/></stations>"
			+ "<connections><connect from=\"fork\" to=\"q.srv\" routing=\"equal\"/><connect from=\"q.srv\" to=\"join\"/></connections>"
			+ "<editors><edit target=\"fork\" label=\"Edit Fork\"/><edit target=\"q.srv\" label=\"Edit Queue\"/></editors></jsimgt>";

	static TemplateSpec parse(String xml) throws JsimgtException {
		return JsimgtParser.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
	}

	static String with(String stations, String connections) {
		return "<jsimgt version=\"1\"><meta name=\"t\"/><stations>" + stations + "</stations><connections>" + connections + "</connections></jsimgt>";
	}

	private static void rejects(String xml, String messagePart) {
		try {
			parse(xml);
			fail("expected JsimgtException");
		} catch (JsimgtException e) {
			assertTrue("message was: " + e.getMessage(), e.getMessage().contains(messagePart));
		}
	}

	@Test
	public void parsesMinimalParallel() throws Exception {
		TemplateSpec s = parse(PARALLEL);
		assertEquals("Parallel", s.meta().name);
		assertEquals(1, s.params().size());
		assertEquals(3, s.body().size());
		assertEquals(2, s.connections().size());
		assertEquals("q.srv", s.connections().get(0).to);
		assertEquals(2, s.editors().size());
		assertEquals("equal", s.connections().get(1).routing);
	}

	@Test
	public void rejectsDoctype() {
		rejects("<!DOCTYPE x [<!ENTITY e SYSTEM \"file:///etc/passwd\">]>" + PARALLEL, "DOCTYPE");
	}

	@Test
	public void rejectsUnknownKind() {
		rejects(with("<station id=\"a\" kind=\"Bogus\"/>", ""), "Bogus");
	}

	@Test
	public void rejectsUnknownAttribute() {
		rejects(with("<station id=\"a\" kind=\"Fork\" evil=\"1\"/>", ""), "evil");
	}

	@Test
	public void rejectsDuplicateId() {
		rejects(with("<station id=\"a\" kind=\"Fork\"/><station id=\"a\" kind=\"Join\"/>", ""), "Duplicate id 'a'");
	}

	@Test
	public void rejectsUnresolvedConnectTarget() {
		rejects(with("<station id=\"a\" kind=\"Fork\"/>", "<connect from=\"a\" to=\"nope\"/>"), "nope");
	}

	@Test
	public void rejectsPartialSelectorOfNestedStation() {
		rejects(with("<repeat id=\"q\" count=\"2\"><station id=\"s\" kind=\"Server\"/></repeat>", "<connect from=\"s\" to=\"s\"/>"), "'s'");
	}

	@Test
	public void rejectsOversizeFile() {
		StringBuilder sb = new StringBuilder(PARALLEL.substring(0, PARALLEL.length() - 8));
		while (sb.length() <= Limits.MAX_FILE_BYTES) {
			sb.append("<!-- padding padding padding padding padding padding -->");
		}
		sb.append("</jsimgt>");
		rejects(sb.toString(), "too large");
	}

	@Test
	public void rejectsOversizeImage() {
		String img = Base64.getEncoder().encodeToString(new byte[Limits.MAX_IMAGE_BYTES + 1]);
		rejects("<jsimgt version=\"1\"><meta name=\"t\"/><image>" + img + "</image><stations/></jsimgt>", "image");
	}

	@Test
	public void rejectsNestingDeeperThanLimit() {
		String s = "<station id=\"s\" kind=\"Server\"/>";
		for (int d = 0; d <= Limits.MAX_NESTING; d++) {
			s = "<repeat id=\"r" + d + "\" count=\"1\">" + s + "</repeat>";
		}
		rejects(with(s, ""), "nesting");
	}

	@Test
	public void rejectsNonXml() {
		rejects("not xml at all", "valid .jsimgt");
	}

	@Test
	public void rejectsMarkupInUserVisibleText() {
		rejects(PARALLEL.replace("label=\"Number of queue stations\"", "label=\"&lt;html&gt;&lt;img src='http://evil/x.png'&gt;\""), "markup");
		rejects(PARALLEL.replace("<meta name=\"Parallel\"", "<meta tooltip=\"&lt;html&gt;x\" name=\"Parallel\""), "markup");
		rejects(PARALLEL.replace("label=\"Edit Fork\"", "label=\"a&lt;b\""), "markup");
		rejects(PARALLEL.replace("name=\"Queue ${i}\"", "name=\"&lt;html&gt;\""), "markup");
	}

	@Test
	public void rejectsTooManyConnections() {
		StringBuilder sb = new StringBuilder();
		for (int i = 0; i <= Limits.MAX_CONNECTS; i++) {
			sb.append("<connect from=\"a\" to=\"a\"/>");
		}
		rejects(with("<station id=\"a\" kind=\"Fork\"/>", sb.toString()), "connections");
	}
}
