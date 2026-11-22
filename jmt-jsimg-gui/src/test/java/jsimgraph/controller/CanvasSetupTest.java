package jsimgraph.controller;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import javax.swing.undo.UndoManager;

import org.jgraph.graph.DefaultGraphCell;
import org.junit.jupiter.api.Test;

import jsimgraph.JGraphMod.JmtJGraph;

class CanvasSetupTest {

	private final Mediator mediator = new Mediator();
	private final GraphMouseListener mouse = new GraphMouseListener(mediator);
	private final UndoManager manager = new UndoManager();
	private final UndoManagerProxy undo = new UndoManagerProxy(manager);

	private static void insertCell(JmtJGraph g) {
		g.getModel().insert(new Object[] { new DefaultGraphCell("c") }, null, null, null, null);
	}

	@Test
	void freshCanvasHasGridNoCloningAndTheMouseListener() {
		JmtJGraph g = CanvasSetup.create(mediator, mouse, undo);
		assertEquals(CanvasSetup.GRID_SIZE, g.getGridSize(), 0);
		assertTrue(g.isGridVisible());
		assertFalse(g.isCloneable());
		assertTrue(Arrays.asList(g.getMouseListeners()).contains(mouse));
		assertTrue(Arrays.asList(g.getMouseMotionListeners()).contains(mouse));
	}

	@Test
	void editsAreRecordedUntilDetached() {
		JmtJGraph g = CanvasSetup.create(mediator, mouse, undo);
		insertCell(g);
		assertTrue(manager.canUndo());

		CanvasSetup.detach(g, undo);
		assertFalse(manager.canUndo()); // history forgotten
		insertCell(g);
		assertFalse(manager.canUndo()); // and no longer listening
	}

	@Test
	void creatingACanvasStartsWithEmptyUndoHistory() {
		insertCell(CanvasSetup.create(mediator, mouse, undo));
		assertTrue(manager.canUndo());
		CanvasSetup.create(mediator, mouse, undo);
		assertFalse(manager.canUndo());
	}
}
