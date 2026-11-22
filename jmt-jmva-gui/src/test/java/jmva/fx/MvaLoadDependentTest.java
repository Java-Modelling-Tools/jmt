package jmva.fx;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import org.junit.jupiter.api.Test;

import analytical.ExactConstants;

class MvaLoadDependentTest {
	@Test
	void aLoadDependentModelOpensAndSolves() throws Exception {
		MvaSession s = MvaSession.open(new File("../examples/jmva/1cl_2stat_loaddep.jmva"));
		boolean ld = false;
		for (int t : s.model().getStationTypes()) {
			ld |= t == ExactConstants.STATION_LD;
		}
		assertTrue(ld);
		s.solve();
		assertTrue(s.model().hasResults());
	}
}
