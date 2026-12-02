package jsimgraph.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Before;
import org.junit.Test;

import common.CommonConstants;
import common.distributions.Exponential;
import common.routingStrategies.ClassSwitchRouting;
import common.routingStrategies.ProbabilityRouting;
import common.serviceStrategies.DisabledStrategy;
import jsimgraph.definitions.JSimGraphModel;

public class ClassPathsTest {

	private JSimGraphModel m;
	private Object a;
	private Object b;

	@Before
	public void model() {
		m = new JSimGraphModel(null);
		a = m.addClass("A", CommonConstants.CLASS_TYPE_OPEN, Integer.valueOf(0), Double.valueOf(0), null, new Exponential());
		b = m.addClass("B", CommonConstants.CLASS_TYPE_OPEN, Integer.valueOf(0), Double.valueOf(0), null, new Exponential());
	}

	private Object station(String kind) {
		return m.addStation(kind);
	}

	private void connect(Object from, Object to) {
		m.setConnected(from, to, true);
	}

	private void probabilities(Object station, Object cls, Object[] targets, double... values) {
		ProbabilityRouting r = new ProbabilityRouting();
		for (int i = 0; i < targets.length; i++) {
			r.getValues().put(targets[i], values[i]);
		}
		m.setRoutingStrategy(station, cls, r);
	}

	private ClassPaths paths(Object... classes) {
		return ClassPaths.compute(m, Arrays.asList(classes));
	}

	/** Source -> Router -> {S1, S2}, with A routed 0.8/0.2 at the router. */
	private Object[] fan() {
		Object src = station(CommonConstants.STATION_TYPE_SOURCE);
		Object r = station(CommonConstants.STATION_TYPE_ROUTER);
		Object s1 = station(CommonConstants.STATION_TYPE_SERVER);
		Object s2 = station(CommonConstants.STATION_TYPE_SERVER);
		connect(src, r);
		connect(r, s1);
		connect(r, s2);
		m.setRoutingStrategy(src, a, CommonConstants.ROUTING_RANDOM);
		probabilities(r, a, new Object[] { s1, s2 }, 0.8, 0.2);
		return new Object[] { src, r, s1, s2 };
	}

	@Test
	public void probabilityWidensLikelierEdge() {
		Object[] n = fan();
		ClassPaths p = paths(a);
		assertEquals(1.0, p.edgeWeight(n[0], n[1]), 1e-9);
		assertEquals(0.8, p.edgeWeight(n[1], n[2]), 1e-9);
		assertEquals(0.2, p.edgeWeight(n[1], n[3]), 1e-9);
	}

	@Test
	public void unnormalisedProbabilitiesAreScaled() {
		Object[] n = fan();
		probabilities(n[1], a, new Object[] { n[2], n[3] }, 4, 1);
		assertEquals(0.8, paths(a).edgeWeight(n[1], n[2]), 1e-9);
	}

	@Test
	public void disabledServiceShadowsStation() {
		Object[] n = fan();
		m.setServiceTimeDistribution(n[3], a, new DisabledStrategy());
		ClassPaths p = paths(a);
		assertTrue(p.isShadowed(n[3]));
		assertNull(p.edgeWeight(n[1], n[3]));
		assertFalse(p.isShadowed(n[2]));
	}

	@Test
	public void unreachableStationIsShadowed() {
		Object[] n = fan();
		Object lonely = station(CommonConstants.STATION_TYPE_SERVER);
		assertTrue(paths(a).isShadowed(lonely));
		assertFalse(paths(a).isShadowed(n[2]));
	}

	@Test
	public void noFixedProbabilityGivesMediumWeight() {
		Object[] n = fan();
		m.setRoutingStrategy(n[1], a, CommonConstants.ROUTING_ROUNDROBIN);
		assertEquals(0.5, paths(a).edgeWeight(n[1], n[2]), 1e-9);
		assertEquals(0.5, paths(a).edgeWeight(n[1], n[3]), 1e-9);
	}

	@Test
	public void loopTerminates() {
		Object src = station(CommonConstants.STATION_TYPE_SOURCE);
		Object s1 = station(CommonConstants.STATION_TYPE_SERVER);
		Object s2 = station(CommonConstants.STATION_TYPE_SERVER);
		connect(src, s1);
		connect(s1, s2);
		connect(s2, s1);
		m.setRoutingStrategy(src, a, CommonConstants.ROUTING_RANDOM);
		probabilities(s1, a, new Object[] { s2 }, 1);
		probabilities(s2, a, new Object[] { s1 }, 1);
		ClassPaths p = paths(a);
		assertEquals(1.0, p.edgeWeight(s2, s1), 1e-9);
	}

	@Test
	public void closedClassStartsAtReferenceStation() {
		Object c = m.addClass("C", CommonConstants.CLASS_TYPE_CLOSED, Integer.valueOf(0), Double.valueOf(0), Integer.valueOf(3), new Exponential());
		Object d = station(CommonConstants.STATION_TYPE_DELAY);
		Object s = station(CommonConstants.STATION_TYPE_SERVER);
		connect(d, s);
		m.setClassRefStation(c, d);
		m.setRoutingStrategy(d, c, CommonConstants.ROUTING_RANDOM);
		assertNotNull(paths(c).edgeWeight(d, s));
	}

