package jsimgraph.jsimgt;

import static jsimgraph.jsimgt.TestModels.add;
import static jsimgraph.jsimgt.TestModels.connect;
import static jsimgraph.jsimgt.TestModels.st;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import common.CommonConstants;
import common.forkStrategies.CombFork;
import common.routingStrategies.LoadDependentRouting;
import common.routingStrategies.ProbabilityRouting;
import common.routingStrategies.WeightedRoundRobinRouting;
import common.xml.XMLReader;
import jsimgraph.definitions.JSimGraphModel;
import jsimgraph.jsimgt.TemplateSpec.GroupDef;
import log.LoggerParameters;

public class ReplicatorTest {

	private static final Object C = "C";

	private static Element clean(JSimGraphModel m) {
		Element root = TestModels.document(m);
		ModelGuard.scrub(root);
		return root;
	}

	/** Each argument is "groupId:count:station,station". */
	private static Element replicate(JSimGraphModel m, String... groups) throws JsimgtException {
		Element root = clean(m);
		apply(root, groups);
		return root;
	}

	private static Map<String, List<String>> apply(Element root, String... groups) throws JsimgtException {
		List<GroupDef> defs = new ArrayList<GroupDef>();
		Map<String, Integer> counts = new HashMap<String, Integer>();
		for (String g : groups) {
			String[] p = g.split(":");
			defs.add(new GroupDef(p[0], "${n}", Arrays.asList(p[2].split(","))));
			counts.put(p[0], Integer.valueOf(p[1]));
		}
		return Replicator.apply(root, defs, counts);
	}

	private static JSimGraphModel read(Element root) {
		JSimGraphModel m = new JSimGraphModel(null);
		XMLReader.parseXML((Element) indented(root).getElementsByTagName("sim").item(0), m);
		return m;
	}

	/** As in a saved file: JMT's reader counts on the whitespace between elements. */
	private static Element indented(Element root) {
		try {
			javax.xml.transform.Transformer t = javax.xml.transform.TransformerFactory.newInstance().newTransformer();
			t.setOutputProperty(javax.xml.transform.OutputKeys.INDENT, "yes");
			java.io.StringWriter out = new java.io.StringWriter();
			t.transform(new javax.xml.transform.dom.DOMSource(root), new javax.xml.transform.stream.StreamResult(out));
			return javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder()
					.parse(new org.xml.sax.InputSource(new java.io.StringReader(out.toString()))).getDocumentElement();
		} catch (Exception e) {
			throw new AssertionError(e);
		}
	}

	private static Object cls(JSimGraphModel m) {
		return m.getClassByName((String) C);
	}

	private static Set<String> targets(JSimGraphModel m, String source) {
		Set<String> names = new HashSet<String>();
		for (Object k : m.getForwardConnections(st(m, source))) {
			names.add(m.getStationName(k));
		}
		return names;
	}

	private static Set<String> set(String... s) {
		return new HashSet<String>(Arrays.asList(s));
	}

	private static String node(Element root, String name) {
		NodeList l = root.getElementsByTagName("node");
		for (int i = 0; i < l.getLength(); i++) {
			if (name.equals(((Element) l.item(i)).getAttribute("name"))) {
				return TestModels.xml((Element) l.item(i));
			}
		}
		throw new AssertionError("no node " + name);
	}

	private static double probability(JSimGraphModel m, String from, String to) {
		return ((ProbabilityRouting) m.getRoutingStrategy(st(m, from), cls(m))).getValues().get(st(m, to));
	}

	/** Src -> R -> {A, B} -> Out, with the given routing on R. */
	private static JSimGraphModel router() {
		JSimGraphModel m = TestModels.queue();
		m.setConnected(st(m, "Src"), st(m, "S"), false);
		m.setConnected(st(m, "S"), st(m, "Out"), false);
		add(m, "R", CommonConstants.STATION_TYPE_ROUTER);
		add(m, "B", CommonConstants.STATION_TYPE_SERVER);
		connect(m, "Src", "R");
		connect(m, "R", "S");
		connect(m, "R", "B");
		connect(m, "S", "Out");
		connect(m, "B", "Out");
		return m;
	}

	@Test
	public void n3ReplicatesStationAndConnections() throws Exception {
		JSimGraphModel m = read(replicate(TestModels.queue(), "g:3:S"));
		assertEquals(5, m.getStationKeys().size());
		assertEquals(set("S 1", "S 2", "S 3"), targets(m, "Src"));
		assertEquals(set("Out"), targets(m, "S 2"));
	}

	@Test
	public void countOfOneLeavesEverything() throws Exception {
		Element before = clean(TestModels.queue());
		Element after = clean(TestModels.queue());
		assertEquals(Arrays.asList("S"), apply(after, "g:1:S").get("S"));
		assertEquals(TestModels.xml(before), TestModels.xml(after));
	}

