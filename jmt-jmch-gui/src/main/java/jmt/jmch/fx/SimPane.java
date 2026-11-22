package jmt.jmch.fx;

import java.util.List;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import jmt.jmch.Constants;
import jmt.jmch.fx.JmchWindow.Row;
import jmt.jmch.fx.QueueModel.Dist;
import jmt.jmch.fx.QueueModel.Kind;
import jmt.jmch.fx.QueueModel.Policy;
import jmt.jmch.fx.QueueModel.Routing;
import jmt.jmch.simulation.Simulation;
import jmt.jmch.simulation.SimulationFactory;
import jmt.jmch.simulation.SimulationType;

/** The animation of one scheduling or routing policy, with its parameters and live measures. */
final class SimPane extends BorderPane implements JmchWindow.Stoppable {
	private Simulation simulation;
	private final ObservableList<Row> rows;
	private final SimCanvas canvas = new SimCanvas();
	private final Label measures = new Label();
	private final VBox params = new VBox(8);
	private JmchWindow.Player player;
	private final boolean routed;
	private Dist service = new Dist(Kind.EXPONENTIAL, 1.0, 1), arrival = new Dist(Kind.EXPONENTIAL, 1.0, 1);
	private final Spinner<Integer> servers = JmchWindow.intSpinner(1, 10, 1), maxJobs = JmchWindow.intSpinner(1, 10_000_000, 20),
			seed = JmchWindow.intSpinner(1, Integer.MAX_VALUE, 23000);
	private final Spinner<Double> p1 = new Spinner<>(0.0, 1.0, 0.5, 0.05), p2 = new Spinner<>(0.0, 1.0, 0.3, 0.05);
	private final Slider utilization;
	private final Label rho = new Label();
	private final ChoiceBox<String> policy = new ChoiceBox<>();

	SimPane(Simulation sim, ObservableList<Row> rows) {
		this.simulation = sim;
		this.rows = rows;
		this.routed = sim.getType() == SimulationType.ROUTING;
		utilization = JmchWindow.slider(0.05, 1.0, routed && Constants.PROBABILISTIC.equals(sim.getName()) ? 0.5 : 1.0);
		utilization.setId("utilization");
		utilization.valueProperty().addListener((o, a, b) -> updateRho());
		servers.valueProperty().addListener((o, a, b) -> updateRho());

		Label description = new Label(sim.getName() + ": " + sim.getDescription().replaceAll("<[^>]*>", ""));
		description.setWrapText(true);
		description.setPrefWidth(280);
		params.getChildren().add(description);
		if (sim.getType() == SimulationType.NON_PREEMPTIVE) {
			policy.getItems().setAll(Constants.FCFS, Constants.LCFS, Constants.SJF, Constants.LJF);
			policy.setValue(sim.getName());
			policy.setId("policy");
			policy.valueProperty().addListener((o, a, b) -> {
				simulation = SimulationFactory.createSimulation(SimulationType.NON_PREEMPTIVE, b);
				description.setText(simulation.getName() + ": " + simulation.getDescription().replaceAll("<[^>]*>", ""));
			});
			params.getChildren().add(JmchWindow.labelled("Policy", policy));
		}
		if (!routed) {
			servers.setId("servers");
			params.getChildren().add(JmchWindow.labelled("Servers", servers));
		}
		if (routed && Constants.PROBABILISTIC.equals(sim.getName())) {
			p1.setEditable(true);
			p2.setEditable(true);
			p1.setPrefWidth(80);
			p2.setPrefWidth(80);
			Label p3 = new Label();
			Runnable check = () -> {
				double v = 1 - p1.getValue() - p2.getValue();
				p3.setText(String.format("p3 = %.2f", v));
				player.play.setDisable(v < -1e-9);
			};
			p1.valueProperty().addListener((o, a, b) -> check.run());
			p2.valueProperty().addListener((o, a, b) -> check.run());
			params.getChildren().addAll(JmchWindow.labelled("p1", p1), JmchWindow.labelled("p2", p2), p3);
			Platform.runLater(check);
		}
		Button arrivalButton = new Button("Inter-arrival time: " + arrival + "..."), serviceButton = new Button("Service time: " + service + "...");
		arrivalButton.setId("arrival");
		serviceButton.setId("service");
		arrivalButton.setOnAction(e -> {
			arrival = JmchWindow.askDistribution("Inter-arrival time", arrival, false);
			arrivalButton.setText("Inter-arrival time: " + arrival + "...");
		});
		serviceButton.setOnAction(e -> {
			service = JmchWindow.askDistribution("Service time", service, true);
			serviceButton.setText("Service time: " + service + "...");
			updateRho();
		});
		params.getChildren().addAll(arrivalButton, serviceButton, new Label("Utilization (arrival rate x service time)"), utilization, rho,
				JmchWindow.labelled("Max jobs", maxJobs), JmchWindow.labelled("Seed", seed));
		updateRho();
		params.setPadding(new Insets(8));
		params.setPrefWidth(300);

		player = new JmchWindow.Player(this::createModel, canvas::draw, this::started, this::finished, () -> {
			params.setDisable(false);
			canvas.setModel(null, 1);
			measures.setText("");
		});
		measures.setId("measures");
		VBox center = new VBox(8, player.bar, canvas, measures, new Label(SimCanvas.describe().get(0)),
				new Label(Constants.HELP_ANIMATION));
		center.setPadding(new Insets(8));
		setLeft(params);
		setCenter(center);
		// queue measures update on every frame
		new javafx.animation.AnimationTimer() {
			@Override
			public void handle(long now) {
				if (player.model != null) {
					measures.setText(String.format("R = %.4f    Q (waiting) = %.4f    X = %.4f    N = %.4f", player.model.responseTime(), player.model.queueTime(),
							player.model.throughput(), player.model.customers()));
				}
			}
		}.start();
		canvas.setModel(null, 1);
	}

