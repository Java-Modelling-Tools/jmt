package jsimgraph.controller;

import static org.junit.Assert.assertTrue;

import java.awt.Toolkit;
import java.lang.reflect.Field;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import jsimgraph.mainGui.JSIMGraphMain;

import org.junit.Test;

/** The window opens wide enough for its toolbar, whatever width was saved. */
public class ToolbarFitsTest {

	@Test
	public void theWindowShowsTheWholeToolbar() throws Exception {
		final ZoomEditingTest editor = new ZoomEditingTest();
		final String saved = common.Defaults.get("JSIMWindowWidth");
		common.Defaults.set("JSIMWindowWidth", "1024");
		try {
			editor.setUp();
			ZoomEditingTest.onEdt(new ZoomEditingTest.Task() {
				public void run() throws Exception {
					Field window = ZoomEditingTest.class.getDeclaredField("window");
					window.setAccessible(true);
					JSIMGraphMain main = (JSIMGraphMain) window.get(editor);
					Field field = JSIMGraphMain.class.getDeclaredField("toolbar");
					field.setAccessible(true);
					JComponent toolbar = (JComponent) field.get(main);
					int screen = Toolkit.getDefaultToolkit().getScreenSize().width;
					int wanted = Math.min(toolbar.getPreferredSize().width, screen);
					assertTrue(main.getWidth() + " < " + wanted, main.getWidth() >= wanted);
				}
			});
		} finally {
			common.Defaults.set("JSIMWindowWidth", saved);
		}
	}
}
