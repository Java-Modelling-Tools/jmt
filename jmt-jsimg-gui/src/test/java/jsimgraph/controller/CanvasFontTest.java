package jsimgraph.controller;

import static org.junit.Assert.assertEquals;

import java.util.HashMap;

import jmt.framework.gui.components.Theme;

import org.jgraph.graph.GraphConstants;
import org.junit.After;
import org.junit.Test;

import common.Defaults;

/** The font setting is for the interface; names on the canvas follow the workbench zoom only. */
public class CanvasFontTest {

	private final String saved = Defaults.get(Theme.FONT_PREFERENCE);

	@After
	public void restore() {
		Defaults.set(Theme.FONT_PREFERENCE, saved);
		Theme.apply();
	}

	@Test
	public void stationNamesIgnoreTheFontSetting() throws Exception {
		final ZoomEditingTest editor = new ZoomEditingTest();
		Defaults.set(Theme.FONT_PREFERENCE, "16");
		ZoomEditingTest.onEdt(new ZoomEditingTest.Task() {
			public void run() throws Exception {
				Theme.apply();
			}
		});
		editor.setUp();
		ZoomEditingTest.onEdt(new ZoomEditingTest.Task() {
			public void run() throws Exception {
				editor.m.newModel();
				assertEquals(12, editor.m.getGraph().getFont().getSize());
				assertEquals(12, GraphConstants.getFont(new HashMap<Object, Object>()).getSize());
			}
		});
	}
}
