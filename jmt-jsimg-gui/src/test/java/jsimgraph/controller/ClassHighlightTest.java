package jsimgraph.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Test;

import common.CommonConstants;
import common.distributions.Exponential;
import jsimgraph.definitions.JSimGraphModel;

public class ClassHighlightTest {

	private static Object addClass(JSimGraphModel m, String name) {
		return m.addClass(name, CommonConstants.CLASS_TYPE_OPEN, Integer.valueOf(0), Double.valueOf(0), null, new Exponential());
	}

	@Test
	public void edgeWidthGrowsWithWeight() {
		ClassHighlight h = new ClassHighlight(() -> new JSimGraphModel(null));
		assertEquals(1.5f, h.edgeWidth(0), 1e-6);
		assertEquals(5.5f, h.edgeWidth(1), 1e-6);
	}

	@Test
	public void deletedClassIsDroppedOnRecompute() {
		JSimGraphModel m = new JSimGraphModel(null);
		Object a = addClass(m, "A");
		ClassHighlight h = new ClassHighlight(() -> m);
		h.setSelected(Collections.singletonList(a));
		assertEquals(1, h.getSelected().size());
		m.deleteClass(a);
		h.recompute();
		assertTrue(h.getSelected().isEmpty());
		assertTrue(h.paths().isEmpty());
	}

	@Test
	public void emptySelectionHasEmptyPaths() {
		assertTrue(new ClassHighlight(() -> new JSimGraphModel(null)).paths().isEmpty());
	}
}
