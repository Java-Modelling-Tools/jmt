package jsimgraph.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.event.MouseWheelEvent;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.lang.reflect.Field;

import javax.swing.SwingUtilities;

import org.jgraph.graph.GraphConstants;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import org.jgraph.graph.PortView;

import jsimgraph.JGraphMod.CellComponent;
import jsimgraph.JGraphMod.JmtCell;
import jsimgraph.JGraphMod.JmtEdge;
import jsimgraph.JGraphMod.JmtJGraph;
import jsimgraph.definitions.JMTPath;
import jsimgraph.definitions.JSimGraphModel;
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

	static Object key(JmtCell cell) {
		return ((CellComponent) cell.getUserObject()).getKey();
	}

	static Point2D centre(JmtCell cell) {
		Rectangle2D b = GraphConstants.getBounds(cell.getAttributes());
		return new Point2D.Double(b.getCenterX(), b.getCenterY());
	}

	void event(int id, Point2D p) throws Exception {
		MouseEvent e = at(id, p.getX(), p.getY());
		if (id == MouseEvent.MOUSE_PRESSED) {
			listener().mousePressed(e);
		} else if (id == MouseEvent.MOUSE_RELEASED) {
			listener().mouseReleased(e);
		} else {
			listener().mouseDragged(e);
		}
	}

	/** Moves to the point first, as a real mouse does, then presses and releases. */
	void click(Point2D p) throws Exception {
		listener().mouseMoved(at(MouseEvent.MOUSE_MOVED, p.getX(), p.getY()));
		event(MouseEvent.MOUSE_PRESSED, p);
		event(MouseEvent.MOUSE_RELEASED, p);
	}

	/** A source at (100,100) and a server at (400,100), placed in model coordinates. */
	JmtCell[] sourceAndServer(double scale) {
		newModel(scale);
		m.setIsReleased(true); // in the application the last mouse release has already set this
		JmtCell source = m.getCellFactory().createCell("SourceCell");
		JmtCell server = m.getCellFactory().createCell("ServerCell");
		m.InsertCell(new Point(100, 100), source);
		m.InsertCell(new Point(400, 100), server);
		return new JmtCell[] { source, server };
	}

	Point2D outPort(JmtCell cell) {
		Point2D c = centre(cell);
		PortView port = m.getOutPortViewAt((int) c.getX(), (int) c.getY());
		return (Point2D) port.getLocation().clone();
	}

	/** Draws a curve from the source through model point (250,300) to the server. */
	void drawCurve(JmtCell[] c, Double scaleAfterMiddleClick) throws Exception {
		listener().setBezierConnectState();
		click(centre(c[0]));
		click(new Point(250, 300));
		if (scaleAfterMiddleClick != null) {
			m.getGraph().setScale(scaleAfterMiddleClick);
		}
		click(centre(c[1]));
	}

	void assertCurveThrough(JmtCell[] c, double x, double y, String message) {
		assertTrue("not connected, " + message, m.getModel().areConnected(key(c[0]), key(c[1])));
		JMTPath path = ((JSimGraphModel) m.getModel()).getConnectionShape(key(c[0]), key(c[1]));
		org.junit.Assert.assertNotNull("no curved connection, " + message, path);
		Point2D port = outPort(c[0]);
		assertEquals("x, " + message, x - port.getX(), path.getArc(0).getTarget().getX(), 1);
		assertEquals("y, " + message, y - port.getY(), path.getArc(0).getTarget().getY(), 1);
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

	@Test
	public void straightConnectionAtEveryScale() throws Exception {
		onEdt(new Task() {
			public void run() throws Exception {
				for (double s : SCALES) {
					JmtCell[] c = sourceAndServer(s);
					listener().setConnectState();
					event(MouseEvent.MOUSE_PRESSED, centre(c[0]));
					event(MouseEvent.MOUSE_DRAGGED, centre(c[1]));
					event(MouseEvent.MOUSE_RELEASED, centre(c[1]));
					assertTrue("scale " + s, m.getModel().areConnected(key(c[0]), key(c[1])));
				}
			}
		});
	}

	@Test
	public void curvedConnectionStoresTheSameShapeAtEveryScale() throws Exception {
		onEdt(new Task() {
			public void run() throws Exception {
				for (double s : SCALES) {
					JmtCell[] c = sourceAndServer(s);
					drawCurve(c, null);
					assertCurveThrough(c, 250, 300, "scale " + s);
				}
			}
		});
	}

	@Test
	public void zoomBetweenCurveClicksKeepsTheShape() throws Exception {
		onEdt(new Task() {
			public void run() throws Exception {
				JmtCell[] c = sourceAndServer(1);
				drawCurve(c, 2.0);
				assertCurveThrough(c, 250, 300, "zoomed mid-curve");
			}
		});
	}

	@Test
	public void draggingACurvePointAtEveryScale() throws Exception {
		onEdt(new Task() {
			public void run() throws Exception {
				for (double s : SCALES) {
					JmtCell[] c = sourceAndServer(1);
					drawCurve(c, null);
					m.getGraph().setScale(s);
					JmtEdge edge = null;
					for (Object root : m.getGraph().getRoots()) {
						if (root instanceof JmtEdge) {
							edge = (JmtEdge) root;
						}
					}
					listener().setBezierEdgeModificationState(edge);
					((BezierEdgeModificationState) listener().getCurrentState()).setState("SELECT");
					listener().mouseMoved(at(MouseEvent.MOUSE_MOVED, 250, 300));
					event(MouseEvent.MOUSE_PRESSED, new Point(250, 300));
					event(MouseEvent.MOUSE_DRAGGED, new Point(250, 350));
					event(MouseEvent.MOUSE_RELEASED, new Point(250, 350));
					assertCurveThrough(c, 250, 350, "scale " + s);
				}
			}
		});
	}

	private void wheel(int modifiers) {
		m.getGraph().dispatchEvent(new MouseWheelEvent(m.getGraph(), MouseEvent.MOUSE_WHEEL, System.currentTimeMillis(),
				modifiers, 50, 50, 0, false, MouseWheelEvent.WHEEL_UNIT_SCROLL, 3, 1));
	}

	/** A model larger than the window, laid out so the scroll pane can scroll. */
	private javax.swing.JViewport largeModel() {
		newModel(1);
		m.InsertCell(new Point(100, 100), m.getCellFactory().createCell("ServerCell"));
		m.InsertCell(new Point(3000, 2000), m.getCellFactory().createCell("ServerCell"));
		window.validate();
		return window.getScroll().getViewport();
	}

	@Test
	public void fitOnAnEmptyModelStaysAt100() throws Exception {
		onEdt(new Task() {
			public void run() {
				newModel(1);
				m.zoomToFit();
				assertEquals(1.0, m.getGraph().getScale(), 1e-9);
			}
		});
	}

	@Test
	public void fitShowsTheWholeModel() throws Exception {
		onEdt(new Task() {
			public void run() {
				javax.swing.JViewport viewport = largeModel();
				m.zoomToFit();
				window.validate();
				Rectangle2D onScreen = m.getGraph().toScreen((Rectangle2D) m.getGraph()
						.getCellBounds(m.getGraph().getRoots()).clone());
				assertTrue(m.getGraph().getScale() < 1);
				assertTrue(viewport.getViewRect() + " " + onScreen, viewport.getViewRect().contains(onScreen));
			}
		});
	}

	@Test
	public void newModelStartsAt100() throws Exception {
		onEdt(new Task() {
			public void run() {
				newModel(1);
				m.setZoom(2, null);
				assertEquals(2.0, m.getGraph().getScale(), 1e-9);
				m.getModel().resetSaveState();
				m.newModel();
				assertEquals(1.0, m.getGraph().getScale(), 1e-9);
			}
		});
	}

	@Test
	public void ctrlWheelZooms() throws Exception {
		onEdt(new Task() {
			public void run() {
				largeModel();
				wheel(InputEvent.CTRL_DOWN_MASK);
				assertEquals(1 / 1.25, m.getGraph().getScale(), 1e-9);
			}
		});
	}

	@Test
	public void wheelWithoutModifierScrolls() throws Exception {
		onEdt(new Task() {
			public void run() {
				javax.swing.JViewport viewport = largeModel();
				int before = viewport.getViewPosition().y;
				wheel(0);
				assertTrue(viewport.getViewPosition().y > before);
				assertEquals(1.0, m.getGraph().getScale(), 1e-9);
			}
		});
	}

	@Test
	public void wheelIsIgnoredWhileAButtonIsDown() throws Exception {
		onEdt(new Task() {
			public void run() {
				largeModel();
				wheel(InputEvent.CTRL_DOWN_MASK | InputEvent.BUTTON1_DOWN_MASK);
				assertEquals(1.0, m.getGraph().getScale(), 1e-9);
			}
		});
	}

	private javax.swing.JMenu viewMenu() {
		javax.swing.JMenuBar bar = window.getJMenuBar();
		for (int i = 0; i < bar.getMenuCount(); i++) {
			if ("View".equals(bar.getMenu(i).getText())) {
				return bar.getMenu(i);
			}
		}
		throw new AssertionError("no View menu");
	}

	private javax.swing.JMenuItem viewItem(String text) {
		for (java.awt.Component c : viewMenu().getMenuComponents()) {
			if (c instanceof javax.swing.JMenuItem && text.equals(((javax.swing.JMenuItem) c).getText())) {
				return (javax.swing.JMenuItem) c;
			}
		}
		throw new AssertionError("no item " + text);
	}

	private static java.awt.Component named(java.awt.Container root, String name) {
		for (java.awt.Component c : root.getComponents()) {
			if (name.equals(c.getName())) {
				return c;
			}
			if (c instanceof java.awt.Container) {
				java.awt.Component found = named((java.awt.Container) c, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	@Test
	public void zoomControlsFollowTheModel() throws Exception {
		onEdt(new Task() {
			public void run() {
				String[] items = {"Zoom in", "Zoom out", "Reset zoom", "Fit to window"};
				for (String item : items) {
					org.junit.Assert.assertFalse(item, viewItem(item).isEnabled());
				}
				newModel(1);
				for (String item : items) {
					assertTrue(item, viewItem(item).isEnabled());
					org.junit.Assert.assertNotNull(item, viewItem(item).getAccelerator());
				}
				javax.swing.JButton percent = (javax.swing.JButton) named(window.getContentPane(), "zoomPercent");
				assertEquals("100%", percent.getText());
				viewItem("Zoom in").doClick(0);
				assertEquals(1.25, m.getGraph().getScale(), 1e-9);
				assertEquals("125%", percent.getText());
				percent.doClick(0);
				assertEquals("100%", percent.getText());
				m.getModel().resetSaveState();
				m.closeModel();
				org.junit.Assert.assertFalse(percent.isEnabled());
			}
		});
	}

	@Test
	public void zoomIconsExist() {
		for (String icon : new String[] {"ZoomIn", "ZoomOut", "ZoomReset", "ZoomFit", "Minimap"}) {
			org.junit.Assert.assertNotNull(icon, common.JMTImageLoader.getImageLoader().loadIcon(icon));
		}
	}

	@Test
	public void clickSelectsTheStationAtEveryScale() throws Exception {
		onEdt(new Task() {
			public void run() throws Exception {
				for (double s : SCALES) {
					JmtCell[] c = sourceAndServer(s);
					listener().setSelectState();
					m.getGraph().clearSelection();
					click(centre(c[1]));
					org.junit.Assert.assertSame("scale " + s, c[1], m.getGraph().getSelectionCell());
				}
			}
		});
	}

	@Test
	public void curvePointCanBeGrabbedWhenZoomedOut() throws Exception {
		onEdt(new Task() {
			public void run() throws Exception {
				JmtCell[] c = sourceAndServer(1);
				drawCurve(c, null);
				m.getGraph().setScale(0.25);
				JmtEdge edge = null;
				for (Object root : m.getGraph().getRoots()) {
					if (root instanceof JmtEdge) {
						edge = (JmtEdge) root;
					}
				}
				listener().setBezierEdgeModificationState(edge);
				((BezierEdgeModificationState) listener().getCurrentState()).setState("SELECT");
				Point near = new Point(258, 300); // 2 screen pixels from the point
				listener().mouseMoved(at(MouseEvent.MOUSE_MOVED, near.x, near.y));
				event(MouseEvent.MOUSE_PRESSED, near);
				event(MouseEvent.MOUSE_DRAGGED, new Point(near.x, 400));
				event(MouseEvent.MOUSE_RELEASED, new Point(near.x, 400));
				assertTrue("point did not move", ((JSimGraphModel) m.getModel())
						.getConnectionShape(key(c[0]), key(c[1])).getArc(0).getTarget().getY() > 300 - outPort(c[0]).getY() + 50);
			}
		});
	}

	@Test
	public void shiftedPlusZoomsIn() throws Exception {
		onEdt(new Task() {
			public void run() {
				int mask = java.awt.Toolkit.getDefaultToolkit().getMenuShortcutKeyMask();
				javax.swing.KeyStroke plus = javax.swing.KeyStroke.getKeyStroke(java.awt.event.KeyEvent.VK_EQUALS,
						mask | InputEvent.SHIFT_DOWN_MASK);
				org.junit.Assert.assertNotNull(window.getRootPane()
						.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW).get(plus));
			}
		});
	}

	@Test
	public void draggingAStationMovesItByTheSameDistanceAtEveryScale() throws Exception {
		onEdt(new Task() {
			public void run() throws Exception {
				for (double s : new double[] {1.0, 0.5, 2.0}) {
					JmtCell[] c = sourceAndServer(s);
					window.validate();
					listener().setSelectState();
					m.getGraph().clearSelection();
					Point2D from = centre(c[1]);
					double x = GraphConstants.getBounds(c[1].getAttributes()).getX();
					listener().mouseMoved(at(MouseEvent.MOUSE_MOVED, from.getX(), from.getY()));
					event(MouseEvent.MOUSE_PRESSED, from);
					for (int step = 20; step <= 100; step += 20) {
						event(MouseEvent.MOUSE_DRAGGED, new Point2D.Double(from.getX() + step, from.getY()));
					}
					event(MouseEvent.MOUSE_RELEASED, new Point2D.Double(from.getX() + 100, from.getY()));
					assertEquals("scale " + s, x + 100, GraphConstants.getBounds(c[1].getAttributes()).getX(), 3);
				}
			}
		});
	}
}
