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

package jmt.framework.gui;

import java.awt.Component;

import javax.swing.JOptionPane;

import jmt.common.ErrorReporter;
import jmt.framework.gui.report.BugReporter;

/**
 * Shows engine warnings and errors as Swing message dialogs.
 */
public class SwingErrorReporter implements ErrorReporter {

	@Override
	public void warning(String title, String message) {
		JOptionPane.showMessageDialog(null, message, title, JOptionPane.WARNING_MESSAGE);
	}

	@Override
	public void error(String title, String message) {
		Component window = BugReporter.activeWindow();
		BugReporter.showError(null, message, title, BugReporter.sourceOf(window), null);
	}
}
