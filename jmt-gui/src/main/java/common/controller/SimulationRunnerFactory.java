package common.controller;

import common.definitions.GuiInterface;
import common.definitions.SimulationDefinition;

/**
 * Factory interface for creating SimulationRunner instances.
 * Registered at runtime by jmt-jsimg-gui so that jmt-jmch-gui panels
 * can create DispatcherThread objects without a compile-time dependency.
 */
public interface SimulationRunnerFactory {
	SimulationRunner create(GuiInterface gui, SimulationDefinition sd);

	// ── static registry ───────────────────────────────────────────────

	final class Registry {
		private static SimulationRunnerFactory instance;

		public static void set(SimulationRunnerFactory f) { instance = f; }

		public static SimulationRunner create(GuiInterface gui, SimulationDefinition sd) {
			if (instance == null) {
				// Loading the class runs its static block, which calls set(); no entry point has to remember it.
				try {
					Class.forName("common.controller.DispatcherThreadFactory");
				} catch (ClassNotFoundException e) {
					throw new IllegalStateException(
						"SimulationRunnerFactory not registered: jmt-jsimg-gui is not on the classpath", e);
				}
			}
			return instance.create(gui, sd);
		}
	}
}
