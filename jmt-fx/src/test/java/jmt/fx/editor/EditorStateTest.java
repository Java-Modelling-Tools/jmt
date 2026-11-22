package jmt.fx.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import jmt.fx.editor.GraphDocument.Connection;

class EditorStateTest {

	private final FakeDocument doc = new FakeDocument();
	private final EditorState st = new EditorState(doc);
	private final Object src = doc.add("Source", 100, 100); // 66 x 52
	private final Object srv = doc.add("Server", 400, 100); // 90 x 59
	private final Object snk = doc.add("Sink", 700, 100); // 48 x 52

	@Test
	void pressingAStationSelectsItAndPressingEmptySpaceClears() {
		st.press(110, 110);
		assertEquals(src, st.selectedStation());
		st.release();
		st.press(10, 10);
		assertNull(st.selectedStation());
	}

	@Test
	void draggingMovesTheStationKeepingTheGrabOffset() {
		st.press(110, 110); // 10, 10 inside the source
		st.drag(210, 160);
		st.release();
		var s = doc.stations().get(0);
		assertEquals(200, s.x(), 1e-9);
		assertEquals(150, s.y(), 1e-9);
	}

	@Test
	void aStationCannotBeDraggedIntoNegativeCoordinates() {
		st.press(110, 110);
		st.drag(-50, -50);
		var s = doc.stations().get(0);
		assertEquals(0, s.x(), 0);
		assertEquals(0, s.y(), 0);
	}

	@Test
	void draggingEmptySpaceMovesNothing() {
		st.press(10, 10);
		st.drag(300, 300);
		assertEquals(100, doc.stations().get(0).x(), 0);
		assertFalse(doc.isDirty());
	}

	@Test
	void topmostStationWinsWhenTwoOverlap() {
		Object top = doc.add("Server", 105, 105);
		assertEquals(top, st.stationAt(120, 120).key());
	}

	@Test
	void connectToolJoinsTwoStationsWithTwoClicks() {
		st.useConnect();
		st.press(110, 110);
		assertEquals(src, st.connectFrom());
		st.press(420, 120);
		assertEquals(java.util.List.of(new Connection(src, srv)), doc.connections());
		assertNull(st.connectFrom());
	}

	@Test
	void connectingIntoARefusingStationReportsItAndConnectsNothing() {
		st.useConnect();
		st.press(420, 120); // server
		st.press(110, 110); // into the source: the document refuses
		assertTrue(doc.connections().isEmpty());
		assertEquals("These stations cannot be connected", st.message());
	}

	@Test
	void connectingAStationToItselfIsRefused() {
		st.useConnect();
		st.press(110, 110);
		st.press(120, 120);
		assertTrue(doc.connections().isEmpty());
		assertNotNull(st.connectFrom()); // still waiting for a target
	}

	@Test
	void clickingEmptySpaceCancelsAPendingConnection() {
		st.useConnect();
		st.press(110, 110);
		st.press(10, 400);
		assertNull(st.connectFrom());
	}

	@Test
	void addToolPlacesACenteredStationThenReturnsToSelect() {
		st.useAdd("Server");
		st.press(300, 400);
		assertEquals(4, doc.stations().size());
		var s = doc.stations().get(3);
		assertEquals("Server", s.type());
		assertEquals(300 - 45, s.x(), 1e-9);
		assertEquals(400 - 29.5, s.y(), 1e-9);
		assertEquals(s.key(), st.selectedStation());
		assertEquals(EditorState.Tool.SELECT, st.tool());
	}

	@Test
	void addToolDoesNothingWhenClickingOnAStation() {
		st.useAdd("Sink");
		st.press(110, 110);
		assertEquals(3, doc.stations().size());
		assertEquals(EditorState.Tool.ADD, st.tool());
	}

	@Test
	void deleteRemovesTheSelectedStationAndItsConnections() {
		doc.connect(src, srv);
		doc.connect(srv, snk);
		st.press(420, 120);
		st.release();
		st.deleteSelection();
		assertEquals(2, doc.stations().size());
		assertTrue(doc.connections().isEmpty());
		assertNull(st.selectedStation());
	}

	@Test
	void clickingOnAnEdgeSelectsItAndDeleteDisconnects() {
		doc.connect(src, srv);
		double[] l = st.edgeLine(new Connection(src, srv));
		st.press((l[0] + l[2]) / 2, (l[1] + l[3]) / 2);
		assertEquals(new Connection(src, srv), st.selectedEdge());
		st.deleteSelection();
		assertTrue(doc.connections().isEmpty());
		assertEquals(3, doc.stations().size());
	}

	@Test
	void edgeLineLeavesBothStationsAtTheirBorders() {
		doc.connect(src, srv);
		double[] l = st.edgeLine(new Connection(src, srv));
		assertEquals(166, l[0], 1e-9); // right border of the 66 px wide source at x = 100
		assertEquals(400, l[2], 1e-9); // left border of the server
	}

	@Test
	void distanceToSegmentIsZeroOnTheSegmentAndEuclideanBeyondTheEnds() {
		assertEquals(0, EditorState.distanceToSegment(5, 0, 0, 0, 10, 0), 1e-9);
		assertEquals(5, EditorState.distanceToSegment(5, 5, 0, 0, 10, 0), 1e-9);
		assertEquals(5, EditorState.distanceToSegment(13, 4, 0, 0, 10, 0), 1e-9);
	}

	@Test
	void releasingTheMouseEndsTheGesture() {
		st.press(110, 110);
		st.release();
		assertEquals(1, doc.gestures);
	}

	@Test
	void renameTrimsAndIgnoresBlankNames() {
		st.rename(src, "  Arrivals ");
		assertEquals("Arrivals", doc.stations().get(0).name());
		st.rename(src, "   ");
		st.rename(src, null);
		assertEquals("Arrivals", doc.stations().get(0).name());
	}

	@Test
	void undoRestoresTheDocumentAndDropsTheSelection() {
		st.press(110, 110);
		st.release();
		doc.checkpoint();
		doc.moveStation(src, 500, 500);
		st.undo();
		assertEquals(100, doc.stations().get(0).x(), 0);
		assertNull(st.selectedStation());
		st.redo();
		assertEquals(500, doc.stations().get(0).x(), 0);
	}

	@Test
	void undoWithNothingToUndoKeepsTheSelection() {
		st.press(110, 110);
		st.undo();
		assertEquals(src, st.selectedStation());
	}
}
