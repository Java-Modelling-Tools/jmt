/**
 * Copyright (C) 2016, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano

 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.

 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.

 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA
 */

package jsimgraph.controller;

import static jsimgraph.controller.ActionStates.EditorAction.*;

import java.util.EnumSet;
import java.util.Set;

/**
 * Which editor actions are enabled right after a model is created and after it is closed, kept apart
 * from the Swing {@code Action} objects so the rule can be tested and reused by another view.
 */
final class ActionStates {

	/** The actions whose enabled state is decided when a model is created or closed. */
	enum EditorAction {
		CLOSE_MODEL, SAVE_MODEL, SAVE_MODEL_AS, EDIT_MEASURES, DEBUG_SOLVER, VISUAL_DEBUG_TRACER, USE_TEMPLATE,
		SHOW_RESULTS, CUT, COPY, PASTE, DELETE, SNAP_TO_GRID, ADD_BLOCKING_REGION, SET_CONNECT, SET_BEZIER_CONNECT,
		SET_SELECT, ROTATE, SET_RIGHT, EDIT_USER_CLASSES, SWITCH_TO_EXACT_SOLVER, SIMULATE, EDIT_SIM_PARAMS,
		EDIT_PA_PARAMS, TAKE_SCREENSHOT, SOLVE_ANALYTIC, SOLVE_APPROX, SERVER_COMPATIBILITIES
	}

	/** Receives the decided state of one action. */
	interface ActionSwitch {
		void setEnabled(EditorAction action, boolean enabled);
	}

	/** Enabled for an empty, just-created model. */
	static final Set<EditorAction> CREATED_ON = EnumSet.of(CLOSE_MODEL, SAVE_MODEL, SAVE_MODEL_AS, EDIT_MEASURES, DEBUG_SOLVER,
			VISUAL_DEBUG_TRACER, USE_TEMPLATE, SNAP_TO_GRID, EDIT_USER_CLASSES, SWITCH_TO_EXACT_SOLVER, SIMULATE,
			EDIT_SIM_PARAMS, EDIT_PA_PARAMS, TAKE_SCREENSHOT);

	/** Disabled for an empty model (nothing to select, connect, or show yet). Paste is left alone: the clipboard survives. */
	static final Set<EditorAction> CREATED_OFF = EnumSet.of(SHOW_RESULTS, CUT, COPY, DELETE, ADD_BLOCKING_REGION,
			SET_CONNECT, SET_BEZIER_CONNECT, SET_SELECT, ROTATE, SET_RIGHT);

	/** Everything that is disabled when no model is open. */
	static final Set<EditorAction> CLOSED_OFF = EnumSet.of(CLOSE_MODEL, SAVE_MODEL, SAVE_MODEL_AS, EDIT_MEASURES, DEBUG_SOLVER,
			VISUAL_DEBUG_TRACER, USE_TEMPLATE, SHOW_RESULTS, CUT, COPY, PASTE, DELETE, SNAP_TO_GRID, SET_CONNECT,
			SET_BEZIER_CONNECT, SET_SELECT, ROTATE, SET_RIGHT, EDIT_USER_CLASSES, SWITCH_TO_EXACT_SOLVER, SIMULATE,
			EDIT_SIM_PARAMS, EDIT_PA_PARAMS, TAKE_SCREENSHOT, SOLVE_ANALYTIC, SOLVE_APPROX, SERVER_COMPATIBILITIES);

	private ActionStates() {
	}

	static void whenModelCreated(ActionSwitch s) {
		CREATED_ON.forEach(a -> s.setEnabled(a, true));
		CREATED_OFF.forEach(a -> s.setEnabled(a, false));
	}

	static void whenModelClosed(ActionSwitch s) {
		CLOSED_OFF.forEach(a -> s.setEnabled(a, false));
	}
}
