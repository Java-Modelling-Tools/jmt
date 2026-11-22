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

import jsimgraph.controller.FileActionsView.SaveChoice;

/** The "unsaved changes" guard run before new/open/close, free of Swing. */
final class UnsavedChangesCheck {

	private UnsavedChangesCheck() {
	}

	/**
	 * @return true when the pending action must stop: the user asked to save (the save runs here and
	 *         the action is not retried) or cancelled; false when there was nothing to save or the user discarded.
	 */
	static boolean mustStop(FileActionsView view, boolean hasUnsavedChanges, Runnable save, String htmlMessage) {
		if (!hasUnsavedChanges) {
			return false;
		}
		switch (view.askSaveChanges(htmlMessage)) {
			case SAVE:
				save.run();
				return true;
			case CANCEL:
				return true;
			default:
				return false;
		}
	}
}
