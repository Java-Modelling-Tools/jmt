package jmt.jmch.fx;

import java.util.ArrayList;
import java.util.List;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.TextAlignment;

import jmt.jmarkov.Queues.MM1Logic;
import jmt.jmarkov.Queues.MM1dLogic;
import jmt.jmarkov.Queues.MMNLogic;
import jmt.jmarkov.Queues.MMNdLogic;
import jmt.jmarkov.Queues.QueueLogic;
import jmt.jmch.fx.JmchWindow.Row;
import jmt.jmch.fx.QueueModel.Dist;
import jmt.jmch.fx.QueueModel.Kind;
import jmt.jmch.fx.QueueModel.Policy;
import jmt.jmch.fx.QueueModel.Routing;

/** An M/M/1, M/M/1/k, M/M/c or M/M/c/k queue: its state probabilities and measures, the state diagram, and a live simulation of it. */
final class MarkovPane extends BorderPane implements JmchWindow.Stoppable {
	private static final int SHOWN = 12;
	private final boolean multi, finite;
	private final Slider lambda = JmchWindow.slider(0.05, 5, 0.5), serviceTime = JmchWindow.slider(0.05, 3, 1.0);
	private final Spinner<Integer> servers = JmchWindow.intSpinner(1, 10, 2), capacity = JmchWindow.intSpinner(1, 100, 6);
	private final Label lambdaLabel = new Label(), serviceLabel = new Label(), metrics = new Label(), warning = new Label();
	private final BarChart<String, Number> chart;
	private final Canvas diagram = new Canvas(860, 120);
	private final SimCanvas canvas = new SimCanvas();
	private final JmchWindow.Player player;

	MarkovPane(String kind, ObservableList<Row> unused) {
		multi = kind.equals("mmc") || kind.equals("mmck");
		finite = kind.equals("mm1k") || kind.equals("mmck");
		lambda.setId("lambda");
		serviceTime.setId("service-time");
		servers.setId("servers");
		capacity.setId("capacity");
		metrics.setId("metrics");
		CategoryAxis x = new CategoryAxis();
		x.setLabel("Number of jobs in the system");
		NumberAxis y = new NumberAxis(0, 1, 0.1);
		y.setLabel("Probability");
		chart = new BarChart<>(x, y);
		chart.setId("chart");
		chart.setAnimated(false);
		chart.setPrefHeight(260);
		VBox params = new VBox(8, new Label("Arrival rate (jobs per second)"), lambda, lambdaLabel, new Label("Service time (seconds)"), serviceTime, serviceLabel);
		if (multi) {
			params.getChildren().add(JmchWindow.labelled("Servers", servers));
		}
		if (finite) {
			params.getChildren().add(JmchWindow.labelled("Capacity k", capacity));
		}
		warning.setStyle("-fx-text-fill: firebrick;");
		warning.setWrapText(true);
		params.getChildren().addAll(metrics, warning);
		params.setPadding(new Insets(8));
		params.setPrefWidth(300);
		lambda.valueProperty().addListener((o, a, b) -> refresh());
		serviceTime.valueProperty().addListener((o, a, b) -> refresh());
		servers.valueProperty().addListener((o, a, b) -> {
			if (finite && capacity.getValue() < b) {
				capacity.getValueFactory().setValue(b);
			}
			refresh();
		});
		capacity.valueProperty().addListener((o, a, b) -> {
			if (multi && b < servers.getValue()) {
				capacity.getValueFactory().setValue(servers.getValue());
			}
			refresh();
		});
		player = new JmchWindow.Player(this::createModel, this::redraw, () -> params.setDisable(true), () -> {
		}, () -> {
			params.setDisable(false);
			canvas.setModel(null, 1);
			refresh();
		});
		VBox center = new VBox(6, player.bar, canvas, chart, diagram);
		center.setPadding(new Insets(8));
		setLeft(params);
		setCenter(new javafx.scene.control.ScrollPane(center));
		refresh();
	}

	private int c() {
		return multi ? servers.getValue() : 1;
	}

	private QueueLogic logic() {
		double l = lambda.getValue(), s = serviceTime.getValue();
		if (multi) {
			return finite ? new MMNdLogic(l, s, c(), Math.max(capacity.getValue() - c(), 0)) : new MMNLogic(l, s, c());
		}
		return finite ? new MM1dLogic(l, s, capacity.getValue()) : new MM1Logic(l, s);
	}

	private int totalCapacity() {
		return finite ? capacity.getValue() : Integer.MAX_VALUE / 2;
	}

