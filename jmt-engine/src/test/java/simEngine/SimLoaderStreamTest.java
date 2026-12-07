package simEngine;

import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import simDispatcher.DispatcherJSIMschema;

/** Loading and running a model held in memory, with no model file on disk. */
@Tag("simulation")
class SimLoaderStreamTest {

	@TempDir
	Path dir;

	private byte[] model() throws IOException {
		return Files.readAllBytes(QueueNet.NetFixtures.model(dir, "closed_1class_2stat").toPath());
	}

	@Test
	void loadsFromStreamAndKeepsTheHintWithoutOpeningIt() throws Exception {
		File hint = dir.resolve("never-created.xml").toFile();
		Simulation sim = new SimLoader(new ByteArrayInputStream(model()), hint.getAbsolutePath()).getSim();
		assertNotNull(sim);
		assertEquals(hint.getAbsolutePath(), sim.getXmlSimModelDefPath());
		assertFalse(hint.exists());
	}

	@Test
	void malformedXmlFromStreamGivesNoSimulation() throws Exception {
		// same behaviour as the file-based constructor (see SimLoaderTest)
		assertNull(new SimLoader(new ByteArrayInputStream("<sim>".getBytes()), "x.xml").getSim());
	}

	@Test
	void dispatcherSolvesFromStreamAndWritesResultsNextToTheHint() throws Exception {
		File outDir = Files.createDirectory(dir.resolve("out")).toFile();
		File hint = new File(outDir, "model.xml");
		DispatcherJSIMschema d = new DispatcherJSIMschema(new ByteArrayInputStream(model()), hint);
		d.setSimulationSeed(1L);
		d.setSimulationMaxDuration(5000);
		assertTrue(d.solveModel());
		File out = d.getOutputFile();
		assertNotNull(out);
		assertEquals(outDir.getCanonicalFile(), out.getParentFile().getCanonicalFile());
		assertFalse(hint.exists());
	}
}