	private void updateRho() {
		rho.setText(String.format("rho = %.2f   (arrival rate %.3f)", utilization.getValue(), arrivalRate()));
	}

	private double arrivalRate() {
		double s = service.mean();
		return utilization.getValue() * (routed ? 3 : servers.getValue()) / s;
	}

	private Policy policy() {
		return Policy.valueOf(simulation.getName().equals(Constants.PS) ? "PS" : routed ? "FCFS" : simulation.getName());
	}

	private Routing routing() {
		if (!routed) {
			return Routing.NONE;
		}
		return switch (simulation.getName()) {
		case Constants.RR -> Routing.RR;
		case Constants.JSQ -> Routing.JSQ;
		default -> Routing.PROBABILITIES;
		};
	}

	private double[] probabilities() {
		return new double[] { p1.getValue(), p2.getValue(), Math.max(0, 1 - p1.getValue() - p2.getValue()) };
	}

	private Dist arrivalDist() {
		return new Dist(arrival.kind(), 1 / arrivalRate(), arrival.c());
	}

	private QueueModel createModel() {
		QueueModel m = new QueueModel(policy(), routing(), servers.getValue(), probabilities(), arrivalDist(), service, maxJobs.getValue(), seed.getValue());
		canvas.setModel(m, service.mean());
		return m;
	}

	private int reachableQueues() {
		if (!routed) {
			return 1;
		}
		if (routing() != Routing.PROBABILITIES) {
			return 3;
		}
		int n = 0;
		for (double p : probabilities()) {
			n += p > 0 ? 1 : 0;
		}
		return n;
	}

	/** Disables the parameters and starts the same model on the JMT engine for the JSIM line of the results. */
	private void started() {
		params.setDisable(true);
		Simulation sim = simulation;
		Dist a = arrivalDist(), s = service;
		int c = routed ? 1 : servers.getValue();
		double[] prob = routed && routing() == Routing.PROBABILITIES ? probabilities() : null;
		long sd = seed.getValue();
		int queues = reachableQueues();
		double lambda = arrivalRate();
		Thread t = new Thread(() -> {
			try {
				JsimRun.Result r = JsimRun.run(sim, a, s, c, prob, sd);
				Platform.runLater(() -> rows.add(new Row("JSIM", sim.getName(), a.toString(), lambda, s.toString(), c, s.mean(), queues, r.response(),
						r.throughput(), r.customers(), r.queueTime())));
			} catch (Exception e) {
				Platform.runLater(() -> rows.add(new Row("JSIM", sim.getName(), "error: " + e.getMessage(), lambda, s.toString(), c, s.mean(), queues, Double.NaN,
						Double.NaN, Double.NaN, Double.NaN)));
			}
		}, "jmch-jsim");
		t.setDaemon(true);
		t.start();
	}

	private void finished() {
		QueueModel m = player.model;
		rows.add(new Row("ANIM", simulation.getName(), arrival.toString(), arrivalRate(), service.toString(), m.servers, service.mean(), reachableQueues(),
				m.responseTime(), m.throughput(), m.customers(), m.queueTime()));
	}

	@Override
	public void stop() {
		player.stop();
	}

	List<Row> rowsForTest() {
		return List.copyOf(rows);
	}

	JmchWindow.Player playerForTest() {
		return player;
	}
}
