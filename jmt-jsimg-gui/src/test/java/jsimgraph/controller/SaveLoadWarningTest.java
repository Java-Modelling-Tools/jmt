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
		String message = SaveLoadWarning.check(model);
		assertNotNull(message);
		assertTrue(message.contains("rho"), message);
	}

	@Test
	void unreadableFileIsSilent() throws Exception {
		Path junk = dir.resolve("junk.jsimg");
		Files.writeString(junk, "not xml");
		assertNull(SaveLoadWarning.check(junk.toFile()));
	}
}
