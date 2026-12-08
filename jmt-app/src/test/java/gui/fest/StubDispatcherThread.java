package gui.fest;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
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

	/** The model file, when the GUI started from a file. */
	File simulationFile;
	/** The model XML and the results hint, when the GUI started from memory. */
	byte[] simulationXml;
	File resultsHint;

	StubDispatcherThread(GuiInterface gui, SimulationDefinition sd) {
		super(gui, sd);
	}

	@Override
	public void startSimulation(File simulationFile) {
		this.simulationFile = simulationFile;
		started();
	}

	@Override
	public void startSimulation(InputStream model, File resultsHint) {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buffer = new byte[8192];
			for (int n; (n = model.read(buffer)) > 0;) {
				out.write(buffer, 0, n);
			}
			this.simulationXml = out.toByteArray();
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
		this.resultsHint = resultsHint;
		started();
	}

	private void started() {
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
