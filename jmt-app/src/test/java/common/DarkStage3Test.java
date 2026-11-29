package common;

import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import common.startScreen.GraphStartScreen;
import jmt.framework.gui.components.Theme;
import jmt.jmch.wizard.MainWizard;
import jwat.MainJwatWizard;
import jwat.trafficAnalysis.utils.NewPlot;

/** Start screen, JWAT and JMCH in the dark theme. */
public class DarkStage3Test {

	private boolean selected;

	@Before
	public void dark() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		Class.forName("jmt.framework.gui.components.JMTFrame");
		selected = Theme.isDarkSelected();
		Theme.setDarkSelected(true);
		edt(() -> {
			Theme.apply();
			return null;
		});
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
	public void startScreenHasNoBlackInkOnDark() throws Exception {
		GraphStartScreen screen = edt(() -> {
			GraphStartScreen window = new GraphStartScreen();
			window.pack();
			window.setVisible(true);
			return window;
		});
		assertNoBlackInk(screen);
	}

	@Test
	public void startScreenButtonsStayReadableUnderTheMouse() throws Exception {
		GraphStartScreen screen = edt(() -> new GraphStartScreen());
		int hovered = edt(() -> {
			int count = 0;
			for (JButton button : find(screen.getRootPane(), JButton.class)) {
				String text = button.getText();
				if (text != null && text.contains("Introduction")) {
					button.dispatchEvent(new MouseEvent(button, MouseEvent.MOUSE_ENTERED, 0, 0, 1, 1, 0, false));
					assertTrue("hover colour " + button.getBackground(), contrast(button.getForeground(), button.getBackground()) >= 3);
					count++;
				}
			}
			return count;
		});
		assertTrue(hovered > 0);
	}

	@Test
	public void jwatDiagramHasNoBlackInkOnDark() throws Exception {
		assertNoBlackInk(edt(() -> {
			MainJwatWizard window = new MainJwatWizard();
			window.setVisible(true);
			return window;
		}));
	}

	@Test
	public void jmchDiagramHasNoBlackInkOnDark() throws Exception {
		assertNoBlackInk(edt(() -> {
			MainWizard window = new MainWizard();
			window.setVisible(true);
			return window;
		}));
	}

	@Test
	public void jmchMarkovChainHasNoBlackInkOnDark() throws Exception {
		MainWizard window = edt(() -> {
			MainWizard wizard = new MainWizard();
			wizard.setVisible(true);
			wizard.setMMQueuesPanelEnv("mm1");
			return wizard;
		});
		assertNoBlackInk(window);
	}

	@Test
	public void jmchValueDialogFieldsKeepContrast() throws Exception {
		edt(() -> {
			jmt.jmarkov.CustomDialog dialog = new jmt.jmarkov.CustomDialog(new JFrame());
			for (JTextField field : find(dialog.getContentPane(), JTextField.class)) {
				assertTrue("field " + field.getBackground(), contrast(field.getForeground(), field.getBackground()) >= 3);
			}
			return null;
		});
	}

	@Test
	public void trafficChartLabelsHaveALightBackground() throws Exception {
		assertTrue(luminance(edt(() -> new NewPlot()).getBackground()) > 0.8);
	}

	/** Counts black pixels that sit directly on the window's dark background, toolbar and menu excluded. */
	private static void assertNoBlackInk(JFrame window) throws Exception {
		Thread.sleep(1500);
		int ink = edt(() -> {
			Container content = window.getContentPane();
			BufferedImage image = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.setBackground(UIManager.getColor("Panel.background"));
			content.paint(g);
			g.dispose();
			Color back = UIManager.getColor("Panel.background");
			int count = 0;
			// toolbars hold pictures with their own black outlines
			for (int x = 3; x < image.getWidth() - 3; x++) {
				for (int y = 80; y < image.getHeight() - 3; y++) {
					// background on two opposite sides: a stroke on the window, not the outline of a light box
					if (luminance(new Color(image.getRGB(x, y))) < 0.008
							&& (near(image.getRGB(x - 3, y), back) && near(image.getRGB(x + 3, y), back)
									|| near(image.getRGB(x, y - 3), back) && near(image.getRGB(x, y + 3), back))) {
						count++;
					}
				}
			}
			return count;
		});
		assertTrue(ink + " black pixels on the dark background", ink < 40);
	}

	private static boolean near(int rgb, Color color) {
		Color other = new Color(rgb);
		return Math.abs(other.getRed() - color.getRed()) < 4 && Math.abs(other.getGreen() - color.getGreen()) < 4
				&& Math.abs(other.getBlue() - color.getBlue()) < 4;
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