	private QueueModel createModel() {
		QueueModel m = new QueueModel(Policy.FCFS, Routing.NONE, c(), null, new Dist(Kind.EXPONENTIAL, 1 / lambda.getValue(), 1),
				new Dist(Kind.EXPONENTIAL, serviceTime.getValue(), 1), Integer.MAX_VALUE, System.nanoTime(), totalCapacity());
		canvas.setModel(m, serviceTime.getValue());
		return m;
	}

	/** Theoretical probabilities of states 0..n; null when the queue is not ergodic. */
	private double[] probabilities(int n) {
		QueueLogic q = logic();
		double[] p = new double[n + 1];
		try {
			for (int i = 0; i <= n; i++) {
				p[i] = q.getStatusProbability(i);
			}
			return p;
		} catch (Exception e) {
			return null;
		}
	}

	private void refresh() {
		lambdaLabel.setText(String.format("lambda = %.3f jobs/s", lambda.getValue()));
		serviceLabel.setText(String.format("S = %.3f s    (service rate %.3f per server)", serviceTime.getValue(), 1 / serviceTime.getValue()));
		QueueLogic q = logic();
		try {
			metrics.setText(String.format("Utilization: %.4f%nThroughput: %.4f jobs/s%nMean number of jobs: %.4f%nResponse time: %.4f s", q.utilization(),
					q.throughput(), q.mediaJobs(), q.responseTime()));
			warning.setText("");
		} catch (Exception e) {
			metrics.setText("");
			warning.setText("The queue is not ergodic (utilization of 1 or more): there is no steady state.");
		}
		redraw();
	}

	private void redraw() {
		int n = finite ? Math.min(capacity.getValue(), SHOWN * 2) : SHOWN;
		double[] p = probabilities(n);
		chart.getData().clear();
		if (p != null) {
			XYChart.Series<String, Number> theory = new XYChart.Series<>();
			theory.setName("Theory");
			for (int i = 0; i <= n; i++) {
				theory.getData().add(new XYChart.Data<>(String.valueOf(i), p[i]));
			}
			chart.getData().add(theory);
		}
		if (player.model != null) {
			List<Double> t = player.model.stateTime;
			double total = t.stream().mapToDouble(Double::doubleValue).sum();
			if (total > 0) {
				XYChart.Series<String, Number> sim = new XYChart.Series<>();
				sim.setName("Simulation");
				for (int i = 0; i <= n; i++) {
					sim.getData().add(new XYChart.Data<>(String.valueOf(i), i < t.size() ? t.get(i) / total : 0));
				}
				chart.getData().add(sim);
			}
		}
		drawDiagram(p, Math.min(n, 8));
		canvas.draw();
	}

	private void drawDiagram(double[] p, int n) {
		GraphicsContext g = diagram.getGraphicsContext2D();
		g.setFill(Color.WHITE);
		g.fillRect(0, 0, diagram.getWidth(), diagram.getHeight());
		g.setTextAlign(TextAlignment.CENTER);
		double step = (diagram.getWidth() - 60) / (n + 1), y = 60, r = 20;
		for (int i = 0; i <= n; i++) {
			double cx = 40 + i * step;
			g.setStroke(Color.BLACK);
			g.setFill(Color.hsb(210, p == null ? 0 : Math.min(1, p[i] * 2), 1));
			g.fillOval(cx - r, y - r, 2 * r, 2 * r);
			g.strokeOval(cx - r, y - r, 2 * r, 2 * r);
			g.setFill(Color.BLACK);
			g.fillText(String.valueOf(i), cx, y + 4);
			if (p != null) {
				g.fillText(String.format("%.3f", p[i]), cx, y + r + 14);
			}
			if (i < n) {
				boolean last = finite && i + 1 > capacity.getValue();
				if (!last) {
					g.strokeLine(cx + r, y - 6, cx + step - r, y - 6);
					g.fillText(String.format("%.2f", lambda.getValue()), cx + step / 2, y - 12);
					g.strokeLine(cx + step - r, y + 6, cx + r, y + 6);
					g.fillText(String.format("%.2f", Math.min(i + 1, c()) / serviceTime.getValue()), cx + step / 2, y + 20);
				}
			}
		}
	}

	@Override
	public void stop() {
		player.stop();
	}

	JmchWindow.Player playerForTest() {
		return player;
	}

	List<String> metricsForTest() {
		return new ArrayList<>(List.of(metrics.getText().split("\n")));
	}
}
