package jmt.fx.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.control.ToggleButton;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

/** The toolbar and mouse wiring of the editor, driven with real clicks on a fake document. */
@ExtendWith(ApplicationExtension.class)
class GraphEditorPaneTest {

	private final FakeDocument doc = new FakeDocument();
	private int changes;
	private GraphEditorPane pane;

	@Start
	void start(Stage stage) {
		pane = new GraphEditorPane(doc, () -> changes++);
		stage.setScene(new Scene(pane, 900, 600));
		stage.show();
	}

	/** Screen position of a canvas coordinate. */
	private Point2D at(double x, double y) {
		var canvas = pane.lookup("#canvas");
		return canvas.localToScreen(x, y);
	}

	@Test
	void toolbarOffersSelectConnectAndOneButtonPerStationType(FxRobot r) {
		for (String id : new String[] { "tool-select", "tool-connect", "add-Source", "add-Server", "add-Sink", "delete" }) {
			assertTrue(r.lookup("#" + id).tryQuery().isPresent(), id);
		}
		assertTrue(r.lookup("#tool-select").queryAs(ToggleButton.class).isSelected());
	}

	@Test
	void buildASmallNetworkWithTheMouse(FxRobot r) {
		r.clickOn("#add-Source");
		r.clickOn(at(100, 100));
		r.clickOn("#add-Server");
		r.clickOn(at(300, 100));
		r.clickOn("#add-Sink");
		r.clickOn(at(500, 100));
		assertEquals(3, doc.stations().size());
		assertTrue(r.lookup("#tool-select").queryAs(ToggleButton.class).isSelected(), "falls back to Select after placing");

		r.clickOn("#tool-connect");
		r.clickOn(at(100, 100));
		r.clickOn(at(300, 100));
		r.clickOn(at(300, 100));
		r.clickOn(at(500, 100));
		assertEquals(2, doc.connections().size());
		assertTrue(changes > 0);
	}

	@Test
	void draggingAStationMovesIt(FxRobot r) {
		doc.add("Server", 200, 200);
		r.clickOn(at(10, 10));
		r.drag(at(220, 220)).dropTo(at(320, 260));
		var s = doc.stations().get(0);
		assertEquals(300, s.x(), 1.5);
		assertEquals(240, s.y(), 1.5);
	}

	@Test
	void deleteButtonRemovesTheSelectedStation(FxRobot r) {
		r.clickOn("#add-Server");
		r.clickOn(at(300, 300));
		r.clickOn("#delete");
		assertTrue(doc.stations().isEmpty());
	}

	@Test
	void zoomKeepsMouseCoordinatesInModelUnitsAndDuplicateCopiesTheSelection(FxRobot r) {
		r.clickOn("#zoom-in");
		assertEquals(1.25, pane.zoomLevel(), 1e-9);
		r.clickOn("#add-Server");
		r.clickOn(at(300, 200));
		var s = doc.stations().get(0);
		assertEquals(300, s.x() + 45, 2.0, "centre of the 90 wide server lands under the click");
		r.clickOn("#duplicate");
		assertEquals(2, doc.stations().size());
		assertEquals(s.x() + 30, doc.stations().get(1).x(), 1e-9);
		r.clickOn("#zoom-reset");
		assertEquals(1, pane.zoomLevel(), 1e-9);
	}

	@Test
	void resultsExportAsCsvWithQuoting() {
		String csv = ResultsWindow.toCsv(java.util.List.of(new SimulationService.Measure("Response Time", "A,B", "c", 1.5, 1, 2, true)));
		assertEquals("index,station,class,mean,lower,upper,reached\nResponse Time,\"A,B\",c,1.5,1.0,2.0,true\n", csv);
	}

	@Test
	void whatIfScalesArrivalRatesPerStepAndRestoresThem() throws Exception {
		FakeDocument doc = new FakeDocument();
		doc.addOpenClass("c", 2.0);
		java.util.List<Double> seen = new java.util.ArrayList<>();
		SimulationService sim = (d, max) -> {
			seen.add(d.classes().get(0).rate());
			return java.util.List.of();
		};
		var steps = WhatIf.run(doc, sim, 1, new WhatIf.Setup(true, WhatIf.Type.ARRIVAL, 100, 150, 3, "", ""));
		assertEquals(java.util.List.of(1.0, 1.25, 1.5), seen);
		assertEquals(3, steps.size());
		assertEquals(1.0, doc.classes().get(0).rate(), 1e-9);
	}

	@Test
	void whatIfOnOneClassLeavesTheOthersAlone() throws Exception {
		FakeDocument doc = new FakeDocument();
		doc.addOpenClass("a", 1.0);
		doc.addOpenClass("b", 1.0);
		java.util.List<java.util.List<Double>> seen = new java.util.ArrayList<>();
		SimulationService sim = (d, max) -> {
			seen.add(d.classes().stream().map(GraphDocument.ClassParams::rate).toList());
			return java.util.List.of();
		};
		WhatIf.run(doc, sim, 1, new WhatIf.Setup(true, WhatIf.Type.ARRIVAL, 100, 200, 2, "b", ""));
		assertEquals(java.util.List.of(java.util.List.of(1.0, 1.0), java.util.List.of(1.0, 2.0)), seen);
	}

	@Test
	void whatIfResultsRenderWithConfidenceBars(FxRobot r) throws Exception {
		var steps = java.util.List.of(
				new WhatIf.Step(100, java.util.List.of(new SimulationService.Measure("Response Time", "Q", "c", 2, 1.5, 2.5, true))),
				new WhatIf.Step(150, java.util.List.of(new SimulationService.Measure("Response Time", "Q", "c", 3, 2.5, 3.5, false))));
		java.util.concurrent.atomic.AtomicReference<javafx.stage.Stage> st = new java.util.concurrent.atomic.AtomicReference<>();
		r.interact(() -> st.set(WhatIf.show(null, steps, WhatIf.Setup.OFF)));
		javafx.application.Platform.runLater(() -> {
		});
		assertEquals(1, ((javafx.scene.control.TabPane) st.get().getScene().getRoot()).getTabs().size());
		r.interact(() -> st.get().close());
	}

	@Test
	void copyAndPasteKeepSeveralStationsAndTheirConnection() {
		FakeDocument doc = new FakeDocument();
		Object a = doc.addStation("Source", 100, 100), b = doc.addStation("Sink", 300, 100);
		doc.connect(a, b);
		EditorState st = new EditorState(doc);
		st.press(50, 50); // empty space: starts a rubber band
		st.drag(400, 250);
		st.release();
		assertEquals(2, st.selectedStations().size());
		st.copySelection();
		st.paste();
		assertEquals(4, doc.stations().size());
		assertEquals(2, doc.connections().size());
		assertEquals(2, st.selectedStations().size());
		st.deleteSelection();
		assertEquals(2, doc.stations().size());
	}

	@Test
	void draggingASelectedStationMovesTheWholeSelection() {
		FakeDocument doc = new FakeDocument();
		Object a = doc.addStation("Source", 100, 100), b = doc.addStation("Sink", 300, 100);
		EditorState st = new EditorState(doc);
		st.press(50, 50);
		st.drag(500, 250);
		st.release();
		st.press(110, 110);
		st.drag(130, 120);
		st.release();
		assertEquals(120, doc.stations().get(0).x(), 1e-9);
		assertEquals(320, doc.stations().get(1).x(), 1e-9);
	}
}
