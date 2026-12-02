package jsimgraph.controller;

import java.awt.Color;

/** The colours the class legend and the highlighted paths use: the class colours, softened. */
public final class ClassPalette {

	private ClassPalette() {
	}

	/** The colour with the same hue, less saturated and lighter, so that class colours do not shout on the canvas. */
	public static Color pastel(Color color) {
		if (color == null) {
			return Color.getHSBColor(0f, 0f, 0.82f);
		}
		float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
		boolean grey = hsb[1] < 0.05f;
		return Color.getHSBColor(hsb[0], grey ? 0f : 0.35f + 0.25f * hsb[1], 0.82f + 0.13f * hsb[2]);
	}
}
