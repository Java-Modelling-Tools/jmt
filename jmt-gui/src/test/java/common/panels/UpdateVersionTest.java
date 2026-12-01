package common.panels;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class UpdateVersionTest {

	@Test
	public void aReleaseCandidateIsOlderThanItsReleaseAndNewerThanTheOneBefore() {
		assertTrue(UpdatePanel.compareVersions("1.6.0-rc1", "1.6.0") < 0);
		assertTrue(UpdatePanel.compareVersions("1.6.0", "1.6.0-rc1") > 0);
		assertTrue(UpdatePanel.compareVersions("1.6.0-rc1", "1.5.0") > 0);
		assertTrue(UpdatePanel.compareVersions("1.6.0-rc1", "1.6.0-rc2") < 0);
	}
}
