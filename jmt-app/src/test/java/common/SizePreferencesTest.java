package common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;

import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import common.startScreen.GraphStartScreen;
import jmt.framework.gui.components.Theme;

/** Interface size and font size on the start screen. */
public class SizePreferencesTest {

	private String scale;
	private String font;
	private String message;
	private Timer closer;
	private GraphStartScreen screen;

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		scale = Defaults.get(Theme.SCALE_PREFERENCE);
		font = Defaults.get(Theme.FONT_PREFERENCE);
		// reads and dismisses the modal message that follows a choice
		closer = new Timer(50, new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				for (Window window : Window.getWindows()) {
					if (window instanceof JDialog && window.isShowing()) {
						message = String.valueOf(find(window, JOptionPane.class, null).getMessage());
						window.dispose();
					}
				}
			}
		});
		closer.start();
	}

	@After
	public void restore() throws Exception {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		closer.stop();
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				if (screen != null) {
					screen.dispose();
				}
			}
		});
		Theme.setInterfaceScale(scale);
		Theme.setFontSize(Integer.parseInt(font));
	}

	@Test
	public void showsTheSavedValues() throws Exception {
		Defaults.set(Theme.SCALE_PREFERENCE, "2");
		Defaults.set(Theme.FONT_PREFERENCE, "16");
		open();
		assertEquals("200%", combo(Theme.SCALE_PREFERENCE).getSelectedItem());
		assertEquals("16", combo(Theme.FONT_PREFERENCE).getSelectedItem());
		Defaults.set(Theme.SCALE_PREFERENCE, "huge");
		open();
		assertEquals("Default", combo(Theme.SCALE_PREFERENCE).getSelectedItem());
	}

	@Test
	public void savesAChoiceAndSaysWhereToUndoIt() throws Exception {
		Defaults.set(Theme.SCALE_PREFERENCE, "default");
		Defaults.set(Theme.FONT_PREFERENCE, "12");
		open();
		select(Theme.SCALE_PREFERENCE, "300%");
		assertEquals("3", Theme.interfaceScale());
		assertTrue(message, message.contains(Theme.RESTART_MESSAGE));
		String file = new File(Defaults.getWorkingPath(), "defaults.conf").getAbsolutePath();
		assertTrue(message, message.contains(file));
		// JMT rewrites the file as it runs, so an edit made while it is open can be lost
		assertTrue(message, message.contains("close JMT"));
		message = null;
		select(Theme.FONT_PREFERENCE, "14");
		assertEquals(14, Theme.fontSize());
		assertEquals(Theme.RESTART_MESSAGE, message);
		message = null;
		select(Theme.FONT_PREFERENCE, "14");
		assertEquals("the same choice again says nothing", null, message);
	}

	/** The logo layer lies over the whole window; where it covers the row it has to be see-through. */
	@Test
	public void nothingPaintsOverThePreferencesRow() throws Exception {
		Defaults.set(Theme.FONT_PREFERENCE, "16");
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				Theme.apply();
			}
		});
		open();
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				screen.setVisible(true);
				screen.validate();
				Component row = combo(Theme.FONT_PREFERENCE).getParent();
				Rectangle area = SwingUtilities.convertRectangle(row.getParent(), row.getBounds(), screen.getGlassPane());
				assertSeeThrough((Container) screen.getGlassPane(), area);
			}
		});
		Defaults.set(Theme.FONT_PREFERENCE, font);
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				Theme.apply();
			}
		});
	}

	private void assertSeeThrough(Container container, Rectangle area) {
		for (Component child : container.getComponents()) {
			if (child instanceof JPanel) {
				Rectangle bounds = SwingUtilities.convertRectangle(container, child.getBounds(), screen.getGlassPane());
				assertTrue("an opaque panel covers the row: " + bounds, !child.isOpaque() || !bounds.intersects(area));
				assertSeeThrough((Container) child, area);
			}
		}
	}

	@Test
	public void warnsWhenTheSizeIsLargerThanTheScreen() {
		assertTrue(GraphStartScreen.fits(2, new java.awt.Dimension(3840, 2160)));
		assertTrue(!GraphStartScreen.fits(2, new java.awt.Dimension(1920, 1080)));
		assertTrue(GraphStartScreen.fits(1, new java.awt.Dimension(1280, 800)));
	}

	@Test
	public void aCommandLineScaleIsShownAndLocked() throws Exception {
		String before = System.getProperty("sun.java2d.uiScale");
		System.setProperty("sun.java2d.uiScale", "3");
		try {
			open();
			assertTrue(!combo(Theme.SCALE_PREFERENCE).isEnabled());
			assertTrue(combo(Theme.SCALE_PREFERENCE).getToolTipText().contains("command line"));
		} finally {
			if (before == null) {
				System.clearProperty("sun.java2d.uiScale");
			} else {
				System.setProperty("sun.java2d.uiScale", before);
			}
		}
	}

	private void open() throws Exception {
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				if (screen != null) {
					screen.dispose();
				}
				screen = new GraphStartScreen();
			}
		});
	}

	private void select(final String name, final String item) throws Exception {
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				combo(name).setSelectedItem(item);
			}
		});
	}

	private JComboBox<?> combo(String name) {
		JComboBox<?> combo = find(screen, JComboBox.class, name);
		assertNotNull("no choice named " + name, combo);
		return combo;
	}

	private static <T> T find(Component component, Class<T> type, String name) {
		if (type.isInstance(component) && (name == null || name.equals(component.getName()))) {
			return type.cast(component);
		}
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				T found = find(child, type, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