	@Test
	public void everyCopyHasTheSameSettings() throws Exception {
		JSimGraphModel m = TestModels.queue();
		Object s = st(m, "S");
		m.setStationNumberOfServers(s, 3);
		m.setStationQueueCapacity(s, 7);
		Element before = clean(m);
		Element after = replicate(m, "g:3:S");
		String expected = node(before, "S").replace("\"S\"", "\"S 2\"").replace(">S - ", ">S 2 - ");
		assertEquals(expected, node(after, "S 2"));
		JSimGraphModel back = read(after);
		assertEquals(Integer.valueOf(3), back.getStationNumberOfServers(st(back, "S 3")));
		assertEquals(Integer.valueOf(7), back.getStationQueueCapacity(st(back, "S 3")));
	}

	@Test
	public void probabilityIsSplitAmongTheCopies() throws Exception {
		JSimGraphModel m = router();
		ProbabilityRouting p = new ProbabilityRouting();
		m.setRoutingStrategy(st(m, "R"), cls(m), p);
		p.getValues().put(st(m, "S"), 0.6);
		p.getValues().put(st(m, "B"), 0.4);
		JSimGraphModel back = read(replicate(m, "g:3:S"));
		assertEquals(0.2, probability(back, "R", "S 1"), 1e-9);
		assertEquals(0.2, probability(back, "R", "S 3"), 1e-9);
		assertEquals(0.4, probability(back, "R", "B"), 1e-9);
	}

	@Test
	public void loadDependentProbabilitiesAreSplitToo() throws Exception {
		JSimGraphModel m = router();
		LoadDependentRouting ld = new LoadDependentRouting();
		m.setRoutingStrategy(st(m, "R"), cls(m), ld);
		Map<Object, Double> entries = new HashMap<Object, Double>();
		entries.put(st(m, "S"), 0.5);
		entries.put(st(m, "B"), 0.5);
		ld.getAllEmpiricalEntries().clear();
		ld.getAllEmpiricalEntries().put(1, entries);
		JSimGraphModel back = read(replicate(m, "g:2:S"));
		Map<Object, Double> got = ((LoadDependentRouting) back.getRoutingStrategy(st(back, "R"), cls(back))).getAllEmpiricalEntries().get(1);
		assertEquals(0.25, got.get(st(back, "S 2")), 1e-9);
		assertEquals(0.5, got.get(st(back, "B")), 1e-9);
	}

	@Test
	public void eachCopyGetsTheWeight() throws Exception {
		JSimGraphModel m = router();
		WeightedRoundRobinRouting w = new WeightedRoundRobinRouting();
		w.addStation(st(m, "S"));
		w.addStation(st(m, "B"));
		w.getWeights().put(st(m, "S"), 5);
		m.setRoutingStrategy(st(m, "R"), cls(m), w);
		JSimGraphModel back = read(replicate(m, "g:2:S"));
		Map<Object, Integer> got = ((WeightedRoundRobinRouting) back.getRoutingStrategy(st(back, "R"), cls(back))).getWeights();
		assertEquals(Integer.valueOf(5), got.get(st(back, "S 1")));
		assertEquals(Integer.valueOf(5), got.get(st(back, "S 2")));
		assertEquals(Integer.valueOf(1), got.get(st(back, "B")));
	}

	@Test
	public void internalConnectionsStayInsideTheCopy() throws Exception {
		JSimGraphModel m = TestModels.queue();
		m.setConnected(st(m, "S"), st(m, "Out"), false);
		add(m, "T", CommonConstants.STATION_TYPE_SERVER);
		connect(m, "S", "T");
		connect(m, "T", "Out");
		ProbabilityRouting p = new ProbabilityRouting();
		m.setRoutingStrategy(st(m, "S"), cls(m), p);
		p.getValues().put(st(m, "T"), 1.0);
		JSimGraphModel back = read(replicate(m, "g:2:S,T"));
		assertEquals(set("T 1"), targets(back, "S 1"));
		assertEquals(set("T 2"), targets(back, "S 2"));
		assertEquals(1.0, probability(back, "S 2", "T 2"), 1e-9);
	}

