package jmt.jmch.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import javafx.animation.AnimationTimer;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import jmt.jmch.Constants;
import jmt.jmch.fx.QueueModel.Dist;
import jmt.jmch.fx.QueueModel.Kind;
import jmt.jmch.fx.QueueModel.Policy;
import jmt.jmch.fx.QueueModel.Routing;
import jmt.jmch.simulation.Simulation;
import jmt.jmch.simulation.SimulationFactory;
import jmt.jmch.simulation.SimulationType;

/** JavaFX JMCH: animated scheduling and routing policies, compared with the JMT engine, and Markov chain queues. */
public final class JmchWindow {
	private final Stage stage = new Stage();
	private final TabPane tabs = new TabPane();
	private final ObservableList<Row> rows = FXCollections.observableArrayList();
	private Tab simulationTab;

	/** One line of the results table. */
	record Row(String type, String algorithm, String arrival, double lambda, String service, int servers, double serviceMean, int queues, double response,
			double throughput, double customers, double queueTime) {
	}

	public static Stage show() {
		return new JmchWindow().stage;
	}

	JmchWindow() {
		stage.setTitle("JMCH (JavaFX preview)");
		tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
		Tab main = new Tab("Main", mainPanel());
		main.setId("tab-main");
		simulationTab = new Tab("Simulation");
		simulationTab.setId("tab-simulation");
		simulationTab.setDisable(true);
		Tab results = new Tab("Results", resultsPanel());
		results.setId("tab-results");
		tabs.getTabs().addAll(main, simulationTab, results);
		stage.setScene(new Scene(tabs, 1000, 640));
		stage.show();
	}

	// ---- main panel

	private Node mainPanel() {
		VBox box = new VBox(14);
		box.setPadding(new Insets(14));
		box.getChildren().add(new Label("Choose a scheduling policy or a routing policy to animate, or a Markov chain queue."));
		box.getChildren().add(group("Non-preemptive scheduling", SimulationType.NON_PREEMPTIVE, new String[] { Constants.FCFS, Constants.LCFS, Constants.SJF, Constants.LJF }));
		box.getChildren().add(group("Processor sharing", SimulationType.PROCESSOR_SHARING, new String[] { Constants.PS }));
		box.getChildren().add(group("Routing", SimulationType.ROUTING, new String[] { Constants.RR, Constants.PROBABILISTIC, Constants.JSQ }));
		FlowPane markov = new FlowPane(8, 8);
		String[] kinds = { "mm1", "mm1k", "mmc", "mmck" };
		for (int i = 0; i < kinds.length; i++) {
			String kind = kinds[i];
			Button b = new Button(new String[] { "M/M/1", "M/M/1/k", "M/M/c", "M/M/c/k" }[i]);
			b.setId("markov-" + kind);
			b.setTooltip(new javafx.scene.control.Tooltip(Constants.MARKOV_TOOLTIPS[i]));
			b.setOnAction(e -> open(new MarkovPane(kind, rows)));
			markov.getChildren().add(b);
		}
		box.getChildren().add(new VBox(6, bold("Markov chains"), markov));
		return box;
	}

	private Node group(String title, SimulationType type, String[] algorithms) {
		FlowPane buttons = new FlowPane(8, 8);
		for (String a : algorithms) {
			Button b = new Button(a);
			b.setId("policy-" + a.toLowerCase());
			Simulation sim = SimulationFactory.createSimulation(type, a);
			b.setTooltip(new javafx.scene.control.Tooltip(sim.getDescription().replaceAll("<[^>]*>", "")));
			b.setOnAction(e -> open(new SimPane(sim, rows)));
			buttons.getChildren().add(b);
		}
		return new VBox(6, bold(title), buttons);
	}

	private static Label bold(String text) {
		Label l = new Label(text);
		l.setStyle("-fx-font-weight: bold;");
		return l;
	}

	private void open(Node content) {
		if (content instanceof Stoppable s && simulationTab.getContent() instanceof Stoppable old) {
			old.stop();
		}
		rows.clear();
		simulationTab.setContent(content);
		simulationTab.setDisable(false);
		tabs.getSelectionModel().select(simulationTab);
	}

