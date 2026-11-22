package jaba.fx;

import java.util.List;
import java.util.Vector;

import jaba.FinalSect2D;
import jaba.Sector3D;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.TextAlignment;

/** Draws the saturation sectors the way the Swing panels do: a staircase chart for 2 classes, a triangle for 3. */
final class SectorsView {
	private static final Color SINGLE = Color.rgb(255, 200, 0);
	private static final Color DOUBLE = Color.rgb(255, 150, 75);
	private static final Color MORE = Color.rgb(192, 0, 0);

	private SectorsView() {
	}

	private static Color color(int stations) {
		return stations > 2 ? MORE : stations == 2 ? DOUBLE : SINGLE;
	}

	/** Two classes: x is the share of class 2, y the share of class 1; each sector is a segment. */
	static javafx.scene.Node sectors2D(Vector<Object> sectors, String[] names) {
		return sectors2D(sectors, names, 520, 360);
	}

	static javafx.scene.Node sectors2D(Vector<Object> sectors, String[] names, double w, double h) {
		double left = 60, bottom = 40, top = 20, right = 150;
		double unit = Math.min(w - left - right, h - bottom - top);
		Canvas c = new Canvas(w, h);
		c.setId("sectors2d");
		GraphicsContext g = c.getGraphicsContext2D();
		g.setFill(Color.WHITE);
		g.fillRect(0, 0, w, h);
		double x0 = left, y0 = h - bottom;
		g.setStroke(Color.BLACK);
		g.setLineWidth(1);
		g.strokeLine(x0, y0, x0 + unit + 10, y0);
		g.strokeLine(x0, y0, x0, y0 - unit - 10);
		g.setFill(Color.GRAY);
		g.fillText(names[1] + " %", x0 + unit - 10, y0 + 30);
		g.fillText(names[0] + " %", x0 + 6, y0 - unit - 12);
		g.setFill(Color.BLACK);
		g.fillText("1.000", x0 + unit - 15, y0 + 15);
		g.fillText("1.000", x0 - 40, y0 - unit + 4);
		double labelX = x0 + unit + 20, lastY = h, lastLabel = x0 + 30;
		for (Object o : sectors) {
			FinalSect2D s = (FinalSect2D) o;
			double ax = x0 + s.getBeta11() * unit, ay = y0 - s.getBeta1() * unit;
			double bx = x0 + s.getBeta22() * unit, by = y0 - s.getBeta2() * unit;
			g.setStroke(color(s.countStation()));
			g.setLineWidth(3);
			g.strokeLine(ax, ay, bx, by);
			g.setStroke(Color.GRAY);
			g.setLineWidth(1);
			g.setLineDashes(4);
			g.strokeLine(bx, by, x0, by);
			g.strokeLine(bx, by, bx, y0);
			g.setLineDashes(null);
			g.setFill(Color.BLACK);
			if (bx - lastLabel > 34) {
				g.fillText(String.format("%.3f", s.getBeta22()), bx - 14, y0 + 15);
				lastLabel = bx;
			}
			g.fillText(String.format("%.3f", s.getBeta1()), x0 - 42, ay + 4);
			double my = (ay + by) / 2, ty = Math.min(my, lastY - 14 * s.countStation());
			for (int i = 0; i < s.countStation(); i++) {
				g.fillText(s.getstation().get(i).getName(), labelX, ty + 14 * i);
			}
			g.setStroke(Color.BLACK);
			g.strokeLine((ax + bx) / 2 + 3, my, labelX - 4, ty);
			lastY = ty;
		}
		// hovering near the 100% line shows the coordinates, like the Swing tooltip
		Canvas tip = new Canvas(w, h);
		tip.setOnMouseMoved(e -> {
			GraphicsContext t = tip.getGraphicsContext2D();
			t.clearRect(0, 0, w, h);
			double gx = (e.getX() - x0) / unit, gy = (y0 - e.getY()) / unit;
			if (gx >= 0 && gx <= 1.02 && gy >= 0 && gy <= 1.02 && Math.abs(gx + gy - 1) * unit < 16) {
				String text = String.format("%.3f, %.3f", gx, gy);
				t.setFill(Color.rgb(255, 255, 200));
				t.fillRect(e.getX() + 8, e.getY() - 16, text.length() * 6.5, 16);
				t.setFill(Color.BLACK);
				t.fillText(text, e.getX() + 10, e.getY() - 4);
			}
		});
		tip.setOnMouseExited(e -> tip.getGraphicsContext2D().clearRect(0, 0, w, h));
		javafx.scene.layout.StackPane stack = new javafx.scene.layout.StackPane(c, tip);
		stack.setMaxSize(w, h);
		return ChartMenu.wrap(stack);
	}

	/** Three classes: each point of the triangle is a mix of the three classes (percentages sum to 100). */
	static javafx.scene.Node sectors3D(Vector<Object> sectors, String[] names) {
		return sectors3D(sectors, names, 330);
	}

