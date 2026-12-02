package jsimgraph.mainGui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;

import org.junit.Before;
import org.junit.Test;

import common.CommonConstants;
import common.distributions.Exponential;
import jsimgraph.controller.ClassHighlight;
import jsimgraph.definitions.JSimGraphModel;

public class ClassLegendTest {

	private JSimGraphModel m;
	private ClassHighlight h;
	private int repaints;
	private ClassLegend legend;

	@Before
	public void setUp() {
		System.setProperty("java.awt.headless", "true");
		m = new JSimGraphModel(null);
		h = new ClassHighlight(() -> m);
		legend = new ClassLegend(() -> m, h, () -> repaints++);
	}

	private Object addClass(String name) {
		return m.addClass(name, CommonConstants.CLASS_TYPE_OPEN, Integer.valueOf(0), Double.valueOf(0), null, new Exponential());
	}

	@Test
	public void hiddenWithoutClasses() {
		legend.refresh();
		assertFalse(legend.isVisible());
	}

	@Test
	public void ticksUpdateHighlightAndRepaint() {
		Object a = addClass("A");
		addClass("B");
		legend.refresh();
		assertTrue(legend.isVisible());
		assertEquals(2, legend.boxes().size());
		legend.boxes().get(0).doClick();
		assertEquals(Collections.singleton(a), h.getSelected());
		assertEquals(1, repaints);
	}

	@Test
	public void refreshKeepsTicksOfExistingClasses() {
		Object a = addClass("A");
		legend.refresh();
		legend.boxes().get(0).doClick();
		addClass("B");
		legend.refresh();
		assertEquals(2, legend.boxes().size());
		assertTrue(legend.boxes().get(0).isSelected());
		assertEquals(Collections.singleton(a), h.getSelected());
	}

	@Test
	public void deletedClassDisappearsAndIsUnticked() {
		Object a = addClass("A");
		addClass("B");
		legend.refresh();
		legend.boxes().get(0).doClick();
		m.deleteClass(a);
		legend.refresh();
		assertEquals(1, legend.boxes().size());
		assertTrue(h.getSelected().isEmpty());
	}

	@Test
	public void manyClassesScrollInsteadOfGrowing() {
		for (int i = 0; i < 40; i++) {
			addClass("Class " + i);
		}
		legend.refresh();
		assertTrue(legend.getPreferredSize().height <= ClassLegend.MAX_HEIGHT + 10);
	}

	@Test
	public void followsTheModelWhenItIsSwapped() {
		JSimGraphModel[] current = { m };
		ClassLegend swapping = new ClassLegend(() -> current[0], new ClassHighlight(() -> current[0]), () -> { });
		current[0] = new JSimGraphModel(null);
		current[0].addClass("New", CommonConstants.CLASS_TYPE_OPEN, Integer.valueOf(0), Double.valueOf(0), null, new Exponential());
		swapping.refresh();
		assertEquals(1, swapping.boxes().size());
		assertEquals("New", swapping.boxes().get(0).getText());
	}

	@Test
	public void clearUntickEveryClass() {
		addClass("A");
		legend.refresh();
		legend.boxes().get(0).doClick();
		assertEquals(1, h.getSelected().size());
		h.setSelected(Collections.emptyList());
		legend.refresh();
		assertFalse(legend.boxes().get(0).isSelected());
	}

	@Test
	public void showsTheColourOfTheClassDefinitionAsItIs() {
		Object a = addClass("A");
		m.setClassColor(a, new java.awt.Color(0x64A0DC));
		legend.refresh();
		assertEquals(new java.awt.Color(0x64A0DC), legend.colors().get(0));
	}

	@Test
	public void widthFollowsTheLongestName() {
		addClass("A");
		legend.refresh();
		int narrow = legend.getPreferredSize().width;
		addClass("A very long job class name for a production workload");
		legend.refresh();
		assertTrue(legend.getPreferredSize().width > narrow);
	}

	@Test
	public void growsTallerWhenTheClassesNoLongerFitOnOneLine() {
		addClass("A");
		addClass("B");
		legend.refresh();
		int oneLine = legend.getPreferredSize().height;
		for (int i = 0; i < 14; i++) {
			addClass("Class number " + i);
		}
		legend.refresh();
		assertTrue(legend.getPreferredSize().height > oneLine);
	}

	@Test
	public void neverBiggerThanTheRoomItIsGiven() {
		for (int i = 0; i < 40; i++) {
			addClass("A rather long class name number " + i);
		}
		legend.refresh();
		legend.fit(new java.awt.Dimension(500, 300));
		assertTrue(legend.getPreferredSize().width <= 500);
		assertTrue(legend.getPreferredSize().height <= 300);
	}

	@Test
	public void wrapsOntoMoreLinesWhenTheCanvasIsNarrow() {
		for (int i = 0; i < 8; i++) {
			addClass("Class " + i);
		}
		legend.refresh();
		legend.fit(new java.awt.Dimension(1600, 600));
		int wide = legend.getPreferredSize().height;
		legend.fit(new java.awt.Dimension(300, 600));
		assertTrue(legend.getPreferredSize().height > wide);
	}

	@Test
	public void oneClassIsOneShortLine() {
		addClass("A");
		legend.refresh();
		legend.fit(new java.awt.Dimension(1600, 600));
		assertTrue(legend.getPreferredSize().height < 60);
		assertTrue(legend.getPreferredSize().width < 400);
	}

	@Test
	public void canBeSwitchedOffWhileClassesExist() {
		addClass("A");
		legend.refresh();
		legend.setWanted(false);
		assertFalse(legend.isVisible());
		legend.setWanted(true);
		assertTrue(legend.isVisible());
	}
}
