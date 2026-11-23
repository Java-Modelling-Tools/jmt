package jsimgraph.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jmt.fx.editor.GraphDocument;
import jmt.fx.editor.GraphDocument.Station;

/** The JavaFX editor's model adapter, against a real example model and the real reader and writer. */
class ModelDocumentServiceTest {

	/** source -> M/M/1/11 queue -> sink */
	private static final File EXAMPLE = new File("../examples/jsim/qn_models/open_1class_1stat_mm1k.jsimg");

	@TempDir
	File tmp;

	private final ModelDocumentService service = new ModelDocumentService();

	private static List<String> types(GraphDocument d) {
		return d.stations().stream().map(Station::type).sorted().collect(Collectors.toList());
	}

	@Test
	void anExampleModelOpensWithItsStationsAndConnections() throws IOException {
		GraphDocument d = service.open(EXAMPLE);
		assertEquals(List.of("Server", "Sink", "Source"), types(d));
		assertEquals(2, d.connections().size());
		assertFalse(d.isDirty());
		assertEquals(EXAMPLE, d.file());
		for (Station s : d.stations()) {
			assertNotNull(s.name());
			assertTrue(s.x() >= 0 && s.y() >= 0, s.name());
		}
	}

	@Test
	void aNewDocumentIsEmptyAndClean() {
		GraphDocument d = service.create();
		assertTrue(d.stations().isEmpty());
		assertFalse(d.isDirty());
		assertEquals(null, d.file());
	}

	@Test
	void everyPaletteTypeCanBeAdded() {
		GraphDocument d = service.create();
		for (String t : d.stationTypes()) {
			d.addStation(t, 10, 10);
		}
		assertEquals(d.stationTypes().size(), d.stations().size());
	}

	@Test
	void editsMarkTheDocumentDirtyAndSavingClearsIt() throws IOException {
		GraphDocument d = service.open(EXAMPLE);
		Station first = d.stations().get(0);
		d.moveStation(first.key(), first.x() + 40, first.y() + 20);
		assertTrue(d.isDirty());
		File out = new File(tmp, "moved.jsimg");
		service.save(d, out);
		assertFalse(d.isDirty());
		assertEquals(out, d.file());
	}

	@Test
	void movingBySavingAndReopeningKeepsPositionsAndStructure() throws IOException {
		GraphDocument d = service.open(EXAMPLE);
		Station first = d.stations().get(0);
		d.moveStation(first.key(), 333, 222);
		File out = new File(tmp, "roundtrip.jsimg");
		service.save(d, out);

		GraphDocument again = service.open(out);
		assertEquals(types(d), types(again));
		assertEquals(d.connections().size(), again.connections().size());
		Station moved = again.stations().stream().filter(s -> s.name().equals(first.name())).findFirst().orElseThrow();
		assertEquals(333, moved.x(), 0.5);
		assertEquals(222, moved.y(), 0.5);
	}

	@Test
	void aNetworkBuiltFromScratchSavesAndReopens() throws IOException {
		GraphDocument d = service.create();
		Object src = d.addStation("Source", 40, 100);
		Object srv = d.addStation("Server", 200, 100);
		Object snk = d.addStation("Sink", 400, 100);
		assertTrue(d.connect(src, srv));
		assertTrue(d.connect(srv, snk));
		assertTrue(d.isDirty());
		File out = new File(tmp, "built.jsimg");
		service.save(d, out);
		GraphDocument again = service.open(out);
		assertEquals(List.of("Server", "Sink", "Source"), types(again));
		assertEquals(2, again.connections().size());
	}

	@Test
	void theModelRefusesAConnectionIntoASourceAndTheDocumentSaysSo() {
		GraphDocument d = service.create();
		Object src = d.addStation("Source", 40, 100);
		Object srv = d.addStation("Server", 200, 100);
		assertFalse(d.connect(srv, src));
		assertTrue(d.connections().isEmpty());
	}

	@Test
	void deletingAStationDropsItsConnections() throws IOException {
		GraphDocument d = service.open(EXAMPLE);
		Station queue = d.stations().stream().filter(s -> s.type().equals("Server")).findFirst().orElseThrow();
		d.deleteStation(queue.key());
		assertEquals(2, d.stations().size());
		assertTrue(d.connections().isEmpty());
	}

