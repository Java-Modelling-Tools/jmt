package QueueNet;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** A closed two-class model with a preemptive-priority station must simulate without an empty-service lookup. */
@Tag("simulation")
class PreemptivePriorityClosedModelTest {
	@TempDir
	Path dir;

	@Test
	void closedPriorityModelWithPreemptiveStationRunsToCompletion() throws Exception {
		NetFixtures.Run run = NetFixtures.run(dir, "preemptive_priority_closed", 1L, 400000);
		assertTrue(run.sim.hasFinished());
		assertNotNull(run.output);
	}
}
