package jsimgraph.controller;

import static org.junit.jupiter.api.Assertions.*;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SaveLoadWarningTest {

	@TempDir
	Path dir;

	@Test
	void savedModelWithOverloadedStationIsReported() throws Exception {
		File model = new File(getClass().getResource("/jsimgraph/overloaded.jsimg").toURI());
		java.util.List<QueueNet.LoadCheck.Overload> over = SaveLoadWarning.check(model);
		assertFalse(over.isEmpty());
		assertEquals("Queue 2", over.get(0).station);
		assertTrue(over.get(0).rho >= 1);
	}

	@Test
	void unreadableFileIsSilent() throws Exception {
		Path junk = dir.resolve("junk.jsimg");
		Files.writeString(junk, "not xml");
		assertTrue(SaveLoadWarning.check(junk.toFile()).isEmpty());
	}
}
