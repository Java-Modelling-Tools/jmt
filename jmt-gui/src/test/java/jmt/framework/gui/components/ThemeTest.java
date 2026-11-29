package jmt.framework.gui.components;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Color;

import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import common.Defaults;

public class ThemeTest {

	private String saved;
	private LookAndFeel previous;

	@Before
	public void remember() {
		saved = Defaults.get(Theme.PREFERENCE);
		previous = UIManager.getLookAndFeel();
	}

	@After
	public void restore() throws Exception {
		Defaults.set(Theme.PREFERENCE, saved == null ? "false" : saved);
		Defaults.save();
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
}
