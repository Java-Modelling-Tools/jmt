package jaba.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JabaSessionTest {

	private static final File TWO = new File("../examples/jaba/2cl_3stat_1commonsat.jaba");
	private static final File THREE = new File("../examples/jaba/3cl_3stat_1commonsat.jaba");

	@TempDir
	File tmp;

	@Test
	void anExampleOpensAndSolves() throws Exception {
		JabaSession s = JabaSession.open(TWO);
		assertEquals(2, s.model().getClasses());
		assertEquals(3, s.model().getStations());
		var r = s.solve();
		assertFalse(r.getSaturationSectors().isEmpty());
		String text = JabaWindow.sectorsText(r);
		assertTrue(text.contains("Bottleneck Regions for: Server1 Server3"), text);
		assertFalse(text.contains("<"), text);
		assertFalse(s.isDirty());
	}

	@Test
	void aThreeClassExampleSolves() throws Exception {
		var r = JabaSession.open(THREE).solve();
		assertFalse(r.getSaturationSectors().isEmpty());
		assertTrue(JabaWindow.sectorsText(r).contains("Station1 Station2 Station3"));
	}

	@Test
	void aNewModelSolvesSavesAndReopens() throws Exception {
		JabaSession s = JabaSession.create();
		assertTrue(s.solve().getSaturationSectors().size() > 0);
		File f = new File(tmp, "m.jaba");
		s.save(f);
		assertEquals(2, JabaSession.open(f).model().getStations());
	}
}
