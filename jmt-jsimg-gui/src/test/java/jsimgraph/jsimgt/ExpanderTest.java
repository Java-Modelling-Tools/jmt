package jsimgraph.jsimgt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;

import jsimgraph.jsimgt.ExpandedGraph.GEdge;
import jsimgraph.jsimgt.ExpandedGraph.GNode;

public class ExpanderTest {

	static final String PAR = "<jsimgt version=\"1\"><meta name=\"p\"/>"
			+ "<parameters><int name=\"n\" label=\"N\" default=\"2\" min=\"0\" max=\"2000000\"/>"
			+ "<choice name=\"mode\" label=\"Mode\" default=\"open\"><option value=\"open\"/><option value=\"closed\"/></choice></parameters>"
			+ "<stations><station id=\"fork\" kind=\"Fork\"/>"
			+ "<repeat id=\"q\" count=\"${n}\"><station id=\"srv\" kind=\"Server\" name=\"Queue ${i}\"/></repeat>"
			+ "<station id=\"join\" kind=\"Join\"/>"
			+ "<when test=\"${mode} = closed\"><station id=\"src\" kind=\"Source\"/><station id=\"snk\" kind=\"Sink\"/></when></stations>"
			+ "<connections><connect from=\"fork\" to=\"q.srv\" routing=\"roundrobin\"/><connect from=\"q.srv\" to=\"join\"/></connections></jsimgt>";

	static final String NESTED = "<jsimgt version=\"1\"><meta name=\"c\"/>"
			+ "<parameters><int name=\"nodes\" label=\"Nodes\" default=\"2\" min=\"0\"/>"
			+ "<int name=\"osds\" label=\"OSDs for Node\" default=\"1\" min=\"0\" max=\"10\" per=\"node\"/></parameters>"
			+ "<stations><repeat id=\"node\" count=\"${nodes}\"><station id=\"n\" kind=\"Server\" name=\"Node ${i}\"/>"
			+ "<repeat id=\"osd\" count=\"${osds}\" index=\"j\"><station id=\"d\" kind=\"Server\" name=\"OSD ${j}\"/></repeat></repeat></stations>"
			+ "<connections><connect from=\"node.n\" to=\"node.osd.d\"/></connections></jsimgt>";

	static Map<String, String> v(String... kv) {
		Map<String, String> m = new HashMap<String, String>();
		for (int i = 0; i < kv.length; i += 2) {
			m.put(kv[i], kv[i + 1]);
		}
		return m;
	}

	static ExpandedGraph expand(String xml, Map<String, String> vals) throws JsimgtException {
		return Expander.expand(JsimgtParserTest.parse(xml), vals);
	}

	private static void rejects(String xml, Map<String, String> vals, String part) throws Exception {
		try {
			expand(xml, vals);
			fail("expected JsimgtException");
		} catch (JsimgtException e) {
			assertTrue("message was: " + e.getMessage(), e.getMessage().contains(part));
		}
	}

	@Test
	public void parallelWithThreeQueues() throws Exception {
		ExpandedGraph g = expand(PAR, v("n", "3"));
		assertEquals(5, g.nodes().size());
		assertEquals(6, g.edges().size());
		assertEquals("Queue 0", g.nodes().get(1).name);
		assertEquals("Queue 2", g.nodes().get(3).name);
		assertEquals("q[2].srv", g.nodes().get(3).key);
		assertEquals("q.srv", g.nodes().get(3).group);
		assertEquals("roundrobin", g.edges().get(0).routing);
	}

	@Test
	public void zeroCountLeavesNoDanglingEdges() throws Exception {
		ExpandedGraph g = expand(PAR, v("n", "0"));
		assertEquals(2, g.nodes().size());
		assertEquals(0, g.edges().size());
	}

	@Test
	public void whenIncludesOrExcludes() throws Exception {
		assertEquals(3, expand(PAR, v("n", "1", "mode", "open")).nodes().size());
		assertEquals(5, expand(PAR, v("n", "1", "mode", "closed")).nodes().size());
	}

	@Test
	public void nestedRepeatWithPerInstanceCount() throws Exception {
		ExpandedGraph g = expand(NESTED, v("nodes", "2", "osds[0]", "1", "osds[1]", "3"));
		int osds = 0;
		boolean found = false;
		for (GNode n : g.nodes()) {
			if ("node.osd.d".equals(n.group)) {
				osds++;
			}
			found |= "node[1].osd[2].d".equals(n.key);
		}
		assertEquals(4, osds);
		assertTrue(found);
		assertEquals(4, g.edges().size()); // paired on the node index
	}

