package jsimgraph.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.List;

import org.junit.Test;

public class ParallelStripsTest {

	@Test
	public void widthGrowsWithProbability() {
		assertEquals(2.0, ParallelStrips.widths(new double[] { 0 })[0], 1e-9);
		assertEquals(5.0, ParallelStrips.widths(new double[] { 1 })[0], 1e-9);
	}

	@Test
	public void totalWidthIsCapped() {
		double[] w = ParallelStrips.widths(new double[] { 1, 1, 1, 1, 1, 1, 1, 1, 1, 1 });
		double sum = 0;
		for (double v : w) {
			sum += v;
		}
		assertTrue(sum <= ParallelStrips.MAX_TOTAL + 1e-9);
	}

	@Test
	public void stripsAreCentredAroundTheLink() {
		double[] c = ParallelStrips.centres(new double[] { 2, 4 });
		assertEquals(-2.0, c[0], 1e-9);
		assertEquals(1.0, c[1], 1e-9);
	}

	@Test
	public void straightLineMovesSideways() {
		List<Point2D> line = Arrays.<Point2D>asList(new Point2D.Double(0, 0), new Point2D.Double(10, 0));
		List<Point2D> moved = ParallelStrips.offset(line, 2);
		assertEquals(0, moved.get(0).getX(), 1e-9);
		assertEquals(2, moved.get(0).getY(), 1e-9);
		assertEquals(10, moved.get(1).getX(), 1e-9);
		assertEquals(2, moved.get(1).getY(), 1e-9);
	}

	@Test
	public void cornerKeepsTheDistanceOnBothSides() {
		List<Point2D> corner = Arrays.<Point2D>asList(new Point2D.Double(0, 0), new Point2D.Double(10, 0), new Point2D.Double(10, 10));
		List<Point2D> moved = ParallelStrips.offset(corner, 1);
		assertEquals(9, moved.get(1).getX(), 1e-9);
		assertEquals(1, moved.get(1).getY(), 1e-9);
	}

	@Test
	public void backtrackingDoesNotBlowUp() {
		List<Point2D> hairpin = Arrays.<Point2D>asList(new Point2D.Double(0, 0), new Point2D.Double(10, 0), new Point2D.Double(0, 0));
		for (Point2D p : ParallelStrips.offset(hairpin, 1)) {
			assertTrue(Math.abs(p.getX()) < 20 && Math.abs(p.getY()) < 20);
		}
	}
}
