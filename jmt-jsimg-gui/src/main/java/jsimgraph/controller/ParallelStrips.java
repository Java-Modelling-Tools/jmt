package jsimgraph.controller;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/** The geometry of several classes sharing one link, drawn side by side like lines on a metro map. */
public final class ParallelStrips {

	/** The most the strips of one link may take together, in pixels. */
	public static final double MAX_TOTAL = 14;

	private ParallelStrips() {
	}

	/** One width per class from its routing probability, scaled down when they would be wider than {@link #MAX_TOTAL}. */
	public static double[] widths(double[] weights) {
		double[] w = new double[weights.length];
		double total = 0;
		for (int i = 0; i < w.length; i++) {
			w[i] = 2 + 3 * weights[i];
			total += w[i];
		}
		if (total > MAX_TOTAL) {
			for (int i = 0; i < w.length; i++) {
				w[i] *= MAX_TOTAL / total;
			}
		}
		return w;
	}

	/** Where each strip's centre lies across the link, the whole group centred on it. */
	public static double[] centres(double[] widths) {
		double total = 0;
		for (double w : widths) {
			total += w;
		}
		double[] c = new double[widths.length];
		double at = -total / 2;
		for (int i = 0; i < c.length; i++) {
			c[i] = at + widths[i] / 2;
			at += widths[i];
		}
		return c;
	}

	/**
	 * The polyline moved sideways by the distance (positive is to the right on screen, y down), corners mitred.
	 * A turn too sharp to mitre keeps the normal of the segment before it.
	 */
	public static List<Point2D> offset(List<Point2D> line, double distance) {
		int n = line.size();
		List<Point2D> out = new ArrayList<Point2D>();
		if (n < 2) {
			out.addAll(line);
			return out;
		}
		double[][] normals = new double[n - 1][];
		for (int i = 0; i < n - 1; i++) {
			double dx = line.get(i + 1).getX() - line.get(i).getX();
			double dy = line.get(i + 1).getY() - line.get(i).getY();
			double len = Math.hypot(dx, dy);
			normals[i] = len == 0 ? (i > 0 ? normals[i - 1] : new double[] { 0, 0 }) : new double[] { -dy / len, dx / len };
		}
		for (int i = 0; i < n; i++) {
			double[] a = normals[Math.max(i - 1, 0)];
			double[] b = normals[Math.min(i, n - 2)];
			double dot = a[0] * b[0] + a[1] * b[1];
			double nx = a[0];
			double ny = a[1];
			if (i > 0 && i < n - 1 && 1 + dot > 0.2) {
				nx = (a[0] + b[0]) / (1 + dot);
				ny = (a[1] + b[1]) / (1 + dot);
			}
			out.add(new Point2D.Double(line.get(i).getX() + nx * distance, line.get(i).getY() + ny * distance));
		}
		return out;
	}
}
