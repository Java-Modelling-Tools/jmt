package jsimgraph.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;

import org.junit.Test;

public class ClassPaletteTest {

	private static float[] hsb(Color c) {
		return Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
	}

	@Test
	public void brightBlueBecomesSofterButStaysBlue() {
		Color bright = new Color(0x2020FF);
		Color soft = ClassPalette.pastel(bright);
		assertTrue(hsb(soft)[1] < hsb(bright)[1]);
		assertEquals(hsb(bright)[0], hsb(soft)[0], 0.02);
	}

	@Test
	public void pastelsAreLightNotWhite() {
		for (int rgb : new int[] { 0xFF0000, 0x00FF00, 0x0000FF, 0xFFFF00, 0x000000 }) {
			float[] h = hsb(ClassPalette.pastel(new Color(rgb)));
			assertTrue(h[2] >= 0.8f);
			assertTrue(rgb == 0x000000 || h[1] >= 0.2f);
		}
	}

	@Test
	public void greyAndMissingColoursStayNeutral() {
		assertEquals(0f, hsb(ClassPalette.pastel(new Color(0x808080)))[1], 0.001);
		assertEquals(0f, hsb(ClassPalette.pastel(null))[1], 0.001);
	}

	@Test
	public void classesThatDifferStillDiffer() {
		assertTrue(!ClassPalette.pastel(new Color(0xFF0000)).equals(ClassPalette.pastel(new Color(0x00FF00))));
	}

	@Test
	public void newClassesGetPastelColours() {
		jsimgraph.definitions.JSimGraphModel m = new jsimgraph.definitions.JSimGraphModel(null);
		Color first = null;
		for (int i = 0; i < 10; i++) {
			Object k = m.addClass("C" + i, common.CommonConstants.CLASS_TYPE_OPEN, Integer.valueOf(0), Double.valueOf(0), null, new common.distributions.Exponential());
			float[] h = hsb(m.getClassColor(k));
			assertTrue("class " + i + " saturation " + h[1], h[1] <= 0.63f);
			assertTrue("class " + i + " brightness " + h[2], h[2] >= 0.8f);
			if (i == 0) {
				first = m.getClassColor(k);
			}
		}
		assertEquals(ClassPalette.pastel(Color.BLUE), first);
	}

	@Test
	public void softeningTwiceChangesNothing() {
		java.util.Random r = new java.util.Random(42);
		for (int i = 0; i < 5000; i++) {
			Color c = new Color(r.nextInt(0x1000000));
			Color once = ClassPalette.pastel(c);
			assertEquals("colour " + Integer.toHexString(c.getRGB()), once, ClassPalette.pastel(once));
		}
	}

	@Test
	public void everyWayOfSettingAClassColourGivesASoftColour() {
		jsimgraph.definitions.JSimGraphModel m = new jsimgraph.definitions.JSimGraphModel(null);
		Object k = m.addClass("A", common.CommonConstants.CLASS_TYPE_OPEN, Integer.valueOf(0), Double.valueOf(0), null, new common.distributions.Exponential());
		m.setClassColor(k, new Color(0xFF0000));
		assertEquals(ClassPalette.pastel(new Color(0xFF0000)), m.getClassColor(k));
	}
}
