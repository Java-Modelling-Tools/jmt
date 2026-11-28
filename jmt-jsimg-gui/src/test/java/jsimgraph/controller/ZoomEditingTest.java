package jsimgraph.controller;

import static org.junit.Assert.assertEquals;

import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.lang.reflect.Field;

import javax.swing.SwingUtilities;

import org.jgraph.graph.GraphConstants;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import jsimgraph.JGraphMod.JmtCell;
import jsimgraph.JGraphMod.JmtJGraph;
import jsimgraph.mainGui.JSIMGraphMain;

/** Editing at several zoom levels on a real canvas; skipped without a display (run with xvfb-run). */
public class ZoomEditingTest {

	static final double[] SCALES = {0.5, 1.0, 2.0};

	JSIMGraphMain window;
	Mediator m;

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		common.Defaults.set("showDefaultTemplates", "false"); // avoid the modal download prompt; not saved
		onEdt(new Task() {
			public void run() throws Exception {
				window = new JSIMGraphMain();
				Field f = JSIMGraphMain.class.getDeclaredField("mediator");
				f.setAccessible(true);
				m = (Mediator) f.get(window);
			}
		});
	}

	// --- helpers ---------------------------------------------------------------------------------

	interface Task {
		void run() throws Exception;
	}

	static void onEdt(final Task t) throws Exception {
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				try {
					t.run();
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			}
		});
	}

	/** A fresh model shown at the given scale. */
	void newModel(double scale) {
		if (m.getModel() != null) {
			m.getModel().resetSaveState(); // otherwise a modal "save changes?" dialog blocks the test
		}
		m.newModel();
		m.getGraph().setScale(scale);
	}

	GraphMouseListener listener() throws Exception {
		Field f = Mediator.class.getDeclaredField("mouseListener");
		f.setAccessible(true);
		return (GraphMouseListener) f.get(m);
	}

	/** A left button event at the given model position. */
	MouseEvent at(int id, double modelX, double modelY) {
		double s = m.getGraph().getScale();
		return new MouseEvent(m.getGraph(), id, System.currentTimeMillis(), InputEvent.BUTTON1_MASK,
				(int) Math.round(modelX * s), (int) Math.round(modelY * s), 1, false, MouseEvent.BUTTON1);
	}

	JmtCell insert(String cellClass, int x, int y) throws Exception {
		listener().setInsertState(cellClass);
		listener().mousePressed(at(MouseEvent.MOUSE_PRESSED, x, y));
		listener().mouseReleased(at(MouseEvent.MOUSE_RELEASED, x, y));
		return ((JmtJGraph) m.getGraph()).getVertexAt(x + 1, y + 1);
	}

	// --- tests -----------------------------------------------------------------------------------

	@Test
	public void insertLandsWhereClickedAtEveryScale() throws Exception {
		onEdt(new Task() {
			public void run() throws Exception {
				for (double s : SCALES) {
					newModel(s);
					JmtCell cell = insert("ServerCell", 400, 200);
					org.junit.Assert.assertNotNull("no station at the clicked point, scale " + s, cell);
					Rectangle2D b = GraphConstants.getBounds(cell.getAttributes());
					assertEquals("x at scale " + s, 400, b.getX(), 1);
					assertEquals("y at scale " + s, 200, b.getY(), 1);
				}
			}
		});
	}

	@Test
	public void insertOnAnOccupiedSpotIsRefusedAtEveryScale() throws Exception {
		onEdt(new Task() {
			public void run() throws Exception {
				for (double s : SCALES) {
					newModel(s);
					// placed in model coordinates, so only the second click depends on the scale
					m.InsertCell(new Point(400, 200), m.getCellFactory().createCell("ServerCell"));
					insert("ServerCell", 410, 210);
					assertEquals("scale " + s, 1, m.getModel().getStationKeys().size());
				}
			}
		});
	}

	@Test
	public void gridSnapDoesNotDependOnScale() throws Exception {
		onEdt(new Task() {
			public void run() throws Exception {
				newModel(1);
				m.toggleGrid();
				Point input = new Point(133, 147);
				Point2D atOne = m.snapModel(input);
				m.getGraph().setScale(2);
				assertEquals(atOne, m.snapModel(input));
				assertEquals(new Point(133, 147), input);
				assertEquals(new Point(140, 140), atOne);
			}
		});
	}
}