	@Test
	void disconnectingRemovesOnlyThatConnection() throws IOException {
		GraphDocument d = service.open(EXAMPLE);
		var c = d.connections().get(0);
		d.disconnect(c.from(), c.to());
		assertEquals(1, d.connections().size());
		assertEquals(3, d.stations().size());
	}

	@Test
	void openingAFileThatIsNotAModelFailsWithAReadableMessage() throws IOException {
		File junk = new File(tmp, "junk.jsimg");
		Files.writeString(junk.toPath(), "this is not xml");
		IOException e = assertThrows(IOException.class, () -> service.open(junk));
		assertNotNull(e.getMessage());
		assertFalse(e.getMessage().isBlank());
	}

	@Test
	void renameAndUndoRedoRoundTrip() throws IOException {
		GraphDocument d = service.open(EXAMPLE);
		int n = d.stations().size();
		Object key = d.stations().get(0).key();
		d.renameStation(key, "Renamed");
		assertTrue(d.stations().stream().anyMatch(s -> s.name().equals("Renamed")));
		d.deleteStation(d.stations().get(0).key());
		assertEquals(n - 1, d.stations().size());
		assertTrue(d.canUndo());
		d.undo();
		assertEquals(n, d.stations().size());
		assertTrue(d.stations().stream().anyMatch(s -> s.name().equals("Renamed")));
		d.undo();
		assertFalse(d.stations().stream().anyMatch(s -> s.name().equals("Renamed")));
		assertTrue(d.canRedo());
		d.redo();
		assertTrue(d.stations().stream().anyMatch(s -> s.name().equals("Renamed")));
	}

	@Test
	void aScratchNetworkWithAClassSimulates() throws Exception {
		GraphDocument d = service.create();
		Object src = d.addStation("Source", 10, 10);
		Object srv = d.addStation("Server", 150, 10);
		Object snk = d.addStation("Sink", 300, 10);
		assertTrue(d.connect(src, srv));
		assertTrue(d.connect(srv, snk));
		d.addOpenClass("Class1", 0.5);
		assertEquals(List.of("Class1"), d.classNames());
		var measures = new ModelSimulationService().run(d, 5);
		assertTrue(measures.stream().anyMatch(m -> m.type().equals("Number of Customers")), measures.toString());
	}

	@Test
	void stationAndClassParametersAreEditableAndUndoable() throws Exception {
		GraphDocument d = service.create();
		Object src = d.addStation("Source", 10, 10);
		Object srv = d.addStation("Server", 150, 10);
		Object snk = d.addStation("Sink", 300, 10);
		d.connect(src, srv);
		d.connect(srv, snk);
		d.addOpenClass("Class1", 0.5);
		assertEquals(null, d.stationParams(src).servers());
		d.setStationParams(srv, new GraphDocument.StationParams(2, 5, "LCFS", List.of(new GraphDocument.ClassMean("Class1", 0.25))));
		GraphDocument.StationParams p = d.stationParams(srv);
		assertEquals(2, p.servers());
		assertEquals(0.25, p.service().get(0).mean(), 1e-9);
		assertEquals(5, p.capacity());
		assertEquals("LCFS", p.policy());
		d.setClass(0, new GraphDocument.ClassParams("Jobs", true, 2.0, 0));
		GraphDocument.ClassParams c = d.classes().get(0);
		assertEquals("Jobs", c.name());
		assertEquals(2.0, c.rate(), 1e-9);
		assertFalse(new ModelSimulationService().run(d, 5).isEmpty());
		d.undo();
		assertEquals("Class1", d.classes().get(0).name());
		d.setClass(0, new GraphDocument.ClassParams("Class1", false, 0.5, 3));
		assertFalse(d.classes().get(0).open());
		assertEquals(3, d.classes().get(0).population());
	}

