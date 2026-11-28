package jsimgraph.mainGui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import jsimgraph.controller.Mediator;

public class MinimapTest {

	@Test
	public void mapFitsTheWorldCentred() {
		AffineTransform t = Minimap.modelToMap(new Rectangle(0, 0, 2000, 1000), new Dimension(200, 150));
		assertEquals(new Point2D.Double(0, 25), t.transform(new Point2D.Double(0, 0), null));
		assertEquals(new Point2D.Double(200, 125), t.transform(new Point2D.Double(2000, 1000), null));
	}

	// --- real canvas; skipped without a display -------------------------------------------------

	private JSIMGraphMain window;
	private Mediator m;

	private interface Body {
		void run() throws Exception;
	}

	private void onCanvas(final Body body) throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		final String templates = common.Defaults.get("showDefaultTemplates");
		common.Defaults.set("showDefaultTemplates", "false");
		final String saved = common.Defaults.get("JSIMShowMinimap");
		try {
			common.Defaults.set("JSIMShowMinimap", "true");
			SwingUtilities.invokeAndWait(new Runnable() {
				public void run() {
					try {
						window = new JSIMGraphMain();
						Field f = JSIMGraphMain.class.getDeclaredField("mediator");
						f.setAccessible(true);
						m = (Mediator) f.get(window);
						m.newModel();
						m.InsertCell(new Point(100, 100), m.getCellFactory().createCell("ServerCell"));
						m.InsertCell(new Point(2000, 1500), m.getCellFactory().createCell("ServerCell"));
						window.validate();
						body.run();
					} catch (Exception e) {
						throw new RuntimeException(e);
					}
				}
			});
		} finally {
			common.Defaults.set("JSIMShowMinimap", saved == null ? "true" : saved);
			common.Defaults.set("showDefaultTemplates", templates);
			common.Defaults.save();
		}
	}

	private static List<Minimap> minimaps(Container root) {
		List<Minimap> found = new ArrayList<Minimap>();
		for (Component c : root.getComponents()) {
			if (c instanceof Minimap) {
				found.add((Minimap) c);
			} else if (c instanceof Container) {
				found.addAll(minimaps((Container) c));
			}
		}
		return found;
	}

	private Minimap minimap() {
		List<Minimap> all = minimaps(window.getContentPane());
		assertEquals(1, all.size());
		return all.get(0);
	}

	@Test
	public void centreOnClickMovesTheViewOnly() throws Exception {
		onCanvas(new Body() {
			public void run() {
				Minimap map = minimap();
				assertEquals(new Dimension(200, 150), map.getSize());
				Point2D target = new Point2D.Double(2040, 1530);
				assertFalse(window.getScroll().getViewport().getViewRect().contains(target));
				Point2D onMap = map.toMap(target);
				map.centerOn(new Point((int) onMap.getX(), (int) onMap.getY()));
				assertTrue(window.getScroll().getViewport().getViewRect().contains(target));
				assertEquals(0, m.getGraph().getSelectionCount());
				assertEquals(2, m.getModel().getStationKeys().size());
				map.paint(new BufferedImage(200, 150, BufferedImage.TYPE_INT_RGB).createGraphics());
			}
		});
	}

	@Test
	public void visibilityIsRemembered() throws Exception {
		onCanvas(new Body() {
			public void run() {
				JMenuBar bar = window.getJMenuBar();
				JMenuItem toggle = null;
				for (int i = 0; i < bar.getMenuCount(); i++) {
					JMenu menu = bar.getMenu(i);
					for (Component c : menu.getMenuComponents()) {
						if (c instanceof JMenuItem && "Show minimap".equals(((JMenuItem) c).getText())) {
							toggle = (JMenuItem) c;
						}
					}
				}
				assertTrue(toggle.isSelected());
				toggle.doClick(0);
				assertFalse(minimap().isVisible());
				assertFalse(toggle.isSelected());
				assertFalse(common.Defaults.getAsBoolean("JSIMShowMinimap"));
				m.getModel().resetSaveState();
				m.newModel();
				assertFalse("stays hidden for the next model", minimap().isVisible());
			}
		});
	}

	@Test
	public void newModelReplacesTheMinimap() throws Exception {
		onCanvas(new Body() {
			public void run() {
				Minimap first = minimap();
				m.getModel().resetSaveState();
				m.newModel();
				assertTrue(first != minimap());
				m.getModel().resetSaveState();
				m.closeModel();
				assertTrue(minimaps(window.getContentPane()).isEmpty());
			}
		});
	}

	/** The station's area on screen, in the coordinates of the scroll pane's parent (shared with the minimap). */
	private Rectangle onScreen(Rectangle model) {
		Rectangle screen = m.getGraph().toScreen((java.awt.geom.Rectangle2D) new Rectangle(model)).getBounds();
		return SwingUtilities.convertRectangle(m.getGraph(), screen, window.getScroll().getParent());
	}

	@Test
	public void fitLeavesNothingUnderTheMinimap() throws Exception {
		onCanvas(new Body() {
			public void run() {
				m.zoomToFit();
				window.validate();
				Rectangle all = m.getGraph().getCellBounds(m.getGraph().getRoots()).getBounds();
				for (Object cell : m.getGraph().getRoots()) {
					Rectangle station = onScreen(m.getGraph().getCellBounds(cell).getBounds());
					assertFalse(station + " under " + minimap().getBounds() + " " + all,
							station.intersects(minimap().getBounds()));
				}
			}
		});
	}

	@Test
	public void bottomRightStationCanBeScrolledOutFromUnderTheMinimap() throws Exception {
		onCanvas(new Body() {
			public void run() {
				m.getModel().resetSaveState();
				m.newModel();
				window.validate();
				Rectangle map = minimap().getBounds();
				m.InsertCell(new Point(map.x + 60, map.y + 40), m.getCellFactory().createCell("ServerCell"));
				window.validate();
				Rectangle station = m.getGraph().getCellBounds(m.getGraph().getRoots()[0]).getBounds();
				assertTrue("precondition: covered", onScreen(station).intersects(minimap().getBounds()));
				javax.swing.JViewport viewport = window.getScroll().getViewport();
				Dimension view = viewport.getViewSize();
				Dimension extent = viewport.getExtentSize();
				viewport.setViewPosition(new Point(view.width - extent.width, view.height - extent.height));
				assertFalse(onScreen(station) + " under " + minimap().getBounds(),
						onScreen(station).intersects(minimap().getBounds()));
			}
		});
	}
}
