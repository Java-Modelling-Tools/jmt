package jmt.jmch.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import jmt.jmch.fx.QueueModel.Dist;
import jmt.jmch.fx.QueueModel.Kind;
import jmt.jmch.simulation.SimulationFactory;
import jmt.jmch.simulation.SimulationType;

class JsimRunTest {
	@Test
	void theEngineSimulatesTheAnimatedQueue() throws Exception {
		var sim = SimulationFactory.createSimulation(SimulationType.NON_PREEMPTIVE, "FCFS");
		JsimRun.Result r = JsimRun.run(sim, new Dist(Kind.EXPONENTIAL, 2.0, 1), new Dist(Kind.EXPONENTIAL, 1.0, 1), 1, null, 23000);
		// utilization 0.5 with a queue of limited size: response time close to 2, throughput close to 0.5
		assertTrue(r.response() > 1.2 && r.response() < 2.6, "R=" + r.response());
		assertEquals(0.5, r.throughput(), 0.05);
	}

	@Test
	void routingModelIsSimulatedToo() throws Exception {
		var sim = SimulationFactory.createSimulation(SimulationType.ROUTING, "RR");
		JsimRun.Result r = JsimRun.run(sim, new Dist(Kind.EXPONENTIAL, 1.0, 1), new Dist(Kind.EXPONENTIAL, 1.0, 1), 1, null, 23000);
		assertTrue(r.throughput() > 0.8, "X=" + r.throughput());
	}
}
