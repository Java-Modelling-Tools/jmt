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
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

/** The confirmations that precede a simulation run, free of Swing. */
final class SimulationPreflight {

	private SimulationPreflight() {
	}

	/**
	 * @param hasResults the model already holds simulation results
	 * @param askAboutLogs the model's log policy is "ask before overwriting"
	 * @param hasLogging the model has loggers or verbose measures; only evaluated when {@code askAboutLogs}
	 * @param logDirectory where the CSV logs go; only evaluated when logging applies
	 * @return false when the user declined and the run must not start
	 */
	static boolean userAgrees(SimulationView view, boolean hasResults, boolean askAboutLogs, BooleanSupplier hasLogging,
			Supplier<File> logDirectory) {
		if (hasResults && !view.confirmOverwriteResults()) {
			return false;
		}
		if (askAboutLogs && hasLogging.getAsBoolean()) {
			File dir = logDirectory.get();
			File[] csv = dir.listFiles((d, name) -> name.endsWith(".csv"));
			if (csv != null && csv.length > 0 && !view.confirmOverwriteLogs(dir)) {
				return false;
			}
		}
		return true;
	}
}
