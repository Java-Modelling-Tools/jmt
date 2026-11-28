package jsimgraph.controller;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.geom.Rectangle2D;

/** Arithmetic of the canvas zoom. */
public final class ViewZoom {

	public static final double MIN_SCALE = 0.10;
	public static final double MAX_SCALE = 4.00;
	public static final double STEP = 1.25;
	public static final int FIT_MARGIN = 20;

	private ViewZoom() {
	}

	public static double clamp(double scale) {
		return Math.max(MIN_SCALE, Math.min(MAX_SCALE, scale));
	}

	/** The scale at which the content (model coordinates) fits the viewport; never above 100%. */
	public static double fitScale(Rectangle2D content, Dimension viewport) {
		if (content == null || content.isEmpty()) {
			return 1;
		}
		return clamp(Math.min(1, Math.min((viewport.width - 2 * FIT_MARGIN) / content.getWidth(),
				(viewport.height - 2 * FIT_MARGIN) / content.getHeight())));
	}

	/** The scroll position that keeps the anchor (component coordinates) at the same place on screen. */
	public static Point viewPosition(Point anchor, Point viewPos, double oldScale, double newScale) {
		double ratio = newScale / oldScale;
		return new Point((int) Math.max(0, Math.round(anchor.x * ratio - (anchor.x - viewPos.x))),
				(int) Math.max(0, Math.round(anchor.y * ratio - (anchor.y - viewPos.y))));
	}
}
