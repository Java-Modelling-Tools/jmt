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

import java.util.List;

/**
 * What the new/open/save/close actions of {@link Mediator} need from the user interface, so their
 * decisions can be tested without dialogs and a JavaFX view can implement it later.
 */
public interface FileActionsView {

	/** Answer to "save changes before continuing?". */
	enum SaveChoice { SAVE, DISCARD, CANCEL }

	/** Asks whether to save unsaved changes; {@code htmlMessage} says what is about to happen. */
	SaveChoice askSaveChanges(String htmlMessage);

	/** Shows a modal error. */
	void showError(String message);

	/** Shows the warnings produced while loading a model file of the given format. */
	void showLoadWarnings(List<String> warnings, String inputFileFormat);

	/** The current file changed; {@code fileName} is null when there is none. */
	void titleChanged(String fileName);
}
