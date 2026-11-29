package jsimgraph.controller;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;

import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import common.Defaults;
import jmt.framework.gui.components.Theme;
import jsimgraph.mainGui.JSIMGraphMain;

public class DarkThemeMenuTest {

	@Test
	public void menuShowsTheSavedChoice() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		final String saved = Defaults.get(Theme.PREFERENCE);
		try {
			Defaults.set(Theme.PREFERENCE, "true");
			SwingUtilities.invokeAndWait(new Runnable() {
				public void run() {
					JSIMGraphMain window = new JSIMGraphMain();
					JMenuItem item = find(window.getJMenuBar(), "View", "Dark theme");
					assertNotNull("View > Dark theme", item);
					assertTrue("enabled with no model", item.isEnabled());
					assertTrue("selected", item.isSelected());
					window.dispose();
				}
			});
		} finally {
			Defaults.set(Theme.PREFERENCE, saved == null ? "false" : saved);
			Defaults.save();
		}
	}

	private static JMenuItem find(JMenuBar bar, String menuName, String itemName) {
		for (int i = 0; i < bar.getMenuCount(); i++) {
			JMenu menu = bar.getMenu(i);
			if (menu == null || !menuName.equals(menu.getText())) {
				continue;
			}
			for (int j = 0; j < menu.getItemCount(); j++) {
				JMenuItem item = menu.getItem(j);
				if (item != null && itemName.equals(item.getText())) {
					return item;
				}
			}
		}
		return null;
	}
}
