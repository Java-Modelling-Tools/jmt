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
import java.util.function.Consumer;

import javax.swing.JOptionPane;

import common.CommonConstants;
import jsimgraph.mainGui.JSIMGraphMain;
import common.panels.WarningWindow;

/** Swing implementation of {@link FileActionsView}: JOptionPane dialogs over the JSIMgraph main window. */
class SwingFileActionsView implements FileActionsView {

	private final JSIMGraphMain mainWindow;
	private final Consumer<String> errorDialog;

	/** @param errorDialog shows an error; the Mediator's one picks the results window as parent when it has focus */
	SwingFileActionsView(JSIMGraphMain mainWindow, Consumer<String> errorDialog) {
		this.mainWindow = mainWindow;
		this.errorDialog = errorDialog;
	}

	@Override
	public SaveChoice askSaveChanges(String htmlMessage) {
		int r = JOptionPane.showConfirmDialog(mainWindow, htmlMessage, "JSIMgraph - Warning", JOptionPane.YES_NO_CANCEL_OPTION,
				JOptionPane.WARNING_MESSAGE);
		if (r == JOptionPane.YES_OPTION) {
			return SaveChoice.SAVE;
		}
		return r == JOptionPane.CANCEL_OPTION ? SaveChoice.CANCEL : SaveChoice.DISCARD;
	}

	@Override
	public void showError(String message) {
		errorDialog.accept(message);
	}

	@Override
	public void showLoadWarnings(List<String> warnings, String inputFileFormat) {
		new WarningWindow(warnings, mainWindow, inputFileFormat, CommonConstants.JSIM).show();
	}

	@Override
	public void titleChanged(String fileName) {
		mainWindow.updateTitle(fileName);
	}
}