	/** @param height height of the triangle in pixels */
	static javafx.scene.Node sectors3D(Vector<Object> sectors, String[] names, double height) {
		double r3 = Math.sqrt(3);
		double left = 40, bottom = 40, w = left + r3 * height + 190, h = height + bottom + 40;
		Canvas c = new Canvas(w, h);
		c.setId("sectors3d");
		GraphicsContext g = c.getGraphicsContext2D();
		g.setFill(Color.WHITE);
		g.fillRect(0, 0, w, h);
		double ox = left, oy = h - bottom;
		g.setFill(SINGLE);
		g.fillPolygon(new double[] { ox, ox + r3 / 2 * height, ox + r3 * height }, new double[] { oy, oy - height, oy }, 3);
		java.util.List<Object[]> labels = new java.util.ArrayList<>();
		for (Object o : sectors) {
			Sector3D s = (Sector3D) o;
			int n = s.CountPoint();
			double[] xs = new double[n], ys = new double[n];
			for (int j = 0; j < n; j++) {
				xs[j] = ox + s.getx(j) * height;
				ys[j] = oy - s.gety(j) * height;
			}
			// The Swing panel orders the corners with a Graham scan; sort by angle around the centroid instead.
			Integer[] order = new Integer[n];
			double cx = 0, cy = 0;
			for (int j = 0; j < n; j++) {
				order[j] = j;
				cx += xs[j] / n;
				cy += ys[j] / n;
			}
			double fx = cx, fy = cy;
			java.util.Arrays.sort(order, java.util.Comparator.comparingDouble(j -> Math.atan2(ys[j] - fy, xs[j] - fx)));
			double[] px = new double[n], py = new double[n];
			for (int j = 0; j < n; j++) {
				px[j] = xs[order[j]];
				py[j] = ys[order[j]];
			}
			g.setFill(color(s.getType()));
			g.fillPolygon(px, py, n);
			if (s.getType() != 1) {
				g.setStroke(Color.BLACK);
				g.setLineWidth(1);
				g.strokePolygon(px, py, n);
			}
			double[] ctr = s.getCentre();
			labels.add(new Object[] { s.getName(), ox + ctr[0] * height, oy - ctr[1] * height, s.getType() });
		}
		labels.sort(java.util.Comparator.comparingDouble(l -> -(double) l[2]));
		double lx = ox + r3 * height + 20, last = Double.NEGATIVE_INFINITY;
		boolean skipSingle = labels.size() * 14 > height;
		for (Object[] l : labels) {
			int t = (int) l[3];
			if (skipSingle && t == 1) {
				continue;
			}
			double y = Math.max((double) l[2], last + 14);
			g.setStroke(t == 1 ? Color.GRAY : t == 2 ? Color.CYAN : Color.BLUE);
			g.setLineWidth(2);
			g.strokeLine(lx - 4, y, (double) l[1], (double) l[2]);
			g.setFill(Color.BLACK);
			g.fillText((String) l[0], lx, y + 4);
			last = y;
		}
		g.setStroke(Color.BLACK);
		g.setLineWidth(1);
		g.strokePolygon(new double[] { ox, ox + r3 / 2 * height, ox + r3 * height }, new double[] { oy, oy - height, oy }, 3);
		g.setFill(Color.GRAY);
		g.setTextAlign(TextAlignment.CENTER);
		g.fillText(names[0] + " % (bottom-left corner)", ox + 60, oy + 20);
		g.fillText(names[1] + " % (bottom-right corner)", ox + r3 * height - 60, oy + 20);
		g.fillText(names[2] + " % (top corner)", ox + r3 / 2 * height, oy - height - 8);
		return ChartMenu.wrap(c);
	}

	static boolean is2D(List<?> sectors) {
		return !sectors.isEmpty() && sectors.get(0) instanceof FinalSect2D;
	}

	/** Two classes: utilization (0..1) of each station as the share of class 1 in the population goes from 0 to 1. */
	static javafx.scene.Node utilization(java.util.ArrayList<jaba.DPoint>[] util, String[] stations, String className) {
		return utilization(util, stations, className, 520, 300);
	}

	static javafx.scene.Node utilization(java.util.ArrayList<jaba.DPoint>[] util, String[] stations, String className, double w, double h) {
		double left = 50, bottom = 40, top = 15, right = 140;
		Canvas c = new Canvas(w, h);
		c.setId("utilization");
		GraphicsContext g = c.getGraphicsContext2D();
		g.setFill(Color.WHITE);
		g.fillRect(0, 0, w, h);
		double pw = w - left - right, ph = h - bottom - top;
		g.setStroke(Color.BLACK);
		g.strokeRect(left, top, pw, ph);
		g.setFill(Color.BLACK);
		g.fillText("0", left - 12, top + ph + 14);
		g.fillText("1", left + pw - 4, top + ph + 14);
		g.fillText("1", left - 12, top + 4);
		g.fillText("Utilization vs. fraction of " + className, left, h - 8);
		Color[] palette = { Color.CRIMSON, Color.STEELBLUE, Color.DARKORANGE, Color.SEAGREEN, Color.PURPLE, Color.SADDLEBROWN, Color.TEAL };
		for (int s = 0; s < util.length; s++) {
			g.setStroke(palette[s % palette.length]);
			g.setLineWidth(2);
			List<jaba.DPoint> pts = util[s];
			for (int i = 0; i + 1 < pts.size(); i++) {
				g.strokeLine(left + pts.get(i).getX() * pw, top + ph - pts.get(i).getY() * ph, left + pts.get(i + 1).getX() * pw,
						top + ph - pts.get(i + 1).getY() * ph);
			}
			g.setFill(palette[s % palette.length]);
			g.fillText(stations[s], left + pw + 10, top + 14 * (s + 1));
		}
		return ChartMenu.wrap(c);
	}
}
