package gui.fest;

import java.io.File;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import common.controller.DispatcherThread;
import common.definitions.GuiInterface;
import common.definitions.SimulationDefinition;

/** Stands in for the simulation dispatcher in GUI tests: records the start, never runs the engine. */
class StubDispatcherThread extends DispatcherThread {

	/** Every stub that was asked to start, in order. */
	static final List<StubDispatcherThread> STARTED = new CopyOnWriteArrayList<StubDispatcherThread>();

	/** A hook run when the GUI starts the simulation, e.g. to look at the files at that moment. */
	static volatile Runnable onStart;

	File simulationFile;

	StubDispatcherThread(GuiInterface gui, SimulationDefinition sd) {
		super(gui, sd);
	}

	@Override
	public void startSimulation(File simulationFile) {
		this.simulationFile = simulationFile;
		Runnable hook = onStart;
		if (hook != null) {
			hook.run();
		}
		STARTED.add(this);
	}

	@Override
	public void pauseSimulation() {
	}

	@Override
	public void stopSimulation() {
	}

	@Override
	public void restartSimulation() {
	}
}
