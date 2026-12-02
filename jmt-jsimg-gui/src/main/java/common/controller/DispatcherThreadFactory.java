package common.controller;

import common.definitions.GuiInterface;
import common.definitions.SimulationDefinition;

/**
 * Registers DispatcherThread as the SimulationRunner implementation.
 * Loaded lazily by SimulationRunnerFactory.Registry on first use, so
 * that any module can create simulation runners via SimulationRunnerFactory.
 */
public class DispatcherThreadFactory {

	static {
		SimulationRunnerFactory.Registry.set(
			(gui, sd) -> new DispatcherThread(gui, sd)
		);
	}

	/** Trigger static initialisation from any module. */
	public static void register() { /* static block runs on class load */ }
}
