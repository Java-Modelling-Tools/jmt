package jsimgraph.jsimgt;

import static jsimgraph.jsimgt.TestModels.add;
import static jsimgraph.jsimgt.TestModels.connect;
import static jsimgraph.jsimgt.TestModels.group;
import static jsimgraph.jsimgt.TestModels.intParam;
import static jsimgraph.jsimgt.TestModels.parse;
import static jsimgraph.jsimgt.TestModels.st;
import static jsimgraph.jsimgt.TestModels.template;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.junit.Test;
import org.w3c.dom.Element;

import common.CommonConstants;
import common.distributions.Deterministic;
import common.distributions.Distribution;
import common.distributions.Exponential;
import common.forkStrategies.ForkStrategy;
import common.routingStrategies.LoadDependentRouting;
import common.routingStrategies.ProbabilityRouting;
import jsimgraph.definitions.JMTPoint;
import jsimgraph.definitions.JSimGraphModel;

public class ModelTemplateTest {

	private static final String N = intParam("n", 3, 1, 8);
	private static final String S = intParam("s", 2, 1, 16);

	private static Map<String, String> v(String... pairs) {
		Map<String, String> m = new HashMap<String, String>();
		for (int i = 0; i < pairs.length; i += 2) {
			m.put(pairs[i], pairs[i + 1]);
		}
		return m;
	}

	private static JSimGraphModel make(String template, String... values) throws JsimgtException {
		JSimGraphModel m = new JSimGraphModel(null);
		ModelTemplate.instantiate(parse(template), v(values), m);
		return m;
	}

	private static Object cls(JSimGraphModel m) {
		return m.getClassByName("C");
	}

