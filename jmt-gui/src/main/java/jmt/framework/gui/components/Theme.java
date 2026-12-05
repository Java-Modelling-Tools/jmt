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
import java.util.HashMap;
import java.util.Map;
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
	public static final String RESTART_MESSAGE = "The theme will change the next time JMT starts.";

	private Theme() {
	}

	/** Installs the saved choice. */
	public static void apply() {
		// JMT uses no native window decorations, and loading the library warns on JDK 24+
		System.setProperty("flatlaf.useNativeLibrary", "false");
		boolean dark = isDarkSelected();
		// JMT lays its screens out for this size; FlatLaf's own default is larger and cuts labels off
		UIManager.put("defaultFont", new FontUIResource(Font.DIALOG, Font.PLAIN, 12));
		// narrower than FlatLaf's, so that the fixed-width buttons of JMT's dialogs still show their text
		UIManager.put("Button.margin", new InsetsUIResource(2, 6, 2, 6));
		if (install(dark ? DARK : LIGHT)) {
			UIManager.put("TabbedPane.showTabSeparators", Boolean.TRUE);
			UIManager.put("TabbedPane.tabSeparatorsFullHeight", Boolean.TRUE);
			UIManager.put("TabbedPane.contentAreaColor", new Color(dark ? 0x4C566A : 0x9A9A9A));
		}
	}

	/** The Nord palette (nordtheme.com): blue-grey surfaces with Frost blue accents. */
	private static void useNordPalette(boolean on) {
		Map<String, String> palette = new HashMap<>();
		palette.put("@background", "#2E3440");           // nord0
		palette.put("@foreground", "#D8DEE9");           // nord4
		palette.put("@componentBackground", "#272C36");  // below nord0, for fields, tables and lists
		palette.put("@menuBackground", "#2E3440");
		palette.put("@accentColor", "#88C0D0");          // nord8
		palette.put("@selectionBackground", "#5E81AC");  // nord10
		palette.put("@selectionInactiveBackground", "#434C5E");  // nord2
		palette.put("@selectionForeground", "#ECEFF4");  // nord6
		palette.put("@disabledForeground", "#6B7385");
		palette.put("@buttonBackground", "#3B4252");     // nord1
		palette.put("@borderColor", "#4C566A");          // nord3
		try {
			// by name, like the look and feel, so that JMT still starts without the library
			// the palette is global, so the light look must clear it
			Class.forName("com.formdev.flatlaf.FlatLaf").getMethod("setGlobalExtraDefaults", Map.class).invoke(null, on ? palette : null);
		} catch (Exception | LinkageError e) {
			e.printStackTrace();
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
		return isDark() ? new Color(0x88C0D0) : Color.BLUE;
	}

	/** @return red for warnings, light enough to read on a dark background */
	public static Color red() {
		return isDark() ? new Color(0xE58A92) : Color.RED;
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

	/** @return false after falling back to the system look and feel */
	static boolean install(String lookAndFeelClass) {
		useNordPalette(DARK.equals(lookAndFeelClass));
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