	@Test
	public void forkEntriesFollowTheCopies() throws Exception {
		JSimGraphModel m = TestModels.queue();
		m.setConnected(st(m, "Src"), st(m, "S"), false);
		m.setConnected(st(m, "S"), st(m, "Out"), false);
		add(m, "F", CommonConstants.STATION_TYPE_FORK);
		add(m, "J", CommonConstants.STATION_TYPE_JOIN);
		connect(m, "Src", "F");
		connect(m, "F", "S");
		connect(m, "S", "J");
		connect(m, "J", "Out");
		Element after = replicate(m, "g:3:S");
		String fork = node(after, "F");
		assertTrue(fork, fork.contains(">S 1<") && fork.contains(">S 2<") && fork.contains(">S 3<") && !fork.contains(">S<"));
		JSimGraphModel back = read(after);
		assertEquals(set("S 1", "S 2", "S 3"), targets(back, "F"));
		assertEquals(3, ((common.forkStrategies.ForkStrategy) back.getForkStrategy(st(back, "F"), cls(back))).getOutDetails() instanceof Map
				? ((Map<?, ?>) ((common.forkStrategies.ForkStrategy) back.getForkStrategy(st(back, "F"), cls(back))).getOutDetails()).size() : -1);
	}

	@Test
	public void refusesCombForkWhoseBranchCountWouldChange() throws Exception {
		JSimGraphModel m = TestModels.queue();
		m.setConnected(st(m, "Src"), st(m, "S"), false);
		add(m, "F", CommonConstants.STATION_TYPE_FORK);
		connect(m, "Src", "F");
		connect(m, "F", "S");
		m.setForkStrategy(st(m, "F"), cls(m), new CombFork());
		try {
			replicate(m, "g:2:S");
			fail("accepted");
		} catch (JsimgtException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("'F'"));
		}
	}

	@Test
	public void measuresAreRepeated() throws Exception {
		JSimGraphModel back = read(replicate(TestModels.queue(), "g:2:S"));
		Set<String> measured = new HashSet<String>();
		for (Object k : back.getMeasureKeys()) {
			measured.add(back.getStationName(back.getMeasureStation(k)));
		}
		assertEquals(set("S 1", "S 2"), measured);
	}

	@Test
	public void blockingRegionContainsTheCopies() throws Exception {
		JSimGraphModel m = TestModels.queue();
		Object region = m.addBlockingRegion("Reg", "FCR");
		m.addRegionStation(region, st(m, "S"));
		JSimGraphModel back = read(replicate(m, "g:2:S"));
		Object r = back.getRegionKeys().get(0);
		assertEquals(2, back.getBlockingRegionStations(r).size());
	}

	@Test
	public void referenceStationAndInitialJobsStayOnTheFirstCopy() throws Exception {
		JSimGraphModel m = new JSimGraphModel(null);
		add(m, "D", CommonConstants.STATION_TYPE_DELAY);
		add(m, "S", CommonConstants.STATION_TYPE_SERVER);
		Object c = m.addClass("C", CommonConstants.CLASS_TYPE_CLOSED, 0, 0.0, 10, null);
		m.setClassRefStation(c, st(m, "D"));
		connect(m, "D", "S");
		connect(m, "S", "D");
		m.setPreloadedJobs(st(m, "D"), c, 10);
		JSimGraphModel back = read(replicate(m, "g:2:D"));
		assertEquals("D 1", back.getStationName(back.getClassRefStation(cls(back))));
		assertEquals(Integer.valueOf(10), back.getPreloadedJobs(st(back, "D 1"), cls(back)));
		assertEquals(Integer.valueOf(0), back.getPreloadedJobs(st(back, "D 2"), cls(back)));
	}

	@Test
	public void eachCopiedLoggerGetsItsOwnFileUnlessItIsGlobal() throws Exception {
		JSimGraphModel m = TestModels.queueWithLogger();
		((LoggerParameters) m.getLoggingParameters(st(m, "Log"))).name = "Log.csv";
		Element after = replicate(m, "g:2:Log");
		assertTrue(node(after, "Log 2").contains(">Log 2.csv<"));
		ModelGuard.check(after);
		assertTrue(node(replicate(TestModels.queueWithLogger(), "g:2:Log"), "Log 2").contains(">global.csv<"));
	}

	@Test
	public void refusesNameClashWithoutChangingAnything() throws Exception {
		JSimGraphModel m = TestModels.queue();
		add(m, "S 2", CommonConstants.STATION_TYPE_SERVER);
		Element root = clean(m);
		String before = TestModels.xml(root);
		try {
			apply(root, "g:2:S");
			fail("accepted");
		} catch (JsimgtException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("S 2"));
		}
		assertEquals(before, TestModels.xml(root));
	}

	@Test
	public void refusesToGrowPastTheLimits() throws Exception {
		Element root = clean(TestModels.queue());
		String before = TestModels.xml(root);
		try {
			apply(root, "g:" + (Limits.MAX_STATIONS + 1) + ":S");
			fail("accepted");
		} catch (JsimgtException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("too large"));
		}
		assertEquals(before, TestModels.xml(root));
		try {
			apply(root, "a:200:S", "b:200:Out");
			fail("accepted");
		} catch (JsimgtException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("too large"));
		}
		assertEquals(before, TestModels.xml(root));
	}
}
