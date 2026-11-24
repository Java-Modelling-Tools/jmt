package jsimgraph.jsimgt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import jsimgraph.jsimgt.ExpandedGraph.GNode;

public class LayoutTest {

	private static Map<GNode, double[]> layout(ExpandedGraph g) {
		return Layout.compute(g);
	}

	private static GNode byKey(ExpandedGraph g, String key) {
		for (GNode n : g.nodes()) {
			if (n.key.equals(key)) {
				return n;
			}
		}
		throw new AssertionError(key);
	}

	@Test
	public void parallelIsLayered() throws Exception {
		ExpandedGraph g = ExpanderTest.expand(ExpanderTest.PAR, ExpanderTest.v("n", "3"));
		Map<GNode, double[]> p = layout(g);
		double[] fork = p.get(byKey(g, "fork")), join = p.get(byKey(g, "join"));
		double[] s0 = p.get(byKey(g, "q[0].srv")), s1 = p.get(byKey(g, "q[1].srv")), s2 = p.get(byKey(g, "q[2].srv"));
		assertTrue(fork[0] < s0[0] && s0[0] < join[0]);
		assertEquals(s0[0], s1[0], 0);
		assertEquals(s0[0], s2[0], 0);
		assertEquals(Layout.ROW_SPACING, s1[1] - s0[1], 0);
		assertEquals(Layout.ROW_SPACING, s2[1] - s1[1], 0);
		assertEquals(s1[1], fork[1], 0);
		assertEquals(s1[1], join[1], 0);
	}

	@Test
	public void nestedGraphHasNoOverlaps() throws Exception {
		ExpandedGraph g = ExpanderTest.expand(ExpanderTest.NESTED, ExpanderTest.v("nodes", "2", "osds[0]", "3", "osds[1]", "2"));
		Set<String> seen = new HashSet<String>();
		for (double[] xy : layout(g).values()) {
			assertTrue("overlap at " + xy[0] + "," + xy[1], seen.add(xy[0] + "," + xy[1]));
		}
		assertEquals(g.nodes().size(), seen.size());
	}

	@Test
	public void cyclesTerminateAndPlaceEveryNode() throws Exception {
		String xml = "<jsimgt version=\"1\"><meta name=\"c\"/><stations><station id=\"a\" kind=\"Server\"/><station id=\"b\" kind=\"Server\"/><station id=\"c\" kind=\"Server\"/></stations>"
				+ "<connections><connect from=\"a\" to=\"b\"/><connect from=\"b\" to=\"c\"/><connect from=\"c\" to=\"a\"/></connections></jsimgt>";
		ExpandedGraph g = ExpanderTest.expand(xml, ExpanderTest.v());
		Map<GNode, double[]> p = layout(g);
		assertEquals(3, p.size());
		assertTrue(p.get(byKey(g, "a"))[0] < p.get(byKey(g, "b"))[0]);
		assertTrue(p.get(byKey(g, "b"))[0] < p.get(byKey(g, "c"))[0]);
	}

	@Test
	public void emptyGraphGivesEmptyMap() throws Exception {
		ExpandedGraph g = ExpanderTest.expand(ExpanderTest.PAR, ExpanderTest.v("n", "0", "mode", "open"));
		assertEquals(2, layout(g).size());
		String empty = "<jsimgt version=\"1\"><meta name=\"e\"/><stations/></jsimgt>";
		assertEquals(0, layout(ExpanderTest.expand(empty, ExpanderTest.v())).size());
	}
}
