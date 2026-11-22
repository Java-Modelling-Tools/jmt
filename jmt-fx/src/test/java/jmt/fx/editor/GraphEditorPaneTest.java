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
}
