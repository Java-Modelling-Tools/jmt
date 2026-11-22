package jmt.fx;

import java.util.Random;

import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.ArcType;

import jmt.fx.QnAnimationModel.Job;
import jmt.fx.QnAnimationModel.Link;
import jmt.fx.QnAnimationModel.Pt;
import jmt.fx.QnAnimationModel.Station;

/** Paints a {@link QnAnimationModel} about 30 times a second while it is started: queues, spinning CPUs and moving jobs. */
public final class QnAnimationView extends Canvas {

	private static final Color[] STATION_COLORS = { Color.rgb(255, 0, 0, 0.59), Color.rgb(0, 255, 0, 0.59), Color.rgb(0, 0, 0, 0.59),
			Color.rgb(255, 255, 0, 0.59), Color.rgb(0, 0, 255, 0.59) };
	private static final int JOB_LENGTH = 6;
	private static final long FRAME_NANOS = 33_000_000L;

	private final QnAnimationModel model;
	private final double[] cpuPhase, queuePhase;
	private final int[] colorPhase;
	private final AnimationTimer timer;
	private long lastFrame;

	public QnAnimationView() {
		super(200, 120);
		Random r = new Random();
		model = new QnAnimationModel(r, System.currentTimeMillis());
		int n = model.stations.size();
		cpuPhase = new double[n];
		queuePhase = new double[n];
		colorPhase = new int[n];
		for (int i = 0; i < n; i++) {
			cpuPhase[i] = r.nextDouble() * 360;
			queuePhase[i] = r.nextDouble() * 16;
			colorPhase[i] = r.nextInt(STATION_COLORS.length);
		}
		timer = new AnimationTimer() {
			@Override
			public void handle(long now) {
				if (now - lastFrame >= FRAME_NANOS) {
					lastFrame = now;
					model.step(System.currentTimeMillis());
					paint();
				}
			}
		};
		paint();
	}

	public void start() {
		timer.start();
	}

	public void stop() {
		timer.stop();
	}

	private void paint() {
		GraphicsContext g = getGraphicsContext2D();
		g.clearRect(0, 0, getWidth(), getHeight());
		g.setStroke(Color.rgb(150, 150, 150));
		g.setFill(Color.rgb(150, 150, 150));
		g.setLineWidth(1);
		for (Link l : model.links) {
			for (int i = 0; i + 1 < l.points.size(); i++) {
				Pt a = l.points.get(i), b = l.points.get(i + 1);
				g.strokeLine(a.x(), a.y(), b.x(), b.y());
			}
			Pt e = l.points.get(l.points.size() - 1);
			g.fillPolygon(new double[] { e.x(), e.x() - 4, e.x() - 4 }, new double[] { e.y(), e.y() - 3, e.y() + 3 }, 3);
		}
		for (int i = 0; i < model.stations.size(); i++) {
			paintStation(g, i, model.stations.get(i));
		}
		for (Job j : model.jobs) {
			if (j.visible()) {
				int[] c = QnAnimationModel.JOB_COLORS[j.colorIndex];
				g.setFill(Color.rgb(c[0], c[1], c[2], 0.75));
				g.fillOval(j.position.x() - 3, j.position.y() - 3, 6, 6);
			}
		}
	}

	private void paintStation(GraphicsContext g, int i, Station s) {
		double x = s.center.x() - 20, y = s.center.y() - 10, w = 40, h = 20;
		// queue: coloured job slots sliding towards the CPU
		queuePhase[i] += 1;
		if (queuePhase[i] > JOB_LENGTH) {
			queuePhase[i] -= JOB_LENGTH;
			colorPhase[i] = (colorPhase[i] + STATION_COLORS.length - 1) % STATION_COLORS.length;
		}
		double turn = w - h * 4 / 5, qHeight = h * 4 / 5, yOffs = (h - qHeight) / 2;
		int col = colorPhase[i];
		for (int k = 0, offsX = (int) queuePhase[i]; offsX <= turn + queuePhase[i]; k++, col = (col + 1) % STATION_COLORS.length, offsX += JOB_LENGTH) {
			g.setFill(STATION_COLORS[col]);
			int offs = k == 0 ? 0 : offsX - JOB_LENGTH;
			g.fillRect(x + offs, y + yOffs, offsX - offs, qHeight);
		}
		// CPU: a spinning wheel of coloured sectors
		cpuPhase[i] = (cpuPhase[i] - 6) % 360;
		g.setFill(Color.WHITE);
		g.fillOval(x + w - h + 1, y + 1, h - 2, h - 2);
		int turns = STATION_COLORS.length;
		for (int k = 0; k < turns; k++) {
			g.setFill(STATION_COLORS[k]);
			g.fillArc(x + w - h, y, h, h, cpuPhase[i] + k * 360.0 / turns, 360.0 / turns, ArcType.ROUND);
		}
		// light/dark edge shading
		g.setStroke(Color.rgb(255, 255, 255, 0.7));
		g.strokeLine(x + 0.5, y + h - yOffs, x + 0.5, y + yOffs);
		g.strokeLine(x + 0.5, y + yOffs + 0.5, x + turn, y + yOffs + 0.5);
		g.setStroke(Color.rgb(0, 0, 0, 0.5));
		g.strokeLine(x, y + h - yOffs - 0.5, x + turn, y + h - yOffs - 0.5);
		g.strokeLine(x + turn, y + h - yOffs, x + turn, y + yOffs);
	}
}