	private static void refused(String template, String reason, String... values) {
		try {
			make(template, values);
			fail("accepted");
		} catch (JsimgtException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(reason));
		}
	}

	private static double mean(Object distribution) {
		Distribution d = (Distribution) distribution;
		return 1 / (Double) d.getParameter(0).getValue();
	}

	private static String sim(JSimGraphModel m) {
		Element root = TestModels.document(m);
		ModelGuard.scrub(root);
		return TestModels.xml((Element) root.getElementsByTagName("sim").item(0));
	}

	@Test
	public void withOneCopyTheModelIsTheOriginal() throws Exception {
		JSimGraphModel original = TestModels.queue();
		original.setStationQueueCapacity(st(original, "S"), 7);
		String t = template(original, intParam("n", 1, 1, 8), group("g", "n", "S"), "");
		assertEquals(sim(original), sim(make(t)));
	}

	@Test
	public void serversBindingReachesEveryCopyAndItsServerType() throws Exception {
		String t = template(TestModels.queue(), N + S, group("g", "n", "S"), "<bind param=\"s\" target=\"servers\" station=\"S\"/>");
		JSimGraphModel m = make(t, "s", "5");
		for (String name : new String[] { "S 1", "S 2", "S 3" }) {
			assertEquals(Integer.valueOf(5), m.getStationNumberOfServers(st(m, name)));
			assertEquals(5, m.getServerTypes(st(m, name)).get(0).getNumOfServers());
		}
	}

	@Test
	public void meanBindingsSetServiceAndInterarrival() throws Exception {
		String t = template(TestModels.queue(), N + S + intParam("a", 4, 1, 100), group("g", "n", "S"),
				"<bind param=\"s\" target=\"mean\" station=\"S\" class=\"C\"/><bind param=\"a\" target=\"mean\" class=\"C\"/>");
		JSimGraphModel m = make(t);
		assertEquals(2, mean(m.getServiceTimeDistribution(st(m, "S 3"), cls(m))), 1e-9);
		assertEquals(4, mean(m.getClassDistribution(cls(m))), 1e-9);
	}

	@Test
	public void populationBindingMovesTheInitialJobsToo() throws Exception {
		JSimGraphModel closed = new JSimGraphModel(null);
		add(closed, "D", CommonConstants.STATION_TYPE_DELAY);
		add(closed, "S", CommonConstants.STATION_TYPE_SERVER);
		Object c = closed.addClass("C", CommonConstants.CLASS_TYPE_CLOSED, 0, 0.0, 10, null);
		closed.setClassRefStation(c, st(closed, "D"));
		connect(closed, "D", "S");
		connect(closed, "S", "D");
		closed.setPreloadedJobs(st(closed, "D"), c, 10);
		String t = template(closed, intParam("p", 10, 1, 100), "", "<bind param=\"p\" target=\"population\" class=\"C\"/>");
		JSimGraphModel m = make(t, "p", "4");
		assertEquals(Integer.valueOf(4), m.getClassPopulation(cls(m)));
		assertEquals(Integer.valueOf(4), m.getPreloadedJobsNumber(cls(m)));
	}

	@Test
	public void refusesWhatCannotBeBound() throws Exception {
		JSimGraphModel det = TestModels.queue();
		det.setServiceTimeDistribution(st(det, "S"), cls(det), new Deterministic());
		refused(template(det, S, "", "<bind param=\"s\" target=\"mean\" station=\"S\" class=\"C\"/>"), "exponential");
		refused(template(TestModels.queue(), S, "", "<bind param=\"s\" target=\"servers\" station=\"Out\"/>"), "Out");
	}

	@Test
	public void valuesAreRangeChecked() {
		String t = template(TestModels.queue(), N, group("g", "n", "S"), "");
		refused(t, "n", "n", "9");
		refused(t, "n", "n", "0");
		refused(t, "n", "n", "many");
	}

	@Test
	public void routingSurvivesAMinifiedFile() throws Exception {
		JSimGraphModel original = TestModels.queue();
		ProbabilityRouting p = new ProbabilityRouting();
		original.setRoutingStrategy(st(original, "Src"), cls(original), p);
		p.getValues().put(st(original, "S"), 1.0);
		JSimGraphModel m = make(template(original, N, group("g", "n", "S"), ""), "n", "4");
		ProbabilityRouting got = (ProbabilityRouting) m.getRoutingStrategy(st(m, "Src"), cls(m));
		assertEquals(0.25, got.getValues().get(st(m, "S 4")), 1e-9);
	}

	@Test
	public void loadDependentRoutingSurvivesAMinifiedFile() throws Exception {
		JSimGraphModel original = TestModels.queue();
		LoadDependentRouting ld = new LoadDependentRouting();
		original.setRoutingStrategy(st(original, "Src"), cls(original), ld);
		Map<Object, Double> entries = new HashMap<Object, Double>();
		entries.put(st(original, "S"), 1.0);
		ld.getAllEmpiricalEntries().clear();
		ld.getAllEmpiricalEntries().put(1, entries);
		JSimGraphModel m = make(template(original, N, group("g", "n", "S"), ""), "n", "2");
		LoadDependentRouting got = (LoadDependentRouting) m.getRoutingStrategy(st(m, "Src"), cls(m));
		assertEquals(0.5, got.getAllEmpiricalEntries().get(1).get(st(m, "S 2")), 1e-9);
	}

	@Test
	public void aForkModelIsSavedAndItsBranchesRepeated() throws Exception {
		JSimGraphModel m = TestModels.queue();
		m.setConnected(st(m, "Src"), st(m, "S"), false);
		m.setConnected(st(m, "S"), st(m, "Out"), false);
		add(m, "F", CommonConstants.STATION_TYPE_FORK);
		add(m, "J", CommonConstants.STATION_TYPE_JOIN);
		connect(m, "Src", "F");
		connect(m, "F", "S");
		connect(m, "S", "J");
		connect(m, "J", "Out");
		JSimGraphModel back = make(template(m, N, group("g", "n", "S"), ""), "n", "3");
		assertEquals(3, back.getForwardConnections(st(back, "F")).size());
		assertEquals(3, ((Map<?, ?>) ((ForkStrategy) back.getForkStrategy(st(back, "F"), cls(back))).getOutDetails()).size());
	}

	@Test
	public void aBrokenNumberInTheFileIsReportedNotThrown() {
		JSimGraphModel m = TestModels.queue();
		ProbabilityRouting p = new ProbabilityRouting();
		m.setRoutingStrategy(st(m, "Src"), cls(m), p);
		p.getValues().put(st(m, "S"), 1.0);
		String t = template(m, N, group("g", "n", "S"), "").replaceAll("(name=\"probability\"[^>]*>\\s*<value>)1.0<", "$1x<");
		assertTrue(t, t.contains("<value>x<"));
		refused(t, "cannot be read");
	}

	@Test
	public void everyStationGetsItsOwnPosition() throws Exception {
		JSimGraphModel m = make(template(TestModels.queue(), N, group("g", "n", "S"), ""), "n", "5");
		assertEquals(7, m.getStationKeys().size());
		Set<String> seen = new HashSet<String>();
		for (Object k : m.getStationKeys()) {
			JMTPoint at = m.getStationPosition(k);
			assertNotNull(m.getStationName(k), at);
			assertTrue(m.getStationName(k), seen.add(at.getX() + "," + at.getY()));
		}
	}

	@Test
	public void theTemplateCanBeUsedTwice() throws Exception {
		TemplateSpec spec = parse(template(TestModels.queue(), N, group("g", "n", "S"), ""));
		ModelTemplate.instantiate(spec, v("n", "2"), new JSimGraphModel(null));
		JSimGraphModel second = new JSimGraphModel(null);
		ModelTemplate.instantiate(spec, v("n", "3"), second);
		assertEquals(5, second.getStationKeys().size());
	}

	@Test
	public void refusesAModelThatIsNotEmpty() throws Exception {
		try {
			ModelTemplate.instantiate(parse(template(TestModels.queue(), "", "", "")), v(), TestModels.queue());
			fail("accepted");
		} catch (JsimgtException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("empty"));
		}
	}

	@Test
	public void knowsWhetherThereIsALogger() throws Exception {
		assertTrue(ModelTemplate.hasLogger(parse(template(TestModels.queueWithLogger(), "", "", ""))));
		assertFalse(ModelTemplate.hasLogger(parse(template(TestModels.queue(), "", "", ""))));
	}
}
