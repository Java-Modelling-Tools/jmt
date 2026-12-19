package jsimgraph.controller;

import static org.junit.Assert.assertEquals;

import java.awt.Dimension;
import java.awt.Point;
import java.awt.Rectangle;

import org.junit.Test;

public class ViewZoomTest {

	private final Dimension view = new Dimension(1040, 640);

	@Test
	public void scaleStaysInRange() {
		assertEquals(0.10, ViewZoom.clamp(0.01), 1e-9);
		assertEquals(4.00, ViewZoom.clamp(9), 1e-9);
	}

	@Test
	public void fitShrinksToTheTighterSideAndNeverEnlarges() {
		assertEquals(0.5, ViewZoom.fitScale(new Rectangle(0, 0, 2000, 1000), view), 1e-9);
		assertEquals(1.0, ViewZoom.fitScale(new Rectangle(0, 0, 100, 100), view), 1e-9);
		assertEquals(0.1, ViewZoom.fitScale(new Rectangle(0, 0, 90000, 100), view), 1e-9);
		assertEquals(1.0, ViewZoom.fitScale(null, view), 1e-9);
	}

	@Test
	public void anchorStaysUnderThePointer() {
		assertEquals(new Point(400, 250), ViewZoom.viewPosition(new Point(300, 200), new Point(100, 50), 1, 2));
		assertEquals(new Point(0, 0), ViewZoom.viewPosition(new Point(100, 100), new Point(0, 0), 2, 1));
	}
}
