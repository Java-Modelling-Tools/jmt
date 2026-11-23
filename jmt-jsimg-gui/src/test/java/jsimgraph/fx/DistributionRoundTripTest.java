package jsimgraph.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import jmt.fx.editor.GraphDocument;
import jmt.fx.editor.GraphDocument.Dist;
import jmt.fx.editor.GraphDocument.DistParam;

class DistributionRoundTripTest {

	@Test
	void serviceTimeKeepsANonExponentialDistribution() {
		GraphDocument doc = new ModelDocumentService().create();
		doc.addOpenClass("c", 1.0);
		Object q = doc.addStation(common.CommonConstants.STATION_TYPE_SERVER, 100, 100);
		assertTrue(doc.distributionKinds().contains("Erlang"));
		Dist erlang = doc.newDistribution("Erlang");
		doc.setServiceDistribution(q, "c", erlang);
		assertEquals("Erlang", doc.serviceDistribution(q, "c").kind());
		Dist bad = new Dist("Erlang", List.of(new DistParam("alpha", "l", "-1"), new DistParam("r", "k", "2")));
		assertNotNull(doc.checkDistribution(bad));
		assertNull(doc.checkDistribution(erlang));
	}

	@Test
	void interarrivalDistributionIsEditable() {
		GraphDocument doc = new ModelDocumentService().create();
		doc.addOpenClass("c", 1.0);
		doc.setArrivalDistribution("c", doc.newDistribution("Deterministic"));
		assertEquals("Deterministic", doc.arrivalDistribution("c").kind());
	}

	@Test
	void schedulingPolicyAndPrioritiesRoundTrip() {
		GraphDocument doc = new ModelDocumentService().create();
		doc.addOpenClass("c", 1.0);
		Object q = doc.addStation(common.CommonConstants.STATION_TYPE_SERVER, 100, 100);
		String ps = common.CommonConstants.STATION_QUEUE_STRATEGY_PSSERVER_PRIORITY;
		assertTrue(doc.schedulingPolicies(q).contains(ps));
		doc.setSchedulingPolicy(q, ps);
		assertEquals(ps, doc.schedulingPolicy(q));
		assertEquals("PS", doc.classPolicy(q, "c"));
		doc.setClassPolicy(q, "c", "GPS");
		doc.setClassPriority("c", 2);
		assertEquals("GPS", doc.classPolicy(q, "c"));
		assertEquals(2, doc.classPriority("c"));
	}

	@Test
	void routingCanDifferPerClass() {
		GraphDocument doc = new ModelDocumentService().create();
		doc.addOpenClass("a", 1.0);
		doc.addOpenClass("b", 1.0);
		Object q = doc.addStation(common.CommonConstants.STATION_TYPE_SERVER, 100, 100);
		Object x = doc.addStation(common.CommonConstants.STATION_TYPE_SINK, 200, 100);
		doc.connect(q, x);
		GraphDocument.Routing rr = new GraphDocument.Routing("Round Robin", doc.routing(q, "a").targets());
		doc.setRouting(q, "b", rr);
		assertEquals("Round Robin", doc.routing(q, "b").strategy());
		assertEquals("Random", doc.routing(q, "a").strategy());
	}

	private static java.util.Map<String, String> values(GraphDocument doc, Object station) {
		java.util.Map<String, String> m = new java.util.LinkedHashMap<>();
		doc.extraParams(station).forEach(sh -> sh.props().forEach(p -> m.put(p.id(), p.value())));
		return m;
	}

	@Test
	void forkSemaphoreAndClassSwitchSettingsRoundTrip() {
		GraphDocument doc = new ModelDocumentService().create();
		doc.addOpenClass("a", 1.0);
		doc.addOpenClass("b", 1.0);
		Object fork = doc.addStation(common.CommonConstants.STATION_TYPE_FORK, 100, 100);
		var v = values(doc, fork);
		v.put("fork.jobs", "3");
		doc.setExtraParams(fork, v);
		assertEquals("3", values(doc, fork).get("fork.jobs"));

		Object sem = doc.addStation(common.CommonConstants.STATION_TYPE_SEMAPHORE, 200, 100);
		v = values(doc, sem);
		v.put("sem.a", "4");
		doc.setExtraParams(sem, v);
		assertEquals("4", values(doc, sem).get("sem.a"));

		Object cs = doc.addStation(common.CommonConstants.STATION_TYPE_CLASSSWITCH, 300, 100);
		v = values(doc, cs);
		v.put("cs.a.a", "0.25");
		org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class, () -> doc.setExtraParams(cs, new java.util.LinkedHashMap<>(values(doc, cs)) {{
			put("cs.a.a", "0.25");
		}}));
		v.put("cs.a.b", "0.75");
		doc.setExtraParams(cs, v);
		assertEquals("0.75", values(doc, cs).get("cs.a.b"));
	}

	@Test
	void loggerSettingsRoundTrip() {
		GraphDocument doc = new ModelDocumentService().create();
		doc.addOpenClass("a", 1.0);
		Object lg = doc.addStation(common.CommonConstants.STATION_TYPE_LOGGER, 100, 100);
		var v = values(doc, lg);
		v.put("log.name", "mine.csv");
		v.put("log.jobid", "true");
		doc.setExtraParams(lg, v);
		assertEquals("mine.csv", values(doc, lg).get("log.name"));
	}

	@Test
	void transitionModesRoundTrip() {
		GraphDocument doc = new ModelDocumentService().create();
		doc.addOpenClass("a", 1.0);
		Object place = doc.addStation(common.CommonConstants.STATION_TYPE_PLACE, 100, 100);
		Object tr = doc.addStation(common.CommonConstants.STATION_TYPE_TRANSITION, 200, 100);
		doc.connect(place, tr);
		var v = values(doc, tr);
		assertTrue(v.containsKey("mode.0.name"));
		v.put("mode.0.priority", "2");
		doc.setExtraParams(tr, v);
		assertEquals("2", values(doc, tr).get("mode.0.priority"));
	}
}
