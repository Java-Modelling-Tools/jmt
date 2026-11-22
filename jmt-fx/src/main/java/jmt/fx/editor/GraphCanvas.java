package jmt.fx.editor;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;

import jmt.fx.editor.GraphDocument.Connection;
import jmt.fx.editor.GraphDocument.Station;

/** Draws a document: a 20 px grid, arrows between stations, and the stations; forwards the mouse to {@link EditorState}. */
final class GraphCanvas extends Canvas {

	static final int GRID = 20;
	private static final Color SELECTED = Color.rgb(0, 100, 220);

	private final GraphDocument doc;
	private final EditorState state;
	private final Runnable changed;

	GraphCanvas(GraphDocument doc, EditorState state, Runnable changed) {
		this.doc = doc;
		this.state = state;
		this.changed = changed;
		setId("canvas");
		setOnMousePressed(e -> {
			state.press(e.getX(), e.getY());
			if (e.getClickCount() == 2 && state.tool() == EditorState.Tool.SELECT && state.selectedStation() != null) {
				askName(state.selectedStation());
			}
			refresh();
		});
		setOnMouseDragged(e -> {
			state.drag(e.getX(), e.getY());
			refresh();
		});
		setOnMouseReleased(e -> {
			state.release();
			refresh();
		});
		refresh();
	}

	private void askName(Object key) {
		for (Station s : doc.stations()) {
			if (s.key().equals(key)) {
				ParamDialogs.station(doc, state, s);
			}
		}
	}

	/** Redraws, grows the canvas to hold every station, and tells the owner that the document may have changed. */
	void refresh() {
		double w = 1200, h = 800;
		for (Station s : doc.stations()) {
			w = Math.max(w, s.x() + 200);
			h = Math.max(h, s.y() + 200);
		}
		if (w != getWidth() || h != getHeight()) {
			setWidth(w);
			setHeight(h);
		}
		paint();
		changed.run();
	}

	private void paint() {
		GraphicsContext g = getGraphicsContext2D();
		g.setFill(Color.WHITE);
		g.fillRect(0, 0, getWidth(), getHeight());
		g.setStroke(Color.rgb(235, 235, 235));
		g.setLineWidth(1);
		for (double x = 0; x < getWidth(); x += GRID) {
			g.strokeLine(x + 0.5, 0, x + 0.5, getHeight());
		}
		for (double y = 0; y < getHeight(); y += GRID) {
			g.strokeLine(0, y + 0.5, getWidth(), y + 0.5);
		}
		for (Connection c : doc.connections()) {
			double[] l = state.edgeLine(c);
			boolean sel = c.equals(state.selectedEdge());
			g.setStroke(sel ? SELECTED : Color.rgb(90, 90, 90));
			g.setFill(sel ? SELECTED : Color.rgb(90, 90, 90));
			g.setLineWidth(sel ? 2.5 : 1.5);
			g.strokeLine(l[0], l[1], l[2], l[3]);
			arrowHead(g, l);
		}
		g.setFont(Font.font("Arial", 12));
		g.setTextAlign(TextAlignment.CENTER);
		for (Station s : doc.stations()) {
			double w = StationShapes.width(s.type()), h = StationShapes.height(s.type());
			boolean sel = s.key().equals(state.selectedStation());
			javafx.scene.image.Image icon = StationShapes.icon(s.type());
			if (icon != null) {
				g.drawImage(icon, s.x() + (w - h) / 2, s.y(), h, h); // the cell images are square
			} else {
				g.setFill(StationShapes.fill(s.type()));
				g.fillRoundRect(s.x(), s.y(), w, h, 10, 10);
			}
			boolean marked = sel || s.key().equals(state.connectFrom());
			if (icon == null || marked) {
				g.setStroke(sel ? SELECTED : s.key().equals(state.connectFrom()) ? Color.ORANGE : Color.GRAY);
				g.setLineWidth(marked ? 3 : 1);
				g.strokeRoundRect(s.x(), s.y(), w, h, 10, 10);
			}
			g.setFill(Color.BLACK);
			if (icon == null) {
				g.fillText(s.type(), s.x() + w / 2, s.y() + h / 2 + 4);
			}
			g.fillText(s.name(), s.x() + w / 2, s.y() + h + 14);
		}
	}

	private static void arrowHead(GraphicsContext g, double[] l) {
		double angle = Math.atan2(l[3] - l[1], l[2] - l[0]);
		double a = Math.toRadians(25), len = 11;
		g.fillPolygon(new double[] { l[2], l[2] - len * Math.cos(angle - a), l[2] - len * Math.cos(angle + a) },
				new double[] { l[3], l[3] - len * Math.sin(angle - a), l[3] - len * Math.sin(angle + a) }, 3);
	}
}
