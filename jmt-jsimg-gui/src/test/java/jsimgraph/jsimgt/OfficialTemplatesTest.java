package jsimgraph.jsimgt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.Test;

import jsimgraph.jsimgt.ExpandedGraph.GNode;

/** Golden structure of the four re-created official templates (Ceph and RAID are reconstructions; see the files). */
public class OfficialTemplatesTest {

	private static TemplateSpec load(String name) throws Exception {
		InputStream in = OfficialTemplatesTest.class.getResourceAsStream("/jsimgraph/jsimgt/examples/" + name + ".jsimgt");
		assertTrue(name + " missing", in != null);
		try {
			return JsimgtParser.parse(in);
		} finally {
			in.close();
		}
	}

	private static void check(String name, int nodes, int edges, String... kv) throws Exception {
		ExpandedGraph g = Expander.expand(load(name), ExpanderTest.v(kv));
		assertEquals(name + " nodes", nodes, g.nodes().size());
		assertEquals(name + " edges", edges, g.edges().size());
		Set<String> seen = new HashSet<String>();
		for (Map.Entry<GNode, double[]> e : Layout.compute(g).entrySet()) {
			assertTrue("overlap in " + name, seen.add(e.getValue()[0] + "," + e.getValue()[1]));
		}
		assertEquals(nodes, seen.size());
	}

	@Test
	public void parallel() throws Exception {
		check("Parallel", 3, 2, "n", "1");
		check("Parallel", 5, 6, "n", "3");
	}

	@Test
	public void threeTierIntranet() throws Exception {
		check("ThreeTierIntranet", 7, 7);
		check("ThreeTierIntranet", 10, 13, "web", "2", "app", "3", "data", "1");
	}

	@Test
	public void ceph() throws Exception {
		check("Ceph", 11, 14, "mode", "open", "nodes", "2", "osds[0]", "2", "osds[1]", "3");
		check("Ceph", 9, 13, "mode", "closed", "nodes", "2", "osds[0]", "2", "osds[1]", "3");
	}

	@Test
	public void raid() throws Exception {
		check("RAID", 5, 6, "level", "raid0", "n", "3");
		check("RAID", 4, 4, "level", "raid1");
		check("RAID", 10, 12, "level", "raid01", "n", "2");
		check("RAID", 14, 18, "level", "raid10", "n", "3");
	}
}
