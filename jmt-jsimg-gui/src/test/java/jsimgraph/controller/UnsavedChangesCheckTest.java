package jsimgraph.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import jsimgraph.controller.FileActionsView.SaveChoice;

class UnsavedChangesCheckTest {

	/** Scripted view: answers {@code choice} and records what it was asked. */
	private static final class ScriptedView implements FileActionsView {
		SaveChoice choice;
		final List<String> asked = new ArrayList<>();

		ScriptedView(SaveChoice choice) {
			this.choice = choice;
		}

		@Override
		public SaveChoice askSaveChanges(String htmlMessage) {
			asked.add(htmlMessage);
			return choice;
		}

		@Override
		public void showError(String message) {
		}

		@Override
		public void showLoadWarnings(List<String> warnings, String inputFileFormat) {
		}

		@Override
		public void titleChanged(String fileName) {
		}
	}

	@Test
	void nothingToSaveNeverAsksAndNeverStops() {
		ScriptedView v = new ScriptedView(SaveChoice.CANCEL);
		assertFalse(UnsavedChangesCheck.mustStop(v, false, () -> { throw new AssertionError("saved"); }, "m"));
		assertTrue(v.asked.isEmpty());
	}

	@Test
	void saveRunsTheSaveAndStopsTheAction() {
		ScriptedView v = new ScriptedView(SaveChoice.SAVE);
		int[] saves = { 0 };
		assertTrue(UnsavedChangesCheck.mustStop(v, true, () -> saves[0]++, "msg"));
		assertEquals(1, saves[0]);
		assertEquals(List.of("msg"), v.asked);
	}

	@Test
	void cancelStopsWithoutSaving() {
		ScriptedView v = new ScriptedView(SaveChoice.CANCEL);
		assertTrue(UnsavedChangesCheck.mustStop(v, true, () -> { throw new AssertionError("saved"); }, "m"));
	}

	@Test
	void discardContinuesWithoutSaving() {
		ScriptedView v = new ScriptedView(SaveChoice.DISCARD);
		assertFalse(UnsavedChangesCheck.mustStop(v, true, () -> { throw new AssertionError("saved"); }, "m"));
	}
}