	@Test
	public void forkFollowsAllBranches() {
		Object src = station(CommonConstants.STATION_TYPE_SOURCE);
		Object f = station(CommonConstants.STATION_TYPE_FORK);
		Object s1 = station(CommonConstants.STATION_TYPE_SERVER);
		Object s2 = station(CommonConstants.STATION_TYPE_SERVER);
		connect(src, f);
		connect(f, s1);
		connect(f, s2);
		m.setRoutingStrategy(src, a, CommonConstants.ROUTING_RANDOM);
		ClassPaths p = paths(a);
		assertEquals(1.0, p.edgeWeight(f, s1), 1e-9);
		assertEquals(1.0, p.edgeWeight(f, s2), 1e-9);
	}

	@Test
	public void classSwitchNodeFollowsOutClass() {
		Object src = station(CommonConstants.STATION_TYPE_SOURCE);
		Object cs = station(CommonConstants.STATION_TYPE_CLASSSWITCH);
		Object s = station(CommonConstants.STATION_TYPE_SERVER);
		connect(src, cs);
		connect(cs, s);
		m.setRoutingStrategy(src, a, CommonConstants.ROUTING_RANDOM);
		m.setClassSwitchMatrix(cs, a, b, 1f);
		m.setRoutingStrategy(s, b, CommonConstants.ROUTING_RANDOM);
		Object sink = station(CommonConstants.STATION_TYPE_SINK);
		connect(s, sink);
		assertNotNull(paths(a).edgeWeight(s, sink));
	}

	@Test
	public void disabledRoutingStops() {
		Object[] n = fan();
		m.setRoutingStrategy(n[1], a, CommonConstants.ROUTING_DISABLED);
		assertNull(paths(a).edgeWeight(n[1], n[2]));
	}

	@Test
	public void emptySelectionIsEmpty() {
		Object[] n = fan();
		ClassPaths p = ClassPaths.compute(m, Collections.emptyList());
		assertTrue(p.isEmpty());
		assertFalse(p.isShadowed(n[2]));
		assertNull(p.edgeWeight(n[1], n[2]));
	}

	@Test
	public void multipleClassesTakeLargestWeight() {
		Object[] n = fan();
		m.setRoutingStrategy(n[0], b, CommonConstants.ROUTING_RANDOM);
		probabilities(n[1], b, new Object[] { n[2], n[3] }, 0.7, 0.3);
		probabilities(n[1], a, new Object[] { n[2], n[3] }, 0.2, 0.8);
		assertEquals(0.7, paths(a, b).edgeWeight(n[1], n[2]), 1e-9);
	}

	@Test
	public void classSwitchRoutingContinuesAsTheOutClass() {
		Object src = station(CommonConstants.STATION_TYPE_SOURCE);
		Object r = station(CommonConstants.STATION_TYPE_ROUTER);
		Object s = station(CommonConstants.STATION_TYPE_SERVER);
		Object sink = station(CommonConstants.STATION_TYPE_SINK);
		connect(src, r);
		connect(r, s);
		connect(s, sink);
		m.setRoutingStrategy(src, a, CommonConstants.ROUTING_RANDOM);
		ClassSwitchRouting csr = new ClassSwitchRouting();
		csr.getValues().put(s, 1.0);
		csr.getOutPaths().put(s, new java.util.HashMap<Object, Double>());
		csr.getOutPaths().get(s).put(b, 1.0);
		m.setRoutingStrategy(r, a, csr);
		m.setRoutingStrategy(s, a, CommonConstants.ROUTING_DISABLED);
		m.setRoutingStrategy(s, b, CommonConstants.ROUTING_RANDOM);
		assertNotNull(paths(a).edgeWeight(s, sink));
	}

	@Test
	public void weightsPerClassInSelectionOrder() {
		Object[] n = fan();
		m.setRoutingStrategy(n[0], b, CommonConstants.ROUTING_RANDOM);
		probabilities(n[1], b, new Object[] { n[2], n[3] }, 0.7, 0.3);
		probabilities(n[1], a, new Object[] { n[2], n[3] }, 0.2, 0.8);
		java.util.Map<Object, Double> ab = paths(a, b).edgeWeights(n[1], n[2]);
		assertEquals(Arrays.asList(a, b), new java.util.ArrayList<Object>(ab.keySet()));
		assertEquals(0.2, ab.get(a), 1e-9);
		assertEquals(0.7, ab.get(b), 1e-9);
		assertEquals(Arrays.asList(b, a), new java.util.ArrayList<Object>(paths(b, a).edgeWeights(n[1], n[2]).keySet()));
	}

	@Test
	public void switchedClassIsStillAttributedToTheTickedClass() {
		Object src = station(CommonConstants.STATION_TYPE_SOURCE);
		Object cs = station(CommonConstants.STATION_TYPE_CLASSSWITCH);
		Object s = station(CommonConstants.STATION_TYPE_SERVER);
		Object sink = station(CommonConstants.STATION_TYPE_SINK);
		connect(src, cs);
		connect(cs, s);
		connect(s, sink);
		m.setRoutingStrategy(src, a, CommonConstants.ROUTING_RANDOM);
		m.setClassSwitchMatrix(cs, a, b, 1f);
		m.setRoutingStrategy(s, b, CommonConstants.ROUTING_RANDOM);
		assertEquals(Collections.singleton(a), paths(a).edgeWeights(s, sink).keySet());
		assertTrue(paths(a).edgeWeights(s, sink).containsKey(a));
	}

	@Test
	public void edgeNobodyUsesHasNoWeights() {
		Object[] n = fan();
		assertTrue(paths(a).edgeWeights(n[2], n[0]).isEmpty());
	}
}
