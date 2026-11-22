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

import java.awt.Component;
import java.io.File;
import java.util.function.Supplier;

import javax.swing.JOptionPane;

/** Swing implementation of {@link SimulationView}: confirm dialogs over {@code parent} (the focused window). */
class SwingSimulationView implements SimulationView {

	private final Supplier<Component> parent;

	SwingSimulationView(Supplier<Component> parent) {
		this.parent = parent;
	}

	@Override
	public boolean confirmOverwriteResults() {
		return JOptionPane.showConfirmDialog(parent.get(), "This operation will overwrite old simulation results. "
				+ "Continue anyway?", "JMT - Warning", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.NO_OPTION;
	}

	@Override
	public boolean confirmOverwriteLogs(File logDirectory) {
		return JOptionPane.showConfirmDialog(parent.get(), "This operation may modify CSV file(s) in the following path: "
				+ logDirectory.getAbsolutePath() + ". Continue anyway?", "JMT - Warning", JOptionPane.YES_NO_OPTION,
				JOptionPane.WARNING_MESSAGE) != JOptionPane.NO_OPTION;
	}
}