	@Test
	public void sameRepeatPairsAndDifferentRepeatsCross() throws Exception {
		String same = "<jsimgt version=\"1\"><meta name=\"s\"/><stations><repeat id=\"r\" count=\"3\"><station id=\"a\" kind=\"Server\"/><station id=\"b\" kind=\"Server\"/></repeat></stations>"
				+ "<connections><connect from=\"r.a\" to=\"r.b\"/></connections></jsimgt>";
		assertEquals(3, expand(same, v()).edges().size());
		String cross = "<jsimgt version=\"1\"><meta name=\"s\"/><stations><repeat id=\"r1\" count=\"2\"><station id=\"a\" kind=\"Server\"/></repeat>"
				+ "<repeat id=\"r2\" count=\"3\"><station id=\"b\" kind=\"Server\"/></repeat></stations>"
				+ "<connections><connect from=\"r1.a\" to=\"r2.b\"/></connections></jsimgt>";
		assertEquals(6, expand(cross, v()).edges().size());
	}

	@Test
	public void hostileCountsAreRejectedBeforeBuilding() throws Exception {
		rejects(PAR, v("n", "1000000"), "limit");
		String nested = "<jsimgt version=\"1\"><meta name=\"s\"/><stations><repeat id=\"a\" count=\"100\"><repeat id=\"b\" count=\"100\"><station id=\"s\" kind=\"Server\"/></repeat></repeat></stations></jsimgt>";
		rejects(nested, v(), "limit");
	}

	@Test
	public void invalidValuesNameTheParameter() throws Exception {
		rejects(PAR, v("n", "abc"), "'n'");
		rejects(PAR, v("n", "-1"), "'n'");
		rejects(PAR, v("mode", "weird"), "'mode'");
		rejects(NESTED, v("nodes", "1", "osds[0]", "11"), "osds");
		rejects(NESTED, v("nodes", "1", "osds[0]", ""), "osds");
	}

	@Test
	public void fieldsFollowTheCurrentCounts() throws Exception {
		TemplateSpec s = JsimgtParserTest.parse(NESTED);
		List<Expander.Field> one = Expander.fields(s, v("nodes", "1"));
		List<Expander.Field> three = Expander.fields(s, v("nodes", "3"));
		assertEquals(2, one.size()); // nodes + osds[0]
		assertEquals(4, three.size());
		assertEquals("osds[2]", three.get(3).key);
	}

	@Test
	public void connectionsCanBeConditional() throws Exception {
		String xml = "<jsimgt version=\"1\"><meta name=\"w\"/><parameters><choice name=\"mode\" label=\"m\" default=\"open\"><option value=\"open\"/><option value=\"closed\"/></choice></parameters>"
				+ "<stations><station id=\"a\" kind=\"Server\"/><station id=\"b\" kind=\"Server\"/></stations>"
				+ "<connections><connect from=\"a\" to=\"b\"/><connect from=\"b\" to=\"a\" when=\"${mode} = closed\"/></connections></jsimgt>";
		assertEquals(1, expand(xml, v("mode", "open")).edges().size());
		assertEquals(2, expand(xml, v("mode", "closed")).edges().size());
	}

	@Test
	public void tooManyWizardFieldsAreRejected() throws Exception {
		String xml = "<jsimgt version=\"1\"><meta name=\"f\"/><parameters><int name=\"k\" label=\"K\" default=\"1\" per=\"r\"/></parameters>"
				+ "<stations><repeat id=\"r\" count=\"300\"><station id=\"s\" kind=\"Server\"/></repeat></stations></jsimgt>";
		rejects(xml, v(), "parameters");
	}

	@Test(timeout = 5000)
	public void connectionsToAbsentGroupsAreCheap() throws Exception {
		StringBuilder c = new StringBuilder();
		for (int i = 0; i < Limits.MAX_CONNECTS; i++) {
			c.append("<connect from=\"r.s\" to=\"x\"/>");
		}
		String xml = "<jsimgt version=\"1\"><meta name=\"h\"/><parameters><int name=\"n\" label=\"n\" default=\"1\"/></parameters>"
				+ "<stations><repeat id=\"r\" count=\"900\"><station id=\"s\" kind=\"Server\"/></repeat><when test=\"${n} = 0\"><station id=\"x\" kind=\"Sink\"/></when></stations>"
				+ "<connections>" + c + "</connections></jsimgt>";
		assertEquals(0, expand(xml, v()).edges().size());
	}
}