	/** A pane with a running animation that must be stopped when it is replaced. */
	interface Stoppable {
		void stop();
	}

	// ---- results

	private Node resultsPanel() {
		TableView<Row> t = new TableView<>(rows);
		t.setId("results");
		add(t, "Type", 70, r -> r.type());
		add(t, "Policy", 110, r -> r.algorithm());
		add(t, "Inter-arrival", 110, r -> r.arrival());
		add(t, "Arrival rate", 90, r -> String.format("%.4f", r.lambda()));
		add(t, "Service", 110, r -> r.service());
		add(t, "Servers", 60, r -> String.valueOf(r.servers()));
		add(t, "Service mean", 90, r -> String.format("%.4f", r.serviceMean()));
		add(t, "Queues", 60, r -> String.valueOf(r.queues()));
		add(t, "R", 90, r -> String.format("%.4f", r.response()));
		add(t, "X", 90, r -> String.format("%.4f", r.throughput()));
		add(t, "N", 90, r -> String.format("%.4f", r.customers()));
		add(t, "Queue time", 90, r -> String.format("%.4f", r.queueTime()));
		Label intro = new Label("Results of the runs in order. ANIM is the animation, JSIM the same model run by the JMT simulation engine. "
				+ "R: response time, X: throughput, N: number of customers.");
		intro.setWrapText(true);
		BorderPane p = new BorderPane(t);
		p.setTop(intro);
		BorderPane.setMargin(intro, new Insets(8));
		return p;
	}

	private static void add(TableView<Row> t, String title, double width, java.util.function.Function<Row, String> f) {
		TableColumn<Row, String> c = new TableColumn<>(title);
		c.setPrefWidth(width);
		c.setCellValueFactory(cell -> new SimpleStringProperty(f.apply(cell.getValue())));
		t.getColumns().add(c);
	}

	// ---- distribution dialog

	static Dist askDistribution(String title, Dist current, boolean withMean) {
		ChoiceBox<Kind> kind = new ChoiceBox<>(FXCollections.observableArrayList(Kind.values()));
		kind.setValue(current.kind());
		TextField mean = new TextField(String.valueOf(current.mean())), c = new TextField(String.valueOf(current.c()));
		GridPane g = new GridPane();
		g.setHgap(8);
		g.setVgap(6);
		g.addRow(0, new Label("Distribution"), kind);
		if (withMean) {
			g.addRow(1, new Label("Mean"), mean);
		}
		g.addRow(2, new Label("Coefficient of variation (uniform: below 0.577, hyperexponential: above 1)"), c);
		Alert a = new Alert(Alert.AlertType.NONE, null, ButtonType.OK, ButtonType.CANCEL);
		a.setTitle(title);
		a.getDialogPane().setContent(g);
		kind.valueProperty().addListener((o, x, k) -> {
			c.setDisable(k == Kind.EXPONENTIAL || k == Kind.DETERMINISTIC);
			if (k == Kind.UNIFORM) {
				c.setText("0.5");
			} else if (k == Kind.HYPEREXPONENTIAL) {
				c.setText("2.0");
			}
		});
		c.setDisable(current.kind() == Kind.EXPONENTIAL || current.kind() == Kind.DETERMINISTIC);
		if (a.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
			return current;
		}
		try {
			double m = withMean ? Double.parseDouble(mean.getText().trim()) : current.mean();
			double cv = Double.parseDouble(c.getText().trim());
			if (m <= 0 || cv < 0 || (kind.getValue() == Kind.HYPEREXPONENTIAL && cv <= 1) || (kind.getValue() == Kind.UNIFORM && cv >= 1 / Math.sqrt(3))) {
				throw new NumberFormatException();
			}
			return new Dist(kind.getValue(), m, cv);
		} catch (NumberFormatException e) {
			new Alert(Alert.AlertType.ERROR, "The mean must be positive; a uniform needs a coefficient of variation below 0.577, a hyperexponential one above 1.").showAndWait();
			return current;
		}
	}

