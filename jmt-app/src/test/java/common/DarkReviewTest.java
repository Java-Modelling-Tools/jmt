package common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import jmt.framework.gui.components.Theme;
import jmt.framework.gui.graph.WhatIfPlot;
import jmt.jmarkov.Graphics.QueueDrawer;
import jmt.jmarkov.Queues.MM1Logic;
import jmva.JMVAWizard;
import jwat.MainJwatWizard;

/** What the final review of the themes found. */
public class DarkReviewTest {

	private boolean selected;

	@Before
	public void dark() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		Class.forName("jmt.framework.gui.components.JMTFrame");
		selected = Theme.isDarkSelected();
		theme(true);
	}

	@After
	public void restore() throws Exception {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		edt(() -> {
			for (Window window : Window.getWindows()) {
				window.dispose();
			}
			return null;
		});
		Theme.setDarkSelected(selected);
	}

	@Test
	public void whatIfChartSavedWithItsLegendIsLight() throws Exception {
		JMVAWizard wizard = edt(
				() -> new JMVAWizard(new File("../examples/jmva/2cl_3stat_whatif_popmix.jmva").getAbsolutePath()));
		SwingUtilities.invokeLater(() -> {
			try {
				java.lang.reflect.Method finish = JMVAWizard.class.getDeclaredMethod("finish");
				finish.setAccessible(true);
				finish.invoke(wizard);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		List<WhatIfPlot> plots = new ArrayList<WhatIfPlot>();
		for (int i = 0; i < 60 && plots.isEmpty(); i++) {
			Thread.sleep(500);
			for (Window window : Window.getWindows()) {
				if (window != wizard && window.isShowing()) {
					plots.addAll(find(window, WhatIfPlot.class));
				}
			}
		}
		Thread.sleep(500);
		edt(() -> {
			double[] exported = new double[1];
			Component[] panel = new Component[1];
			plots.get(0).exportWithLegend(legend -> {
				panel[0] = legend;
				exported[0] = darkShare(legend);
			});
			assertTrue("dark share of the saved image " + exported[0], exported[0] < 0.1);
			assertTrue("the window must be dark again", darkShare(panel[0]) > 0.3);
			return null;
		});
	}

	/** A fixed blue cannot be read on the dark window; Theme.blue() can. */
	@Test
	public void noGuiTextIsFixedBlue() throws Exception {
		List<String> found = new ArrayList<String>();
		for (File module : new File("..").listFiles()) {
			// the engine has no access to the theme
			if (module.getName().startsWith("jmt-") && !module.getName().equals("jmt-engine")) {
				scan(new File(module, "src/main/java"), found);
			}
		}
		assertEquals("[]", found.toString());
	}

	private static void scan(File file, List<String> found) throws Exception {
		if (file.isDirectory()) {
			for (File child : file.listFiles()) {
				scan(child, found);
			}
		} else if (file.getName().endsWith(".java")) {
			String source = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
			if (source.matches("(?is).*color=\\\\?\"?(#0000ff|blue).*")) {
				found.add(file.getName());
			}
		}
	}

	@Test
	public void jwatRedButtonsKeepContrast() throws Exception {
		int checked = edt(() -> {
			int count = 0;
			for (String environment : new String[] { "wl-demo", "wl-load", "fit-demo", "fit-load", "traffic" }) {
				MainJwatWizard wizard = new MainJwatWizard();
				if (environment.startsWith("wl")) {
					wizard.setWorkloadEnv(environment.substring(3));
				} else if (environment.startsWith("fit")) {
					wizard.setFittingEnv(environment.substring(4));
				} else {
					wizard.setTrafficEnv();
				}
				for (JButton button : find(wizard, JButton.class)) {
					if (Color.RED.equals(button.getBackground())) {
						assertTrue(environment + " " + button.getForeground(),
								contrast(button.getForeground(), button.getBackground()) >= 3);
						count++;
					}
				}
				wizard.dispose();
			}
			return count;
		});
		assertTrue("buttons found: " + checked, checked >= 5);
	}

	@Test
	public void queueTextFollowsTheChosenColourInLight() throws Exception {
		theme(false);
		int green = edt(() -> {
			QueueDrawer drawer = new QueueDrawer(new MM1Logic(0.5, 1));
			drawer.setColors(Color.WHITE, new Color(0, 128, 0), Color.RED, false);
			drawer.setSize(new Dimension(700, 200));
			BufferedImage image = new BufferedImage(700, 200, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			drawer.paint(g);
			g.dispose();
			int count = 0;
			// the line of text at the bottom
			for (int x = 0; x < 700; x++) {
				for (int y = 175; y < 200; y++) {
					Color pixel = new Color(image.getRGB(x, y));
					if (pixel.getGreen() > 60 && pixel.getRed() < 40 && pixel.getBlue() < 40) {
						count++;
					}
				}
			}
			return count;
		});
		assertTrue("green pixels " + green, green > 20);
	}

	private static void theme(boolean dark) throws Exception {
		Theme.setDarkSelected(dark);
		edt(() -> {
			Theme.apply();
			return null;
		});
	}

	private static double darkShare(Component component) {
		BufferedImage image = new BufferedImage(component.getWidth(), component.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		component.paint(g);
		g.dispose();
		int count = 0;
		for (int x = 0; x < image.getWidth(); x++) {
			for (int y = 0; y < image.getHeight(); y++) {
				if (luminance(new Color(image.getRGB(x, y))) < 0.12) {
					Color pixel = new Color(image.getRGB(x, y));
					// dark greys of the theme, not the black ink or the colour swatches of a light picture
					if (pixel.getRed() > 30 && Math.abs(pixel.getRed() - pixel.getBlue()) < 20) {
						count++;
					}
				}
			}
		}
		return count / (double) (image.getWidth() * image.getHeight());
	}

	private static <T> List<T> find(Component root, Class<T> type) {
		List<T> found = new ArrayList<T>();
		if (type.isInstance(root)) {
			found.add(type.cast(root));
		}
		if (root instanceof Container) {
			for (Component child : ((Container) root).getComponents()) {
				found.addAll(find(child, type));
			}
		}
		return found;
	}

	private static double contrast(Color a, Color b) {
		double x = luminance(a), y = luminance(b);
		return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
	}

	private static double luminance(Color c) {
		float[] rgb = c.getRGBColorComponents(null);
		double[] weight = { 0.2126, 0.7152, 0.0722 };
		double sum = 0;
		for (int i = 0; i < 3; i++) {
			sum += weight[i] * (rgb[i] <= 0.03928 ? rgb[i] / 12.92 : Math.pow((rgb[i] + 0.055) / 1.055, 2.4));
		}
		return sum;
	}

	private static <T> T edt(Callable<T> job) throws Exception {
		Object[] result = new Object[2];
		SwingUtilities.invokeAndWait(() -> {
			try {
				result[0] = job.call();
			} catch (Throwable e) {
				result[1] = e;
			}
		});
		if (result[1] instanceof Error) {
			throw (Error) result[1];
		}
		if (result[1] != null) {
			throw (Exception) result[1];
		}
		@SuppressWarnings("unchecked")
		T value = (T) result[0];
		return value;
	}
}
