package gui.fest;

import java.awt.Frame;
import java.io.File;

import analytical.ExactModel;
import jmt.common.exception.InputDataException;
import jmt.common.exception.SolverException;
import jmt.common.exception.UnsupportedModelException;
import jmva.link.SolverClient;

/**
 * Stands in for the JMVA solver in GUI tests: records the call and throws the scripted exception, so no
 * analytical solver runs. (The inherited constructor only creates an idle dispatcher.)
 */
class StubSolverClient extends SolverClient {

	private final Exception failure;
	int calls;

	StubSolverClient(Frame owner, Exception failure) {
		super(owner);
		this.failure = failure;
	}

	@Override
	public File solve(ExactModel model) throws UnsupportedModelException, InputDataException, SolverException {
		calls++;
		if (failure instanceof InputDataException) {
			throw (InputDataException) failure; // UnsupportedModelException included
		}
		throw (SolverException) failure;
	}
}
