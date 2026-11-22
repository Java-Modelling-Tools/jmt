package jsimgraph.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Point;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import org.junit.jupiter.api.Test;

class PlacementGeometryTest {

	@Test
	void clampMovesNegativeAndTooLeftStartsOnly() {
		Rectangle r = new Rectangle(-5, -7, 50, 40);
		PlacementGeometry.clampToCanvas(r);
		assertEquals(new Rectangle(20, 0, 50, 40), r);

		Rectangle ok = new Rectangle(100, 30, 50, 40);
		PlacementGeometry.clampToCanvas(ok);
		assertEquals(new Rectangle(100, 30, 50, 40), ok);
	}

	@Test
	void pushPastMovesToFarCornerOfIntersectingCellAndRounds() {
		Point2D last = new Point(20, 0);
		PlacementGeometry.pushPast(last, new Rectangle2D.Double(30, 10, 60.4, 40.6), new Rectangle(40, 20, 50, 50));
		assertEquals(new Point(90, 51), last); // maxX 90.4 rounds down, maxY 50.6 rounds up
	}

	@Test
	void pushPastIgnoresNonIntersectingCell() {
		Point2D last = new Point(20, 0);
		PlacementGeometry.pushPast(last, new Rectangle2D.Double(500, 500, 10, 10), new Rectangle(40, 20, 50, 50));
		assertEquals(new Point(20, 0), last);
	}

	@Test
	void pushPastNeverMovesBackwards() {
		Point2D last = new Point(300, 200);
		PlacementGeometry.pushPast(last, new Rectangle2D.Double(30, 10, 60, 40), new Rectangle(40, 20, 50, 50));
		assertEquals(new Point(300, 200), last);
	}
}
