package jsimgraph.controller;

import static jsimgraph.controller.ActionStates.EditorAction.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import jsimgraph.controller.ActionStates.EditorAction;

class ActionStatesTest {

	private static Map<EditorAction, Boolean> created() {
		Map<EditorAction, Boolean> m = new EnumMap<>(EditorAction.class);
		ActionStates.whenModelCreated(m::put);
		return m;
	}

	private static Map<EditorAction, Boolean> closed() {
		Map<EditorAction, Boolean> m = new EnumMap<>(EditorAction.class);
		ActionStates.whenModelClosed(m::put);
		return m;
	}

	@Test
	void newModelCanBeSavedClosedAndSimulatedButHasNothingToEdit() {
		Map<EditorAction, Boolean> m = created();
		for (EditorAction a : new EditorAction[] { CLOSE_MODEL, SAVE_MODEL, SAVE_MODEL_AS, SIMULATE, EDIT_USER_CLASSES, SNAP_TO_GRID }) {
			assertTrue(m.get(a), a.name());
		}
		for (EditorAction a : new EditorAction[] { CUT, COPY, DELETE, SET_CONNECT, SET_SELECT, ROTATE, SHOW_RESULTS }) {
			assertFalse(m.get(a), a.name());
		}
	}

	@Test
	void newModelLeavesPasteAndSolversAlone() {
		Map<EditorAction, Boolean> m = created();
		assertFalse(m.containsKey(PASTE)); // the clipboard survives a new model
		assertFalse(m.containsKey(SOLVE_ANALYTIC));
		assertFalse(m.containsKey(SERVER_COMPATIBILITIES));
	}

	@Test
	void noActionIsBothEnabledAndDisabledByNewModel() {
		assertTrue(java.util.Collections.disjoint(ActionStates.CREATED_ON, ActionStates.CREATED_OFF));
	}

	@Test
	void closingDisablesEverythingItTouches() {
		Map<EditorAction, Boolean> m = closed();
		assertEquals(ActionStates.CLOSED_OFF.size(), m.size());
		assertFalse(m.containsValue(true));
		assertTrue(m.containsKey(PASTE));
	}

	@Test
	void closingDoesNotTouchBlockingRegionAction() {
		assertFalse(closed().containsKey(ADD_BLOCKING_REGION));
	}
}
