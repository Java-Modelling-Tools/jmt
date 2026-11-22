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

import java.io.File;

/** The questions {@link Mediator#startSimulation} asks before it starts, so they can be answered without dialogs. */
public interface SimulationView {

	/** Previous simulation results will be lost; true = continue. */
	boolean confirmOverwriteResults();

	/** CSV log files already in {@code logDirectory} may be modified; true = continue. */
	boolean confirmOverwriteLogs(File logDirectory);
}
