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
import java.awt.Font;

import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;
import javax.swing.plaf.InsetsUIResource;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import common.Defaults;

/** The one place that chooses JMT's look and feel: FlatLaf, light or dark. */
public final class Theme {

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
		if (install(dark ? FlatDarkLaf.class.getName() : FlatLightLaf.class.getName())) {
			UIManager.put("TabbedPane.showTabSeparators", Boolean.TRUE);
			UIManager.put("TabbedPane.tabSeparatorsFullHeight", Boolean.TRUE);
			UIManager.put("TabbedPane.contentAreaColor", new Color(dark ? 0x7A7A7A : 0x9A9A9A));
		}
	}

	/** @return true iff the installed look and feel is the dark one */
	public static boolean isDark() {
		return UIManager.getLookAndFeel() instanceof FlatDarkLaf;
	}

	/** @return blue for notices and guide lines, light enough to read on a dark background */
	public static Color blue() {
		return isDark() ? new Color(0x6CB0FF) : Color.BLUE;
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
		try {
			UIManager.setLookAndFeel(lookAndFeelClass);
			return true;
		} catch (Exception e) {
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
