package jmt.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.Test;

import jmt.fx.QnAnimationModel.Job;

class QnAnimationModelTest {

	private static QnAnimationModel model() {
		return new QnAnimationModel(new Random(7), 0);
	}

	@Test
	void hasThreeStationsFiveLinksAndTenJobsStartingInStations() {
		QnAnimationModel m = model();
		assertEquals(3, m.stations.size());
		assertEquals(5, m.links.size());
		assertEquals(10, m.jobs.size());
		for (Job j : m.jobs) {
			assertFalse(j.visible());
			assertTrue(j.station >= 0);
		}
	}

	@Test
	void jobsStayWhileTheyAreWithinTheResidenceTime() {
		QnAnimationModel m = model();
		m.step(50); // the shortest residence is 100 ms
		assertTrue(m.jobs.stream().noneMatch(Job::visible));
	}

	@Test
	void afterTheResidenceTimeAJobLeavesAlongALinkOutOfItsStation() {
		QnAnimationModel m = model();
		m.step(100);
		// station 1 (100 ms) jobs left; stations 0 and 2 (500 ms) jobs are still there
		for (int i = 0; i < m.jobs.size(); i++) {
			Job j = m.jobs.get(i);
			if (i % 3 == 1) {
				assertTrue(j.visible(), "job " + i);
				assertEquals(1, j.link.from);
			} else {
				assertFalse(j.visible(), "job " + i);
			}
		}
	}

	@Test
	void everyJobStaysOnAStationOrALinkForever() {
		QnAnimationModel m = model();
		for (long t = 0; t <= 60_000; t += 33) {
			m.step(t);
			for (Job j : m.jobs) {
				assertTrue(j.visible() ? j.station == -1 : j.station >= 0, "t=" + t);
				assertTrue(j.position.x() >= 0 && j.position.x() <= QnAnimationModel.WIDTH, "x at t=" + t);
				assertTrue(j.position.y() >= 0 && j.position.y() <= QnAnimationModel.HEIGHT, "y at t=" + t);
			}
		}
	}

	@Test
	void aJobMovesAlongItsLinkAtTheStatedSpeed() {
		QnAnimationModel m = model();
		m.step(100);
		Job j = m.jobs.get(1); // started in station 1, now on a link; its first segment is 20 px long and horizontal
		var start = j.position;
		m.step(100 + 200); // 200 ms * 0.075 px/ms = 15 px
		assertEquals(start.x() + 15, j.position.x(), 1e-9);
		assertEquals(start.y(), j.position.y(), 1e-9);
	}
}
