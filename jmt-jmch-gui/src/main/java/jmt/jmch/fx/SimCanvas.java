package jmt.jmch.fx;

import java.util.List;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;
import javafx.scene.text.TextAlignment;

/** Draws a {@link QueueModel}: source, optional router, the stations with their queue places and servers, and the sink. */
final class SimCanvas extends Canvas {
	private static final double SLOT = 34;
	private QueueModel model;
	private double meanDemand = 1;

	SimCanvas() {
		super(780, 280);
		setId("sim-canvas");
		draw();
	}

	void setModel(QueueModel m, double meanDemand) {
		this.model = m;
		this.meanDemand = Math.max(1e-9, meanDemand);
		draw();
	}

	void draw() {
		GraphicsContext g = getGraphicsContext2D();
		g.setFill(Color.WHITE);
		g.fillRect(0, 0, getWidth(), getHeight());
		g.setTextAlign(TextAlignment.CENTER);
		if (model == null) {
			g.setFill(Color.GRAY);
			g.fillText("Set the parameters and press Play", getWidth() / 2, getHeight() / 2);
			return;
		}
		boolean routed = model.routing != QueueModel.Routing.NONE;
		int rows = model.stations.size();
		double rowH = routed ? 80 : 0;
		double midY = getHeight() / 2 - 10;
		double sourceX = 50, routerX = 150;
		double places = QueueModel.QUEUE_PLACES;
		double queueRight = routed ? 470 : 400;
		double serverX = queueRight + 40;
		double sinkX = getWidth() - 50;

		box(g, sourceX, midY, "Source");
		if (routed) {
			box(g, routerX, midY, model.routing == QueueModel.Routing.JSQ ? "JSQ" : model.routing == QueueModel.Routing.RR ? "RR" : "Prob.");
			arrow(g, sourceX + 28, midY, routerX - 28, midY);
		}
		for (int r = 0; r < rows; r++) {
			QueueModel.Station st = model.stations.get(r);
			double y = routed ? midY + (r - 1) * rowH : midY;
			double x0 = routed ? routerX + 28 : sourceX + 28;
			double qLeft = queueRight - places * SLOT;
			arrow(g, x0, routed ? midY : y, qLeft, y);
			g.setStroke(Color.DARKGRAY);
			g.setLineWidth(1);
			for (int i = 0; i < places; i++) {
				g.strokeRect(qLeft + i * SLOT, y - SLOT / 2, SLOT, SLOT);
			}
			// the head of the queue is next to the servers
			for (int i = 0; i < st.waiting.size() && i < places; i++) {
				job(g, st.waiting.get(i), queueRight - (i + 0.5) * SLOT, y, false);
			}
			int shown = model.policy == QueueModel.Policy.PS ? Math.max(st.serving.size(), 1) : model.servers;
			double colH = shown * SLOT;
			for (int i = 0; i < shown; i++) {
				double sy = y - colH / 2 + (i + 0.5) * SLOT;
				g.setStroke(Color.GRAY);
				g.strokeOval(serverX - SLOT / 2, sy - SLOT / 2, SLOT, SLOT);
				if (i < st.serving.size()) {
					job(g, st.serving.get(i), serverX, sy, true);
				}
			}
			g.setStroke(Color.BLACK);
			g.strokeLine(serverX + SLOT / 2, y, sinkX - 28, y);
			if (routed) {
				g.strokeLine(sinkX - 28, y, sinkX - 28, midY);
			}
			g.setFill(Color.GRAY);
			g.fillText(st.total() + (model.capacity == Integer.MAX_VALUE ? "" : "/" + model.capacity), (qLeft + queueRight) / 2, y + SLOT / 2 + 14);
		}
		if (routed) {
			arrow(g, sinkX - 28, midY, sinkX - 20, midY);
		}
		box(g, sinkX, midY, "Sink");
		g.setFill(Color.DIMGRAY);
		g.setTextAlign(TextAlignment.LEFT);
		g.fillText(String.format("t = %.2f   generated %d   completed %d   dropped %d   %s", model.now(), model.generated(), model.completed(), model.dropped(),
				model.lastEvent), 10, getHeight() - 8);
	}

	private void box(GraphicsContext g, double x, double y, String text) {
		g.setStroke(Color.BLACK);
		g.setFill(Color.LIGHTSTEELBLUE);
		g.fillRoundRect(x - 28, y - 18, 56, 36, 8, 8);
		g.strokeRoundRect(x - 28, y - 18, 56, 36, 8, 8);
		g.setFill(Color.BLACK);
		g.setTextAlign(TextAlignment.CENTER);
		g.fillText(text, x, y + 4);
	}

	private void arrow(GraphicsContext g, double x1, double y1, double x2, double y2) {
		g.setStroke(Color.BLACK);
		g.setLineWidth(1);
		g.strokeLine(x1, y1, x2, y2);
		double a = Math.atan2(y2 - y1, x2 - x1);
		g.strokeLine(x2, y2, x2 - 7 * Math.cos(a - 0.4), y2 - 7 * Math.sin(a - 0.4));
		g.strokeLine(x2, y2, x2 - 7 * Math.cos(a + 0.4), y2 - 7 * Math.sin(a + 0.4));
	}

	/** Green jobs need little service, red ones a lot. */
	private void job(GraphicsContext g, QueueModel.Job j, double x, double y, boolean inService) {
		double t = Math.min(1, j.demand / (3 * meanDemand));
		Color c = Color.hsb(120 * (1 - t), 0.8, 0.9);
		double r = 13;
		g.setFill(c);
		g.fillOval(x - r, y - r, 2 * r, 2 * r);
		g.setStroke(Color.BLACK);
		g.setLineWidth(1);
		g.strokeOval(x - r, y - r, 2 * r, 2 * r);
		if (inService) {
			double done = j.demand <= 0 ? 1 : 1 - j.remaining / j.demand;
			g.setStroke(Color.BLACK);
			g.setLineWidth(3);
			g.strokeArc(x - r - 3, y - r - 3, 2 * r + 6, 2 * r + 6, 90, -360 * done, ArcType.OPEN);
			g.setLineWidth(1);
		}
		g.setFill(Color.BLACK);
		g.setTextAlign(TextAlignment.CENTER);
		g.fillText(String.valueOf(j.id), x, y + 4);
	}

	static List<String> describe() {
		return List.of("Green jobs are short, red jobs are long. The ring around a job in service shows its progress.");
	}
}