	@Test
	void aClosedClassSimulates() throws Exception {
		GraphDocument d = service.create();
		Object srv = d.addStation("Server", 150, 10);
		Object dly = d.addStation("Delay", 300, 10);
		d.connect(srv, dly);
		d.connect(dly, srv);
		d.addOpenClass("Class1", 1.0);
		d.setClass(0, new GraphDocument.ClassParams("Class1", false, 1.0, 4));
		var measures = new ModelSimulationService().run(d, 5);
		assertTrue(measures.stream().anyMatch(m -> m.type().equals("Number of Customers")), measures.toString());
	}

	@Test
	void routingProbabilitiesRoundTripAndSimulate() throws Exception {
		GraphDocument d = service.create();
		Object src = d.addStation("Source", 10, 10);
		Object r = d.addStation("Router", 100, 10);
		Object a = d.addStation("Server", 200, 0);
		Object b = d.addStation("Server", 200, 100);
		Object snk = d.addStation("Sink", 300, 10);
		d.connect(src, r);
		d.connect(r, a);
		d.connect(r, b);
		d.connect(a, snk);
		d.connect(b, snk);
		d.addOpenClass("Class1", 1.0);
		var targets = d.routing(r).targets();
		assertEquals(2, targets.size());
		d.setRouting(r, new GraphDocument.Routing("Probabilities", List.of(
				new GraphDocument.RoutingTarget(targets.get(0).key(), targets.get(0).name(), 0.3),
				new GraphDocument.RoutingTarget(targets.get(1).key(), targets.get(1).name(), 0.7))));
		var got = d.routing(r);
		assertEquals("Probabilities", got.strategy());
		assertEquals(0.3, got.targets().get(0).probability(), 1e-9);
		assertFalse(new ModelSimulationService().run(d, 5).isEmpty());
	}

	@Test
	void chosenIndicesAndSeedAreUsedAndSaved() throws Exception {
		GraphDocument d = service.create();
		Object src = d.addStation("Source", 10, 10);
		Object srv = d.addStation("Server", 150, 10);
		Object snk = d.addStation("Sink", 300, 10);
		d.connect(src, srv);
		d.connect(srv, snk);
		d.addOpenClass("Class1", 0.5);
		String name = d.stations().stream().filter(s -> s.type().equals("Server")).findFirst().get().name();
		d.setIndices(List.of(new GraphDocument.Index("Utilization", name, "Class1"), new GraphDocument.Index("System Throughput", "", "")));
		d.setSimSettings(new GraphDocument.SimSettings(false, 42));
		var ms = new ModelSimulationService().run(d, 5);
		assertTrue(ms.stream().anyMatch(m -> m.type().equals("Utilization")), ms.toString());
		assertTrue(ms.stream().noneMatch(m -> m.type().equals("Number of Customers")), ms.toString());
		File f = new File(tmp, "m.jsimg");
		service.save(d, f);
		GraphDocument back = service.open(f);
		assertEquals(d.indices(), back.indices());
		assertEquals(new GraphDocument.SimSettings(false, 42), back.simSettings());
	}

	@Test
	void aRunningSimulationCanBeCancelled() throws Exception {
		GraphDocument d = service.open(EXAMPLE);
		ModelSimulationService sim = new ModelSimulationService();
		Thread stopper = new Thread(() -> {
			try {
				Thread.sleep(1500);
			} catch (InterruptedException e) {
				return;
			}
			sim.cancel();
		});
		stopper.start();
		long t0 = System.currentTimeMillis();
		try {
			sim.run(d, 60);
		} catch (IllegalStateException expected) {
			// cancelled before the precision was reached
		}
		assertTrue(System.currentTimeMillis() - t0 < 30_000, "returned long before the 60 s cap");
	}

	@Test
	void aModelWithABlockingRegionSavesReopensAndSimulates() throws Exception {
		GraphDocument d = service.open(EXAMPLE);
		Object server = d.stations().stream().filter(s -> s.type().equals("Server")).findFirst().get().key();
		assertNotNull(d.addRegion(List.of(server)));
		java.io.File out = java.io.File.createTempFile("region", ".jsimg");
		out.deleteOnExit();
		service.save(d, out);
		GraphDocument again = service.open(out);
		assertEquals(1, again.regions().size());
		assertFalse(new ModelSimulationService().run(again, 5).isEmpty());
	}
}
