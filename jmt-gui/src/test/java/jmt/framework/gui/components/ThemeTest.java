package jmt.framework.gui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.io.File;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;

import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import common.Defaults;

public class ThemeTest {

	private String saved;
	private LookAndFeel previous;
	private String savedScale;
	private String savedFont;
	private String savedProperty;

	@Before
	public void remember() {
		saved = Defaults.get(Theme.PREFERENCE);
		previous = UIManager.getLookAndFeel();
		savedScale = Defaults.get(Theme.SCALE_PREFERENCE);
		savedFont = Defaults.get(Theme.FONT_PREFERENCE);
		savedProperty = System.getProperty("sun.java2d.uiScale");
		Defaults.set(Theme.SCALE_PREFERENCE, "default");
		Defaults.set(Theme.FONT_PREFERENCE, "12");
		System.clearProperty("sun.java2d.uiScale");
	}

	@After
	public void restore() throws Exception {
		Defaults.set(Theme.PREFERENCE, saved == null ? "false" : saved);
		Defaults.set(Theme.SCALE_PREFERENCE, savedScale);
		Defaults.set(Theme.FONT_PREFERENCE, savedFont);
		Defaults.save();
		if (savedProperty == null) {
			System.clearProperty("sun.java2d.uiScale");
		} else {
			System.setProperty("sun.java2d.uiScale", savedProperty);
		}
		UIManager.put("Table.rowHeight", null);
		UIManager.setLookAndFeel(previous);
	}

	private static void select(String value) {
		Defaults.set(Theme.PREFERENCE, value);
	}

	private static String laf() {
		return UIManager.getLookAndFeel().getClass().getName();
	}

	@Test
	public void appliesLightWhenNotSelected() {
		select("false");
		Theme.apply();
		assertEquals("com.formdev.flatlaf.FlatLightLaf", laf());
		assertFalse(Theme.isDark());
	}

	@Test
	public void appliesDarkWhenSelected() {
		select("true");
		Theme.apply();
		assertEquals("com.formdev.flatlaf.FlatDarkLaf", laf());
		assertTrue(Theme.isDark());
	}

	@Test
	public void garbageValueMeansLight() {
		select("yes please");
		Theme.apply();
		assertEquals("com.formdev.flatlaf.FlatLightLaf", laf());
		assertFalse(Theme.isDark());
	}

	/** JMT lays its screens out for 12-point text; FlatLaf's own default is larger and cuts labels off. */
	@Test
	public void keepsTheTwelvePointFont() {
		for (String value : new String[] { "false", "true" }) {
			select(value);
			Theme.apply();
			assertEquals(12, UIManager.getFont("Label.font").getSize());
			assertEquals(12, UIManager.getFont("TableHeader.font").getSize());
		}
	}

	/** Several JMT dialogs give their buttons a fixed width of 80, for example Continue in the problems window. */
	@Test
	public void continueFitsAnEightyPixelButton() {
		select("false");
		Theme.apply();
		javax.swing.JButton button = new javax.swing.JButton("Continue");
		int text = button.getFontMetrics(button.getFont()).stringWidth("Continue");
		int room = 80 - button.getInsets().left - button.getInsets().right;
		assertTrue(text + " does not fit in " + room, text <= room);
	}

	@Test
	public void tabsHaveSolidSeparators() {
		for (String value : new String[] { "false", "true" }) {
			select(value);
			Theme.apply();
			assertTrue(UIManager.getBoolean("TabbedPane.showTabSeparators"));
			assertTrue(UIManager.getBoolean("TabbedPane.tabSeparatorsFullHeight"));
			assertEquals(new Color(value.equals("true") ? 0x7A7A7A : 0x9A9A9A),
					UIManager.getColor("TabbedPane.contentAreaColor"));
		}
	}

	@Test
	public void unloadableThemeFallsBack() {
		assertFalse(Theme.install("no.such.LookAndFeel"));
		assertEquals(UIManager.getSystemLookAndFeelClassName(), laf());
	}

	@Test
	public void choiceIsSavedWithoutRestyling() {
		select("false");
		Theme.apply();
		String before = laf();
		Theme.setDarkSelected(true);
		Defaults.reload();
		assertTrue(Theme.isDarkSelected());
		assertEquals(before, laf());
	}

