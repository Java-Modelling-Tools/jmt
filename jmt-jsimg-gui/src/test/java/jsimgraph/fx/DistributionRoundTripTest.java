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
}
