package jsimgraph.controller;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

/** Pure geometry used when placing a cell on the canvas; no JGraph types, so it is unit-testable. */
final class PlacementGeometry {

	/** Cells never start left of this x (room for the ports) or above y = 0. */
	static final int MIN_X = 20;

	private PlacementGeometry() {
	}

	/** Moves {@code bounds} in place so that it does not start at a negative position. */
	static void clampToCanvas(Rectangle bounds) {
		if (bounds.getX() < MIN_X) {
			bounds.setLocation(MIN_X, (int) bounds.getY());
		}
		if (bounds.getY() < 0) {
			bounds.setLocation((int) bounds.getX(), 0);
		}
	}

	/**
	 * If {@code other} intersects {@code bounds}, grows {@code last} to the bottom-right corner of
	 * {@code other} (per axis) and rounds it to integer coordinates.
	 */
	static void pushPast(Point2D last, Rectangle2D other, Rectangle bounds) {
		if (!other.intersects(bounds)) {
			return;
		}
		if (other.getMaxX() > last.getX()) {
			last.setLocation(other.getMaxX(), last.getY());
		}
		if (other.getMaxY() > last.getY()) {
			last.setLocation(last.getX(), other.getMaxY());
		}
		last.setLocation(new Point((int) (last.getX() + .5), (int) (last.getY() + .5)));
	}
}