	/** Stands for a JMT that was put together without the FlatLaf library. */
	@Test
	public void startsWithoutTheFlatLafClasses() throws Exception {
		List<URL> urls = new ArrayList<URL>();
		for (String entry : System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"))
				.split(File.pathSeparator)) {
			if (!entry.contains("flatlaf")) {
				urls.add(new File(entry).toURI().toURL());
			}
		}
		try (URLClassLoader bare = new URLClassLoader(urls.toArray(new URL[0]), ClassLoader.getSystemClassLoader().getParent())) {
			// UIManager looks the look and feel up through the thread's loader
			ClassLoader previousLoader = Thread.currentThread().getContextClassLoader();
			Thread.currentThread().setContextClassLoader(bare);
			try {
				UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
				Class<?> theme = bare.loadClass(Theme.class.getName());
				theme.getMethod("apply").invoke(null);
				assertEquals(Boolean.FALSE, theme.getMethod("isDark").invoke(null));
				assertEquals(UIManager.getSystemLookAndFeelClassName(), laf());
			} finally {
				Thread.currentThread().setContextClassLoader(previousLoader);
			}
		}
	}

	@Test
	public void noticeRedReadsOnTheBackground() {
		for (String value : new String[] { "false", "true" }) {
			select(value);
			Theme.apply();
			double ratio = contrast(Theme.red(), UIManager.getColor("Panel.background"));
			assertTrue(value + " " + ratio, ratio >= (value.equals("true") ? 4.5 : 3.0));
		}
	}

	@Test
	public void disabledTitleIsDimmerThanTheEnabledOne() {
		for (String value : new String[] { "false", "true" }) {
			select(value);
			Theme.apply();
			Color background = UIManager.getColor("Panel.background");
			assertTrue(value, contrast(Theme.disabledTitle(), background)
					< contrast(UIManager.getColor("TitledBorder.titleColor"), background));
		}
	}

	@Test
	public void badSizesMeanDefault() {
		for (String value : new String[] { "200", "2.0", "", "big" }) {
			Defaults.set(Theme.SCALE_PREFERENCE, value);
			assertEquals(value, "default", Theme.interfaceScale());
		}
		Defaults.set(Theme.SCALE_PREFERENCE, " 2 ");
		assertEquals("2", Theme.interfaceScale());
		for (String value : new String[] { "13", "", "big" }) {
			Defaults.set(Theme.FONT_PREFERENCE, value);
			assertEquals(value, 12, Theme.fontSize());
		}
		Defaults.set(Theme.FONT_PREFERENCE, " 16 ");
		assertEquals(16, Theme.fontSize());
	}

	@Test
	public void scaleIsPassedToJava() {
		Theme.apply();
		assertEquals(null, System.getProperty("sun.java2d.uiScale"));
		Defaults.set(Theme.SCALE_PREFERENCE, "2");
		Theme.apply();
		assertEquals("2", System.getProperty("sun.java2d.uiScale"));
	}

	@Test
	public void commandLineScaleWins() {
		System.setProperty("sun.java2d.uiScale", "3");
		Defaults.set(Theme.SCALE_PREFERENCE, "2");
		Theme.apply();
		assertEquals("3", System.getProperty("sun.java2d.uiScale"));
	}

	@Test
	public void fontSizeReachesControlsAndRows() {
		Defaults.set(Theme.FONT_PREFERENCE, "16");
		Theme.apply();
		assertEquals(16, UIManager.getFont("Label.font").getSize());
		assertEquals(27, UIManager.getInt("Table.rowHeight"));
		Defaults.set(Theme.FONT_PREFERENCE, "12");
		Theme.apply();
		assertEquals(12, UIManager.getFont("Label.font").getSize());
		assertEquals(20, UIManager.getInt("Table.rowHeight"));
	}

	@Test
	public void fontSizeSurvivesALightExport() {
		select("true");
		Defaults.set(Theme.FONT_PREFERENCE, "16");
		Theme.apply();
		final int[] inside = new int[1];
		Theme.runLight(new javax.swing.JLabel(), new Runnable() {
			public void run() {
				inside[0] = UIManager.getFont("Label.font").getSize();
			}
		});
		assertEquals(16, inside[0]);
		assertEquals(16, UIManager.getFont("Label.font").getSize());
	}

	/** WCAG contrast ratio. */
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

	@Test
	public void resettingTheDefaultsKeepsTheLook() {
		select("true");
		Defaults.set(Theme.SCALE_PREFERENCE, "2");
		Defaults.set(Theme.FONT_PREFERENCE, "16");
		Defaults.set("stationCapacity", "7");
		Defaults.revertToDefaults();
		assertEquals("-1", Defaults.get("stationCapacity"));
		assertTrue(Theme.isDarkSelected());
		assertEquals("2", Theme.interfaceScale());
		assertEquals(16, Theme.fontSize());
		Defaults.reload();
	}

	@Test
	public void knowsAScaleGivenOnTheCommandLine() {
		Theme.apply();
		assertEquals(null, Theme.scaleFromCommandLine());
		Defaults.set(Theme.SCALE_PREFERENCE, "2");
		Theme.apply();
		assertEquals("JMT's own choice is not one", null, Theme.scaleFromCommandLine());
		System.setProperty("sun.java2d.uiScale", "3");
		assertEquals("3", Theme.scaleFromCommandLine());
	}
}
