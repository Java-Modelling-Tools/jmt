package jmt.jmch.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import jmt.jmch.fx.QueueModel.Dist;
import jmt.jmch.fx.QueueModel.Kind;
import jmt.jmch.fx.QueueModel.Policy;
import jmt.jmch.fx.QueueModel.Routing;

class QueueModelTest {

	private static QueueModel run(Policy p, Routing r, int servers, Dist arrival, Dist service, int jobs) {
		QueueModel m = new QueueModel(p, r, servers, new double[] { 0.5, 0.3, 0.2 }, arrival, service, jobs, 7);
		while (m.step()) {
			// run to the end
		}
		return m;
	}

	@Test
	void deterministicQueueHasNoWaitingAndResponseEqualsService() {
		Dist d = new Dist(Kind.DETERMINISTIC, 2, 0);
		QueueModel m = run(Policy.FCFS, Routing.NONE, 1, d, new Dist(Kind.DETERMINISTIC, 1, 0), 10);
		assertTrue(m.finished());
		assertEquals(10, m.completed());
		assertEquals(1.0, m.responseTime(), 1e-9);
		assertEquals(0.0, m.queueTime(), 1e-9);
	}

	@Test
	void fullStationsDropJobsAndEveryJobIsAccountedFor() {
		QueueModel m = run(Policy.FCFS, Routing.NONE, 1, new Dist(Kind.DETERMINISTIC, 0.1, 0), new Dist(Kind.DETERMINISTIC, 1, 0), 40);
		assertTrue(m.dropped() > 0);
		assertEquals(40, m.completed() + m.dropped());
	}

	@Test
	void shortestJobFirstServesShortJobsBeforeLongOnes() {
		// arrivals every 0.1 with growing nothing: use a long job first, then compare policies on mean waiting time
		Dist arrival = new Dist(Kind.EXPONENTIAL, 1.0, 1), service = new Dist(Kind.HYPEREXPONENTIAL, 1.0, 3);
		double sjf = run(Policy.SJF, Routing.NONE, 1, arrival, service, 2000).queueTime();
		double ljf = run(Policy.LJF, Routing.NONE, 1, arrival, service, 2000).queueTime();
		assertTrue(sjf < ljf, "sjf " + sjf + " ljf " + ljf);
	}

	@Test
	void processorSharingSlowsJobsDown() {
		QueueModel m = run(Policy.PS, Routing.NONE, 1, new Dist(Kind.DETERMINISTIC, 1, 0), new Dist(Kind.DETERMINISTIC, 1.5, 0), 2);
		// job 1 alone for 1 time unit (0.5 left), then shares with job 2: ends at 2.0; job 2 ends at 3.0
		assertEquals(2.0, m.responseTime(), 1e-9);
	}

	@Test
	void routingSpreadsJobsAcrossThreeStations() {
		QueueModel m = new QueueModel(Policy.FCFS, Routing.RR, 1, null, new Dist(Kind.DETERMINISTIC, 0.01, 0), new Dist(Kind.DETERMINISTIC, 100, 0), 3, 1);
		while (m.generated() < 3 && m.step()) {
			// three arrivals
		}
		for (QueueModel.Station s : m.stations) {
			assertEquals(1, s.total());
		}
	}

	@Test
	void jsqPicksTheLeastLoadedStation() {
		QueueModel m = new QueueModel(Policy.FCFS, Routing.JSQ, 1, null, new Dist(Kind.DETERMINISTIC, 0.01, 0), new Dist(Kind.DETERMINISTIC, 100, 0), 6, 1);
		while (m.generated() < 6 && m.step()) {
			// six arrivals
		}
		for (QueueModel.Station s : m.stations) {
			assertEquals(2, s.total());
		}
	}
}
