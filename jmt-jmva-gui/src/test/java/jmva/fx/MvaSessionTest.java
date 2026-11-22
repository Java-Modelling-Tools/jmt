package jmva.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import analytical.ExactModel;
import solvers.SolverAlgorithm;

class MvaSessionTest {

	private static final File EXAMPLE = new File("../examples/jmva/2cl_3stat_closed.jmva");

	@TempDir
	File tmp;

	@Test
	void openingAnExampleGivesItsStructure() throws Exception {
		MvaSession s = MvaSession.open(EXAMPLE);
		assertEquals(3, s.model().getStations());
		assertEquals(2, s.model().getClasses());
		assertFalse(s.isDirty());
	}

	@Test
	void solvingReproducesTheStoredSolution() throws Exception {
		MvaSession s = MvaSession.open(EXAMPLE);
		double stored = s.model().getQueueLen(SolverAlgorithm.EXACT)[0][0][0];
		assertEquals(0.4612728673960696, stored, 1e-9);
		s.model().discardResults();
		s.model().setServiceTimes(s.model().getServiceTimes()); // no-op edit keeps the model valid
		s.solve();
		assertEquals(stored, s.model().getQueueLen(SolverAlgorithm.EXACT)[0][0][0], 1e-9);
	}

	@Test
	void aModelEditedFromScratchSolvesSavesAndReopens() throws Exception {
		MvaSession s = MvaSession.create();
		ExactModel m = s.model();
		m.setServiceTimes(new double[][][] { { { 0.5 } } });
		m.setClassData(new double[] { 3 });
		s.solve();
		assertTrue(m.hasResults());
		File f = new File(tmp, "m.jmva");
		s.save(f);
		MvaSession back = MvaSession.open(f);
		assertEquals(m.getQueueLen(SolverAlgorithm.EXACT)[0][0][0], back.model().getQueueLen(SolverAlgorithm.EXACT)[0][0][0], 1e-9);
		assertEquals(f, back.file());
	}
}