	// ---- the animation controls shared by the two panes

	/** Play, pause, restart, step and speed controls around a {@link QueueModel} driven in virtual time. */
	static final class Player extends AnimationTimer {
		static final double[] SPEEDS = { 0.25, 0.5, 1, 2, 4, 8, 16 };
		final Button play = new Button("Play"), pause = new Button("Pause"), restart = new Button("Restart"), step = new Button("Next step"),
				slower = new Button("Slower"), faster = new Button("Faster");
		final Label speedLabel = new Label();
		final ToolBar bar;
		private final Supplier<QueueModel> creator;
		private final Runnable redraw, onFinish, onStart, onReset;
		QueueModel model;
		private int speed = 2;
		private long last;
		private boolean running;

		Player(Supplier<QueueModel> creator, Runnable redraw, Runnable onStart, Runnable onFinish, Runnable onReset) {
			this.creator = creator;
			this.redraw = redraw;
			this.onStart = onStart;
			this.onFinish = onFinish;
			this.onReset = onReset;
			play.setId("play");
			pause.setId("pause");
			restart.setId("restart");
			step.setId("step");
			play.setOnAction(e -> start(false));
			pause.setOnAction(e -> pausePlayback());
			restart.setOnAction(e -> restartAll());
			step.setOnAction(e -> {
				ensureModel();
				model.step();
				afterAdvance();
			});
			slower.setOnAction(e -> setSpeed(speed - 1));
			faster.setOnAction(e -> setSpeed(speed + 1));
			bar = new ToolBar(play, pause, step, restart, new javafx.scene.control.Separator(), slower, speedLabel, faster);
			setSpeed(speed);
			buttons(true, false, false);
		}

		private void setSpeed(int s) {
			speed = Math.max(0, Math.min(SPEEDS.length - 1, s));
			speedLabel.setText("x" + SPEEDS[speed]);
			slower.setDisable(speed == 0);
			faster.setDisable(speed == SPEEDS.length - 1);
		}

		private void buttons(boolean canPlay, boolean canPause, boolean canRestart) {
			play.setDisable(!canPlay);
			step.setDisable(!canPlay);
			pause.setDisable(!canPause);
			restart.setDisable(!canRestart);
		}

		private void ensureModel() {
			if (model == null) {
				model = creator.get();
				onStart.run();
			}
		}

		void start(boolean unused) {
			ensureModel();
			running = true;
			last = 0;
			buttons(false, true, true);
			start();
		}

		void pausePlayback() {
			running = false;
			stop();
			buttons(!model.finished(), false, true);
		}

		void restartAll() {
			running = false;
			stop();
			model = null;
			onReset.run();
			buttons(true, false, false);
			redraw.run();
		}

		private void afterAdvance() {
			redraw.run();
			if (model.finished()) {
				running = false;
				stop();
				buttons(false, false, true);
				onFinish.run();
			} else {
				buttons(true, false, true);
			}
		}

		@Override
		public void handle(long now) {
			if (!running) {
				return;
			}
			if (last != 0) {
				double dt = (now - last) / 1e9 * SPEEDS[speed];
				model.runUntil(model.now() + Math.min(dt, 0.5 * SPEEDS[speed]));
			}
			last = now;
			afterAdvance();
		}

		boolean isRunning() {
			return running;
		}
	}

	static HBox labelled(String text, Node n) {
		HBox h = new HBox(8, new Label(text), n);
		h.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
		return h;
	}

	static Spinner<Integer> intSpinner(int min, int max, int value) {
		Spinner<Integer> s = new Spinner<>(min, max, value);
		s.setEditable(true);
		s.setPrefWidth(110);
		return s;
	}

	static Slider slider(double min, double max, double value) {
		Slider s = new Slider(min, max, value);
		s.setPrefWidth(180);
		return s;
	}

	List<Row> rowsForTest() {
		return new ArrayList<>(rows);
	}

	Tab simulationTabForTest() {
		return simulationTab;
	}
}
