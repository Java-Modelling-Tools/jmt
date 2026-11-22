package jmt.fx;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import jmt.fx.DiagramLayout.Diamond;
import jmt.fx.DiagramLayout.Dot;
import jmt.fx.DiagramLayout.Label;
import jmt.fx.DiagramLayout.P;
import jmt.fx.DiagramLayout.Path;

/** Draws a {@link DiagramLayout} like the Swing start screen: grey connectors, black arrowheads, blue-grey diamonds. */
final class DiagramView extends Canvas {

	private static final Color LINE = Color.rgb(180, 180, 180);
	private static final int ARROW = 5;

	DiagramView(DiagramLayout l, double width, double height, double inset) {
		super(width, height);
		GraphicsContext g = getGraphicsContext2D();
		g.translate(1, inset); // the Swing panel's left and top borders
		g.setStroke(LINE);
		g.setLineWidth(1.2);
		for (Path p : l.paths) {
			draw(g, p);
		}
		for (Dot d : l.dots) {
			draw(g, d);
		}
		for (Diamond d : l.diamonds) {
			draw(g, d);
		}
		g.setFill(Color.BLACK);
		for (Label t : l.labels) {
			g.setFont(Font.font("Arial", t.small() ? l.smallFontSize : l.mainFontSize));
			g.fillText(t.text(), t.x(), t.y());
		}
	}

	private static void draw(GraphicsContext g, Path p) {
		g.setStroke(LINE);
		for (int i = 0; i + 1 < p.points().size(); i++) {
			P a = p.points().get(i), b = p.points().get(i + 1);
			g.strokeLine(a.x(), a.y(), b.x(), b.y());
		}
		P e = p.points().get(p.points().size() - 1);
		g.setFill(Color.BLACK);
		g.fillPolygon(new double[] { e.x(), e.x() - ARROW, e.x() - ARROW }, new double[] { e.y(), e.y() - ARROW, e.y() + ARROW }, 3);
	}

	private static void draw(GraphicsContext g, Dot d) {
		if (d.start()) {
			g.setFill(Color.BLACK);
			g.fillOval(d.x() - 5, d.y() - 5, 10, 10);
		} else {
			g.setFill(Color.WHITE);
			g.fillOval(d.x() - 4, d.y() - 4, 8, 8);
			g.setStroke(Color.BLACK);
			g.strokeOval(d.x() - 4, d.y() - 4, 8, 8);
		}
	}

	private static void draw(GraphicsContext g, Diamond d) {
		double[] xs = { d.cx(), d.cx() + d.w() / 2, d.cx(), d.cx() - d.w() / 2 };
		double[] ys = { d.cy() - d.h() / 2, d.cy(), d.cy() + d.h() / 2, d.cy() };
		g.setFill(Color.rgb(232, 238, 247));
		g.fillPolygon(xs, ys, 4);
		g.setStroke(Color.GRAY);
		g.strokePolygon(xs, ys, 4);
		g.setFill(Color.BLACK);
		Font f = Font.font("Arial", FontWeight.BOLD, 16);
		g.setFont(f);
		String[] lines = d.text().split("\n");
		double lineH = new Text("Ag") {{ setFont(f); }}.getLayoutBounds().getHeight();
		double y = d.cy() - lineH * lines.length / 2 + lineH * 0.8;
		for (String line : lines) {
			double w = new Text(line) {{ setFont(f); }}.getLayoutBounds().getWidth();
			g.fillText(line, d.cx() - w / 2, y);
			y += lineH;
		}
	}
}
