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
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.HashMap;
import java.util.Map;
import java.awt.Component;
import java.awt.Font;

import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.ButtonGroup;
import javax.swing.JComboBox;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JOptionPane;
import javax.swing.JRadioButtonMenuItem;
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
			UIManager.put("TabbedPane.contentAreaColor", dark ? faintBorder() : new Color(0x9A9A9A));
		}
	}

	/** The dark themes the user can choose: id, label. The first is the default of a dark start. */
	public static final String[][] DARK_THEMES = { { "nord", "Nord" }, { "midnight", "Midnight" }, { "dracula", "Dracula" }, { "dark", "Dark (neutral)" } };
	public static final String NAME_PREFERENCE = "darkThemeName";

	/** @return the colours of a dark theme as FlatLaf properties; empty for the plain FlatLaf dark look */
	static Map<String, String> palette(String id) {
		String[] c;
		switch (id) {
		case "midnight":
			c = new String[] { "#1F2944", "#DCE4F5", "#162038", "#1A2440", "#4C9BFF", "#2F6FD0", "#FFFFFF", "#6B7794", "#2D3A5E", "#3B4A72", "#2A365A" };
			break;
		case "dracula":
			c = new String[] { "#282A36", "#F8F8F2", "#21222C", "#282A36", "#BD93F9", "#6B4FA8", "#FFFFFF", "#6272A4", "#343746", "#44475A", "#3A3C4E" };
			break;
		case "dark":
			return new HashMap<>();
		default: // nord, nordtheme.com
			c = new String[] { "#2E3440", "#D8DEE9", "#272C36", "#2E3440", "#88C0D0", "#5E81AC", "#ECEFF4", "#6B7385", "#3B4252", "#4C566A", "#434C5E" };
		}
		String[] keys = { "@background", "@foreground", "@componentBackground", "@menuBackground", "@accentColor", "@selectionBackground", "@selectionForeground",
				"@disabledForeground", "@buttonBackground", "@borderColor", "@selectionInactiveBackground" };
		Map<String, String> palette = new HashMap<>();
		for (int i = 0; i < keys.length; i++) {
			palette.put(keys[i], c[i]);
		}
		return palette;
	}

	/** The palette is global in FlatLaf, so the light look must clear it. */
	private static void usePalette(boolean dark) {
		try {
			Class.forName("com.formdev.flatlaf.FlatLaf").getMethod("setGlobalExtraDefaults", Map.class).invoke(null, dark ? palette(getDarkName()) : null);
		} catch (Exception | LinkageError e) {
			// by name, like the look and feel, so that JMT still starts without the library
			e.printStackTrace();
		}
	}

	public static final String LIGHT_ID = "light";

	/** @return the id of the saved choice: "light" or the id of a dark theme */
	public static String getSelectedId() {
		return isDarkSelected() ? getDarkName() : LIGHT_ID;
	}

	/** Saves a choice, "light" or the id of a dark theme; it applies at the next start. */
	public static void select(String id) {
		if (LIGHT_ID.equals(id)) {
			setDarkSelected(false);
		} else {
			setDarkName(id);
			setDarkSelected(true);
		}
	}

	/**
	 * Adds a Theme menu with the choices to a menu bar, unless it has one already.
	 * @return the menu
	 */
	public static JMenu addMenu(final JMenuBar bar) {
		for (int i = 0; i < bar.getMenuCount(); i++) {
			JMenu existing = bar.getMenu(i);
			if (existing != null && "Theme".equals(existing.getText())) {
				return existing;
			}
		}
		JMenu menu = new JMenu("Theme");
		ButtonGroup group = new ButtonGroup();
		String selected = getSelectedId();
		String[][] choices = new String[DARK_THEMES.length + 1][];
		choices[0] = new String[] { LIGHT_ID, "Light" };
		System.arraycopy(DARK_THEMES, 0, choices, 1, DARK_THEMES.length);
		for (final String[] choice : choices) {
			// an Action with a description, as the other JMT menu items have: some windows read both
			Action action = new AbstractAction(choice[1]) {
				private static final long serialVersionUID = 1L;

				public void actionPerformed(ActionEvent e) {
					if (!choice[0].equals(getSelectedId())) {
						select(choice[0]);
						JOptionPane.showMessageDialog(bar.getTopLevelAncestor(), RESTART_MESSAGE);
					}
				}
			};
			action.putValue(Action.SHORT_DESCRIPTION, "Use the " + choice[1] + " theme from the next start");
			JRadioButtonMenuItem item = new JRadioButtonMenuItem(action);
			item.setSelected(choice[0].equals(selected));
			group.add(item);
			menu.add(item);
		}
		bar.add(menu);
		return menu;
	}

	/** @return a drop-down list with the choices, which saves the pick; it applies at the next start */
	public static JComboBox<String> createSelector() {
		final String[][] choices = new String[DARK_THEMES.length + 1][];
		choices[0] = new String[] { LIGHT_ID, "Light" };
		System.arraycopy(DARK_THEMES, 0, choices, 1, DARK_THEMES.length);
		final JComboBox<String> box = new JComboBox<>();
		for (String[] choice : choices) {
			box.addItem(choice[1]);
			if (choice[0].equals(getSelectedId())) {
				box.setSelectedIndex(box.getItemCount() - 1);
			}
		}
		box.setName(PREFERENCE);
		box.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				String id = choices[box.getSelectedIndex()][0];
				if (!id.equals(getSelectedId())) {
					select(id);
					JOptionPane.showMessageDialog(box.getTopLevelAncestor(), RESTART_MESSAGE);
				}
			}
		});
		return box;
	}

	/** @return the id of the chosen dark theme */
	public static String getDarkName() {
		String name = Defaults.get(NAME_PREFERENCE);
		for (String[] theme : DARK_THEMES) {
			if (theme[0].equals(name)) {
				return name;
			}
		}
		return DARK_THEMES[0][0];
	}

	public static void setDarkName(String id) {
		Defaults.set(NAME_PREFERENCE, id);
		Defaults.save();
	}

	/** @return a colour a given part of the way from one to another */
	public static Color mix(Color from, Color to, double part) {
		return new Color((int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * part),
				(int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * part),
				(int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * part));
	}

	/** @return the colour of grid dots and quiet lines on the canvas of the running theme, stronger for a bigger part */
	public static Color faint(double part) {
		return mix(UIManager.getColor("Table.background"), UIManager.getColor("Label.foreground"), part);
	}

	private static Color faintBorder() {
		String border = palette(getDarkName()).get("@borderColor");
		return border != null ? Color.decode(border) : UIManager.getColor("Component.borderColor");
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
		usePalette(DARK.equals(lookAndFeelClass));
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
