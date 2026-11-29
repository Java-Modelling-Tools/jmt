package jsimgraph.mainGui;

import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;

import javax.swing.JViewport;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.jgraph.JGraph;
import org.junit.Assume;
import org.junit.Test;

import common.Defaults;
import jsimgraph.controller.Mediator;

public class DarkColoursTest {

	private static final String LIGHT = "com.formdev.flatlaf.FlatLightLaf";
	private static final String DARK = "com.formdev.flatlaf.FlatDarkLaf";

	private interface Body {
		void run(boolean dark) throws Exception;
	}

	private static void inBothThemes(final Body body) throws Exception {
		LookAndFeel previous = UIManager.getLookAndFeel();
		try {
			for (final String theme : new String[] { LIGHT, DARK }) {
				UIManager.setLookAndFeel(theme);
				SwingUtilities.invokeAndWait(new Runnable() {
					public void run() {
						try {
							body.run(DARK.equals(theme));
						} catch (Exception e) {
							throw new RuntimeException(e);
						}
					}
				});
			}
		} finally {
			UIManager.setLookAndFeel(previous);
		}
	}

	private static double luminance(Color c) {
		return 0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue();
	}

	@Test
	public void minimapBackgroundFollowsTheme() throws Exception {
		inBothThemes(new Body() {
			public void run(boolean dark) {
				JViewport viewport = new JViewport();
				JGraph graph = new JGraph();
				viewport.setView(graph);
				Minimap map = new Minimap(graph, viewport);
				map.setSize(200, 150);
				BufferedImage image = new BufferedImage(200, 150, BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				map.paint(g);
				g.dispose();
				double l = luminance(new Color(image.getRGB(3, 3)));
				assertTrue((dark ? "dark " : "light ") + l, dark ? l < 96 : l > 192);
			}
		});
	}

	@Test
	public void canvasInkContrastsWithPaperAlsoAfterTogglingTheGrid() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		final String templates = Defaults.get("showDefaultTemplates");
		Defaults.set("showDefaultTemplates", "false");
		try {
			inBothThemes(new Body() {
				public void run(boolean dark) throws Exception {
					JSIMGraphMain window = new JSIMGraphMain();
					Field f = JSIMGraphMain.class.getDeclaredField("mediator");
					f.setAccessible(true);
					Mediator m = (Mediator) f.get(window);
					m.newModel();
					Field start = Mediator.class.getDeclaredField("graph");
					start.setAccessible(true);
					JGraph fresh = (JGraph) start.get(m);
					if (dark) {
						assertTrue("initial grid", luminance(fresh.getGridColor()) > luminance(fresh.getBackground()) + 20);
					} else {
						// today's pale dots, not the look and feel's saturated blue
						org.junit.Assert.assertEquals(new Color(195, 212, 232).getRGB(), fresh.getGridColor().getRGB());
					}
					assertTrue("guide lines", Math.abs(luminance(m.getGraphForeground()) - luminance(m.getGraphBackground())) > 100);
					for (int toggle = 1; toggle <= 2; toggle++) {
						m.toggleGrid();
						Field gf = Mediator.class.getDeclaredField("graph");
						gf.setAccessible(true);
						JGraph graph = (JGraph) gf.get(m);
						double ink = luminance(graph.getGridColor());
						double paper = luminance(graph.getBackground());
						assertTrue((dark ? "dark" : "light") + " toggle " + toggle + ": grid " + ink + " on " + paper,
								dark ? ink > paper + 20 : ink < paper - 20);
					}
					window.dispose();
				}
			});
		} finally {
			Defaults.set("showDefaultTemplates", templates);
			Defaults.save();
		}
	}
}
