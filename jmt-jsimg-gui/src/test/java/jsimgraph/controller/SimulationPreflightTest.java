package jsimgraph.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SimulationPreflightTest {

	@TempDir
	File dir;

	private static final class Scripted implements SimulationView {
		boolean results = true, logs = true;
		final List<String> asked = new ArrayList<>();

		@Override
		public boolean confirmOverwriteResults() {
			asked.add("results");
			return results;
		}

		@Override
		public boolean confirmOverwriteLogs(File d) {
			asked.add("logs");
			return logs;
		}
	}

	private boolean run(Scripted v, boolean hasResults, boolean ask, boolean logging) {
		return SimulationPreflight.userAgrees(v, hasResults, ask, () -> logging, () -> dir);
	}

	private void csv() throws IOException {
		assertTrue(new File(dir, "a.csv").createNewFile());
	}

	@Test
	void freshModelWithNoLogsStartsWithoutAsking() {
		Scripted v = new Scripted();
		assertTrue(run(v, false, true, false));
		assertTrue(v.asked.isEmpty());
	}

	@Test
	void declinedResultsOverwriteStopsBeforeLogsAreChecked() throws IOException {
		csv();
		Scripted v = new Scripted();
		v.results = false;
		assertFalse(run(v, true, true, true));
		assertEquals(List.of("results"), v.asked);
	}

	@Test
	void existingCsvLogsAreConfirmedOnlyWhenAskingAndLogging() throws IOException {
		csv();
		Scripted v = new Scripted();
		assertTrue(run(v, false, false, true)); // policy is not "ask"
		assertTrue(run(v, false, true, false)); // nothing is logged
		assertTrue(v.asked.isEmpty());

		assertTrue(run(v, false, true, true));
		assertEquals(List.of("logs"), v.asked);

		v.logs = false;
		assertFalse(run(v, false, true, true));
	}

	@Test
	void noExistingCsvFilesMeansNoQuestion() throws IOException {
		assertTrue(new File(dir, "notes.txt").createNewFile());
		Scripted v = new Scripted();
		assertTrue(run(v, false, true, true));
		assertTrue(v.asked.isEmpty());
	}

	@Test
	void bothQuestionsAreAskedInOrderWhenBothApply() throws IOException {
		csv();
		Scripted v = new Scripted();
		assertTrue(run(v, true, true, true));
		assertEquals(List.of("results", "logs"), v.asked);
	}

	@Test
	void missingLogDirectoryIsTreatedAsNoLogs() {
		Scripted v = new Scripted();
		assertTrue(SimulationPreflight.userAgrees(v, false, true, () -> true, () -> new File(dir, "absent")));
		assertTrue(v.asked.isEmpty());
	}
}
