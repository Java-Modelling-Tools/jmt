package gui.fest;

import java.awt.Frame;
import java.io.File;

import analytical.ExactModel;
import jmt.common.exception.SolverException;
import jmt.framework.xml.XMLUtils;
import jmva.link.SolverClient;

/**
 * Stands in for the JMVA solver in GUI tests: the results are read from a model file that already
 * holds them, so no analytical solver runs. (The inherited constructor only creates an idle dispatcher.)
 */
class CannedSolverClient extends SolverClient {

	private final File solved;
	int calls;
	/** Whether the model handed to the solver still had results. */
	boolean receivedResults;

	CannedSolverClient(Frame owner, File solved) {
		super(owner);
		this.solved = solved;
	}

	@Override
	public File solve(ExactModel model) throws SolverException {
		calls++;
		receivedResults = model.hasResults();
		try {
			if (!model.loadDocument(new XMLUtils().loadXML(solved))) {
				throw new SolverException("cannot load " + solved);
			}
		} catch (SolverException e) {
			throw e;
		} catch (Exception e) {
			throw new SolverException("cannot load " + solved, e);
		}
		return solved;
	}
}
