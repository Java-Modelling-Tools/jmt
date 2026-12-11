package common.update;

import static common.update.UpdateChecker.InstallKind.INSTALLED;
import static common.update.UpdateChecker.InstallKind.OTHER;
import static common.update.UpdateChecker.InstallKind.SINGLEJAR;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Optional;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.Test;

class UpdateCheckerTest {

	@Test
	void latestVersionComesFromTheFolderOfTheFirstVersionedItem() throws Exception {
		try (InputStream in = getClass().getResourceAsStream("/common/update/rss-sample.xml")) {
			assertEquals(Optional.of("1.5.1"), UpdateChecker.parseLatestVersion(in));
		}
	}

	@Test
	void feedWithoutVersionedItemsGivesEmpty() throws Exception {
		String rss = "<rss><channel><item><title>/jmt/old-stuff/notes.txt</title></item></channel></rss>";
		assertEquals(Optional.empty(), UpdateChecker.parseLatestVersion(new ByteArrayInputStream(rss.getBytes("UTF-8"))));
	}

	@Test
	void uploadToAnOlderFolderDoesNotHideTheNewestRelease() throws Exception {
		String rss = "<rss><channel><item><title>/jmt/JMT-1.4.0/README.textile</title></item>"
				+ "<item><title>/jmt/JMT-1.5.1/JMT-installer-1.5.1.jar</title></item>"
				+ "<item><title>/jmt/JMT-1.5.0/JMT-installer-1.5.0.jar</title></item></channel></rss>";
		assertEquals(Optional.of("1.5.1"), UpdateChecker.parseLatestVersion(new ByteArrayInputStream(rss.getBytes("UTF-8"))));
	}

	@Test
	void versionOrdering() {
		assertTrue(UpdateChecker.compareVersions("1.5.0", "1.5.1") < 0);
		assertTrue(UpdateChecker.compareVersions("1.10.0", "1.9.9") > 0);
		assertTrue(UpdateChecker.compareVersions("1.5.1-BETA1", "1.5.1") < 0);
		assertTrue(UpdateChecker.compareVersions("1.5.1-BETA1", "1.5.1-BETA2") < 0);
		assertEquals(0, UpdateChecker.compareVersions(" 1.5.1\n", "1.5.1"));
	}

	@Test
	void unparsableVersionsNeverNotify() {
		assertFalse(UpdateChecker.isNewer("1.5.1", "1.5.1-SNAPSHOT"));
		assertFalse(UpdateChecker.isNewer("1.5.1", ""));
		assertFalse(UpdateChecker.isNewer(null, "1.5.0"));
		assertTrue(UpdateChecker.isNewer("1.5.1", "1.5.0 "));
		assertThrows(IllegalArgumentException.class, () -> UpdateChecker.compareVersions("x", "1.5.0"));
	}

	@Test
	void installKindFromJarName() {
		assertEquals(SINGLEJAR, UpdateChecker.installKind("/home/u/Downloads/JMT-singlejar-1.5.0.jar"));
		assertEquals(INSTALLED, UpdateChecker.installKind("C:/Program Files/JMT/JMT.jar"));
		assertEquals(OTHER, UpdateChecker.installKind("/home/u/git/jmt/jmt-gui/target/classes/"));
		assertEquals(OTHER, UpdateChecker.installKind("/tmp/my-jmt.jar"));
	}

	@Test
	void skippedVersionIsRememberedAndOnlyThatVersionIsSilenced() throws Exception {
		Preferences p = Preferences.userRoot().node("jmt-test-" + System.nanoTime());
		try {
			UpdateChecker c = new UpdateChecker(p);
			assertTrue(c.shouldNotifyAtStartup("1.5.1", "1.5.0"));
			c.skip("1.5.1");
			assertEquals("1.5.1", c.skippedVersion());
			assertFalse(c.shouldNotifyAtStartup("1.5.1", "1.5.0"));
			assertTrue(c.shouldNotifyAtStartup("1.5.2", "1.5.0"));
			assertFalse(c.shouldNotifyAtStartup("1.5.0", "1.5.0"));
		} finally {
			p.removeNode();
		}
	}
}
