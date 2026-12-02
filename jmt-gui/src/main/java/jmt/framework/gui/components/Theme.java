/**
 * Copyright (C) 2016, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano

 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.

 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.

 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA
 */
package jmt.framework.gui.components;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;

import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.InsetsUIResource;

import common.Defaults;

/** The one place that chooses JMT's look and feel: FlatLaf, light or dark. */
public final class Theme {

	// by name, so that a JMT without the FlatLaf classes can still fall back
	private static final String LIGHT = "com.formdev.flatlaf.FlatLightLaf";
	private static final String DARK = "com.formdev.flatlaf.FlatDarkLaf";

	public static final String PREFERENCE = "darkTheme";
	public static final String SCALE_PREFERENCE = "interfaceScale";
	public static final String FONT_PREFERENCE = "fontSize";
	public static final String RESTART_MESSAGE = "The change will take effect the next time JMT starts.";

	private static final String SCALE_PROPERTY = "sun.java2d.uiScale";

	/** The scale JMT passed to Java itself, to tell it from one given on the command line. */
	private static String ownScale;

	private Theme() {
	}

	/** Installs the saved choice. */
	public static void apply() {
		// JMT uses no native window decorations, and loading the library warns on JDK 24+
		System.setProperty("flatlaf.useNativeLibrary", "false");
		boolean dark = isDarkSelected();
		// Java reads the scale once, when the display opens; one given on the command line wins
		String scale = interfaceScale();
		if (!"default".equals(scale) && System.getProperty(SCALE_PROPERTY) == null) {
			System.setProperty(SCALE_PROPERTY, scale);
			ownScale = scale;
		}
		int size = fontSize();
		// JMT lays its screens out for this size; FlatLaf's own default is larger and cuts labels off
		UIManager.put("defaultFont", new FontUIResource(Font.DIALOG, Font.PLAIN, size));
		UIManager.put("Table.rowHeight", size == 12 ? null : Math.round(20 * size / 12f));
		// narrower than FlatLaf's, so that the fixed-width buttons of JMT's dialogs still show their text
		UIManager.put("Button.margin", new InsetsUIResource(2, 6, 2, 6));
		if (install(dark ? DARK : LIGHT)) {
			UIManager.put("TabbedPane.showTabSeparators", Boolean.TRUE);
			UIManager.put("TabbedPane.tabSeparatorsFullHeight", Boolean.TRUE);
			UIManager.put("TabbedPane.contentAreaColor", new Color(dark ? 0x7A7A7A : 0x9A9A9A));
			// FlatLaf draws no cell grid and very faint field borders: in JMT's tables and forms
			// it was hard to see where a field starts and ends
			UIManager.put("Table.showHorizontalLines", Boolean.TRUE);
			UIManager.put("Table.showVerticalLines", Boolean.TRUE);
			UIManager.put("Table.gridColor", new Color(dark ? 0x6A6A6A : 0xB0B0B0));
			UIManager.put("Component.borderColor", new Color(dark ? 0x8A8A8A : 0x8C8C8C));
		}
	}

	/** @return true iff the installed look and feel is the dark one */
	public static boolean isDark() {
		return DARK.equals(UIManager.getLookAndFeel().getClass().getName());
	}

	/** Runs a task, such as saving a picture of the component, with the component drawn light. */
	public static void runLight(Component component, Runnable task) {
		if (!isDark()) {
			task.run();
			return;
		}
		LookAndFeel dark = UIManager.getLookAndFeel();
		install(LIGHT);
		SwingUtilities.updateComponentTreeUI(component);
		try {
			task.run();
		} finally {
			try {
				UIManager.setLookAndFeel(dark);
			} catch (UnsupportedLookAndFeelException e) {
				e.printStackTrace();
			}
			SwingUtilities.updateComponentTreeUI(component);
		}
	}

	/** @return blue for notices and guide lines, light enough to read on a dark background */
	public static Color blue() {
		return isDark() ? new Color(0x6CB0FF) : Color.BLUE;
	}

	/** @return red for warnings, light enough to read on a dark background */
	public static Color red() {
		return isDark() ? new Color(0xFF8A80) : Color.RED;
	}

	/** @return the colour written as #RRGGBB, for HTML text */
	public static String hex(Color color) {
		return String.format("#%06X", color.getRGB() & 0xFFFFFF);
	}

	/** @return the colour of the title of a section that is switched off */
	public static Color disabledTitle() {
		return isDark() ? UIManager.getColor("Label.disabledForeground") : Color.LIGHT_GRAY;
	}

	/** @return the saved choice, which may differ from the running look until the next start */
	public static boolean isDarkSelected() {
		return Defaults.getAsBoolean(PREFERENCE);
	}

	public static void setDarkSelected(boolean dark) {
		Defaults.set(PREFERENCE, String.valueOf(dark));
		Defaults.save();
	}

	/** @return the saved whole-window scale, "default", "1", "2" or "3" */
	public static String interfaceScale() {
		return choice(SCALE_PREFERENCE, "default", "1", "2", "3");
	}

	/** @return the saved font size, 10, 12, 14 or 16 */
	public static int fontSize() {
		return Integer.parseInt(choice(FONT_PREFERENCE, "12", "10", "14", "16"));
	}

	/** @return the scale given to Java from outside JMT, which wins over the saved one, or null */
	public static String scaleFromCommandLine() {
		String scale = System.getProperty(SCALE_PROPERTY);
		return scale == null || scale.equals(ownScale) ? null : scale;
	}

	public static void setInterfaceScale(String scale) {
		Defaults.set(SCALE_PREFERENCE, scale);
		Defaults.save();
	}

	public static void setFontSize(int size) {
		Defaults.set(FONT_PREFERENCE, String.valueOf(size));
		Defaults.save();
	}

	/** @return the saved value if it is one of the allowed ones, otherwise the fallback */
	private static String choice(String preference, String fallback, String... others) {
		String value = String.valueOf(Defaults.get(preference)).trim();
		for (String other : others) {
			if (other.equals(value)) {
				return other;
			}
		}
		return fallback;
	}

	/** @return false after falling back to the system look and feel */
	static boolean install(String lookAndFeelClass) {
		try {
			UIManager.setLookAndFeel(lookAndFeelClass);
			return true;
		} catch (Exception | LinkageError e) {
			e.printStackTrace();
		}
		try {
			UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
		} catch (Exception e) {
			e.printStackTrace();
		}
		return false;
	}
}
