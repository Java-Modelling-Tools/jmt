package jmt.fx.editor;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.collections.FXCollections;
import javafx.scene.control.Alert;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.TextField;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import jmt.fx.editor.GraphDocument.ClassParams;
import jmt.fx.editor.SimulationService.Measure;

/** What-if analysis: repeat the simulation while one parameter of the model sweeps a range, then plot the indices against it. */
final class WhatIf {

	/** The parameter swept; percentage types scale the current value, the others set it. */
	enum Type {
		ARRIVAL("Arrival rates", true, "Repeat the simulation with a different arrival rate for the open classes.\nThe 'To' value is the percentage of the final arrival rate with respect to the initial value."),
		CUSTOMERS("Number of customers", true, "Repeat the simulation with a different population of the closed classes.\nThe values are percentages of the current populations (at least 1 customer)."),
		SERVICE("Service times", true, "Repeat the simulation with a different mean service time at one station.\nThe values are percentages of the current mean."),
		SERVERS("Number of servers", false, "Repeat the simulation with a different number of servers at one station."),
		CAPACITY("Station capacity", false, "Repeat the simulation with a different capacity (queue plus service) of one station.");

		final String label;
		final boolean percent;
		final String help;

		Type(String label, boolean percent, String help) {
			this.label = label;
			this.percent = percent;
			this.help = help;
		}

		@Override
		public String toString() {
			return label;
		}

		boolean needsStation() {
			return this == SERVICE || this == SERVERS || this == CAPACITY;
		}

		boolean needsClass() {
			return this == ARRIVAL || this == CUSTOMERS || this == SERVICE;
		}
	}

	/**
	 * @param className the one class the sweep applies to, empty for all (the classes of the right kind)
	 * @param station the station swept, empty when the type has none
	 */
	record Setup(boolean enabled, Type type, int from, int to, int steps, String className, String station) {
		static final Setup OFF = new Setup(false, Type.ARRIVAL, 100, 150, 3, "", "");

		double value(int i) {
			return steps <= 1 ? from : from + (to - from) * (double) i / (steps - 1);
		}
	}

	record Step(double value, List<Measure> measures) {
	}

	private WhatIf() {
	}

	/** @return the edited setup, or the given one if cancelled */
	static Setup dialog(Stage owner, GraphDocument doc, Setup current) {
		CheckBox enable = new CheckBox("Enable What-If analysis");
		enable.setId("whatif-enable");
		enable.setSelected(current.enabled());
		ChoiceBox<Type> type = new ChoiceBox<>(FXCollections.observableArrayList(Type.values()));
		type.setId("whatif-type");
		type.setValue(current.type());
		ChoiceBox<String> className = new ChoiceBox<>();
		className.setId("whatif-class");
		ChoiceBox<String> station = new ChoiceBox<>();
		station.setId("whatif-station");
		Label help = new Label();
		help.setWrapText(true);
		help.setPrefWidth(420);
		Spinner<Integer> from = new Spinner<>(1, 100000, current.from());
		Spinner<Integer> to = new Spinner<>(1, 100000, current.to());
		Spinner<Integer> steps = new Spinner<>(1, 50, current.steps());
		from.setId("whatif-from");
		to.setId("whatif-to");
		steps.setId("whatif-steps");
		for (Spinner<Integer> sp : List.of(from, to, steps)) {
			sp.setEditable(true);
			sp.disableProperty().bind(enable.selectedProperty().not());
		}
		Label fromLabel = new Label();
		Label toLabel = new Label();
		Runnable refresh = () -> {
			Type t = type.getValue();
			help.setText(t.help + "\nEnabling What-If analysis disables the statistical outputs of a single run.");
			fromLabel.setText(t.percent ? "From (%):" : "From:");
			toLabel.setText(t.percent ? "To (%):" : "To:");
			List<String> classes = new ArrayList<>();
			if (t != Type.SERVICE) {
				classes.add("");
			} else {
				classes.add("");
			}
			doc.classes().stream().filter(c -> t == Type.SERVICE || c.open() == (t == Type.ARRIVAL)).forEach(c -> classes.add(c.name()));
			className.setItems(FXCollections.observableArrayList(classes));
			className.setConverter(new javafx.util.StringConverter<>() {
				@Override
				public String toString(String o) {
					return o == null || o.isEmpty() ? "All classes" : o;
				}

				@Override
				public String fromString(String string) {
					return string;
				}
			});
			className.setValue(classes.contains(current.className()) ? current.className() : "");
			className.setDisable(!t.needsClass());
			List<String> stations = doc.stations().stream().filter(st -> hasParam(doc, st, t)).map(GraphDocument.Station::name).toList();
			station.setItems(FXCollections.observableArrayList(stations));
			station.setValue(stations.contains(current.station()) ? current.station() : stations.isEmpty() ? null : stations.get(0));
			station.setDisable(!t.needsStation());
		};
		type.valueProperty().addListener((o, a, b) -> refresh.run());
		refresh.run();
		GridPane g = new GridPane();
		g.setHgap(8);
		g.setVgap(8);
		g.addRow(0, new Label("Parameter:"), type);
		g.addRow(1, new Label("Station:"), station);
		g.addRow(2, new Label("Class:"), className);
		g.addRow(3, fromLabel, from);
		g.addRow(4, toLabel, to);
		g.addRow(5, new Label("Steps:"), steps);
		Dialog<ButtonType> d = new Dialog<>();
		d.initOwner(owner);
		d.setTitle("What-If Analysis");
		VBox box = new VBox(10, help, enable, g);
		box.setPadding(new Insets(8));
		d.getDialogPane().setContent(box);
		d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
		if (d.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
			return current;
		}
		for (Spinner<?> sp : List.of(from, to, steps)) {
			sp.increment(0); // applies the text typed in an editable spinner
		}
		Setup s = new Setup(enable.isSelected(), type.getValue(), from.getValue(), to.getValue(), steps.getValue(), className.getValue() == null ? "" : className.getValue(),
				station.getValue() == null ? "" : station.getValue());
		String problem = s.enabled() ? problem(doc, s) : null;
		if (problem != null) {
			new Alert(Alert.AlertType.ERROR, problem).showAndWait();
			return current;
		}
		return s;
	}

	private static boolean hasParam(GraphDocument doc, GraphDocument.Station st, Type t) {
		GraphDocument.StationParams p = doc.stationParams(st.key());
		return p != null && switch (t) {
			case SERVICE -> p.service() != null && !p.service().isEmpty();
			case SERVERS -> p.servers() != null;
			case CAPACITY -> p.capacity() != null;
			default -> false;
		};
	}

	/** @return why the setup cannot be run on this model, or null */
	static String problem(GraphDocument doc, Setup s) {
		Type t = s.type();
		if (t.needsClass() && t != Type.SERVICE && doc.classes().stream().noneMatch(c -> c.open() == (t == Type.ARRIVAL) && (s.className().isEmpty() || c.name().equals(s.className())))) {
			return "The model has no " + (t == Type.ARRIVAL ? "open" : "closed") + " class to change.";
		}
		if (t.needsStation() && station(doc, s.station()) == null) {
			return "Choose a station that has this parameter.";
		}
		return null;
	}

	private static GraphDocument.Station station(GraphDocument doc, String name) {
		return doc.stations().stream().filter(st -> st.name().equals(name)).findFirst().orElse(null);
	}

	/** Runs one simulation per step on the calling thread, restoring the original model at the end. */
	static List<Step> run(GraphDocument doc, SimulationService sim, int maxSeconds, Setup setup) throws Exception {
		String problem = problem(doc, setup);
		if (problem != null) {
			throw new IllegalStateException(problem);
		}
		List<ClassParams> original = new ArrayList<>(doc.classes());
		GraphDocument.Station st = setup.type().needsStation() ? station(doc, setup.station()) : null;
		GraphDocument.StationParams originalParams = st == null ? null : doc.stationParams(st.key());
		List<Step> out = new ArrayList<>();
		try {
			for (int i = 0; i < setup.steps(); i++) {
				apply(doc, setup, original, st, originalParams, setup.value(i));
				out.add(new Step(setup.value(i), sim.run(doc, maxSeconds)));
			}
		} finally {
			for (int c = 0; c < original.size(); c++) {
				doc.setClass(c, original.get(c));
			}
			if (st != null) {
				doc.setStationParams(st.key(), originalParams);
			}
		}
		return out;
	}

	private static void apply(GraphDocument doc, Setup setup, List<ClassParams> original, GraphDocument.Station st, GraphDocument.StationParams p, double value) {
		double f = value / 100;
		boolean all = setup.className().isEmpty();
		switch (setup.type()) {
			case ARRIVAL -> {
				for (int c = 0; c < original.size(); c++) {
					ClassParams o = original.get(c);
					if (o.open() && (all || o.name().equals(setup.className()))) {
						doc.setClass(c, new ClassParams(o.name(), true, o.rate() * f, o.population()));
					}
				}
			}
			case CUSTOMERS -> {
				for (int c = 0; c < original.size(); c++) {
					ClassParams o = original.get(c);
					if (!o.open() && (all || o.name().equals(setup.className()))) {
						doc.setClass(c, new ClassParams(o.name(), false, o.rate(), Math.max(1, (int) Math.round(o.population() * f))));
					}
				}
			}
			case SERVICE -> {
				List<GraphDocument.ClassMean> scaled = new ArrayList<>();
				for (GraphDocument.ClassMean m : p.service()) {
					scaled.add(all || m.className().equals(setup.className()) ? new GraphDocument.ClassMean(m.className(), m.mean() * f) : m);
				}
				doc.setStationParams(st.key(), new GraphDocument.StationParams(p.servers(), p.capacity(), p.policy(), scaled));
			}
			case SERVERS -> doc.setStationParams(st.key(), new GraphDocument.StationParams((int) Math.round(value), p.capacity(), p.policy(), p.service()));
			case CAPACITY -> doc.setStationParams(st.key(), new GraphDocument.StationParams(p.servers(), (int) Math.round(value), p.policy(), p.service()));
		}
	}

	/** A tab per index; for each station and class a plot of the mean with its confidence interval against the swept value, and a table. */
	static Stage show(Stage owner, List<Step> steps, Setup setup) {
		TabPane tabs = new TabPane();
		tabs.setId("whatif-results");
		tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
		Map<String, Map<String, List<Measure>>> byType = new LinkedHashMap<>();
		for (Step s : steps) {
			for (Measure m : s.measures()) {
				byType.computeIfAbsent(m.type(), k -> new LinkedHashMap<>()).computeIfAbsent(m.station() + "\u0000" + m.className(), k -> new ArrayList<>()).add(m);
			}
		}
		byType.forEach((type, rows) -> {
			VBox box = new VBox(16);
			box.setPadding(new Insets(8));
			Label title = new Label(type);
			title.setStyle("-fx-font-size: 16; -fx-font-weight: bold;");
			box.getChildren().add(title);
			rows.forEach((key, series) -> box.getChildren().add(section(steps, series, setup)));
			tabs.getTabs().add(new Tab(type, new ScrollPane(box)));
		});
		Stage stage = new Stage();
		stage.initOwner(owner);
		stage.setTitle("JSIMgraph - what-if analysis results (" + steps.size() + " models)");
		stage.setScene(new Scene(tabs, 1000, 700));
		stage.show();
		return stage;
	}

	/** A line chart that draws a vertical confidence bar with caps through each point; the limits travel in {@code extraValue}. */
	private static final class BarChart extends LineChart<Number, Number> {
		private final List<javafx.scene.Node> bars = new ArrayList<>();

		BarChart(NumberAxis x, NumberAxis y) {
			super(x, y);
			setCreateSymbols(true);
			setLegendVisible(false);
		}

		@Override
		protected void layoutPlotChildren() {
			super.layoutPlotChildren();
			getPlotChildren().removeAll(bars);
			bars.clear();
			for (Series<Number, Number> s : getData()) {
				for (Data<Number, Number> d : s.getData()) {
					if (d.getExtraValue() instanceof double[] lim) {
						double px = getXAxis().getDisplayPosition(d.getXValue());
						double lo = getYAxis().getDisplayPosition(lim[0]);
						double hi = getYAxis().getDisplayPosition(lim[1]);
						for (javafx.scene.shape.Line l : new javafx.scene.shape.Line[] { new javafx.scene.shape.Line(px, lo, px, hi),
								new javafx.scene.shape.Line(px - 4, lo, px + 4, lo), new javafx.scene.shape.Line(px - 4, hi, px + 4, hi) }) {
							l.setStroke(javafx.scene.paint.Color.RED);
							bars.add(l);
						}
					}
				}
			}
			getPlotChildren().addAll(bars);
		}
	}

	private static VBox section(List<Step> steps, List<Measure> series, Setup setup) {
		Measure first = series.get(0);
		XYChart.Series<Number, Number> mean = new XYChart.Series<>();
		double xmin = Double.MAX_VALUE, xmax = -Double.MAX_VALUE, ymin = Double.MAX_VALUE, ymax = -Double.MAX_VALUE;
		for (int i = 0; i < series.size(); i++) {
			Measure m = series.get(i);
			double x = steps.get(i).value();
			xmin = Math.min(xmin, x);
			xmax = Math.max(xmax, x);
			if (finite(m.mean())) {
				XYChart.Data<Number, Number> d = new XYChart.Data<>(x, m.mean());
				if (finite(m.lower()) && finite(m.upper())) {
					d.setExtraValue(new double[] { m.lower(), m.upper() });
					ymin = Math.min(ymin, m.lower());
					ymax = Math.max(ymax, m.upper());
				}
				ymin = Math.min(ymin, m.mean());
				ymax = Math.max(ymax, m.mean());
				mean.getData().add(d);
			}
		}
		if (ymin > ymax) {
			ymin = 0;
			ymax = 1;
		}
		NumberAxis x = axis(setup.type().percent ? "Ratio between assumed " + setup.type().label.toLowerCase() + " and the initial one [%]" : setup.type().label, xmin, xmax);
		NumberAxis y = axis(first.type(), ymin, ymax);
		BarChart chart = new BarChart(x, y);
		chart.getData().add(mean);
		chart.setPrefHeight(280);
		chart.setPrefWidth(560);
		chart.setStyle("-fx-stroke: red;");
		mean.nodeProperty().addListener((o, a, n) -> {
			if (n != null) {
				n.setStyle("-fx-stroke: red;");
			}
		});

		GridPane info = new GridPane();
		info.setHgap(6);
		info.setVgap(6);
		int r = 0;
		info.addRow(r++, new Label("Station Name:"), readOnly(first.station().isEmpty() ? "Network" : first.station()));
		info.addRow(r++, new Label("Class Name:"), readOnly(first.className().isEmpty() ? "-- All --" : first.className()));
		info.addRow(r++, new Label("Models:"), readOnly(String.valueOf(series.size())));
		info.addRow(r++, new Label("X min:"), bound(x, true));
		info.addRow(r++, new Label("X max:"), bound(x, false));
		info.addRow(r++, new Label("Y min:"), bound(y, true));
		info.addRow(r++, new Label("Y max:"), bound(y, false));

		TableView<String[]> table = new TableView<>();
		table.setPrefHeight(130);
		table.getColumns().add(column("*", 0, 130));
		for (int i = 0; i < series.size(); i++) {
			double v = steps.get(i).value();
			table.getColumns().add(column(setup.type().percent ? String.format("%.2f %%", v) : String.format("%.0f", v), i + 1, 100));
		}
		table.getItems().add(row("Mean value", series, Measure::mean));
		table.getItems().add(row("Max (Conf.Int.)", series, Measure::upper));
		table.getItems().add(row("Min (Conf.Int.)", series, Measure::lower));
		VBox v = new VBox(6, new javafx.scene.layout.HBox(16, info, chart), table);
		if (series.stream().anyMatch(m -> !m.successful())) {
			Label l = new Label("The values in red were not computed with the requested precision");
			l.setStyle("-fx-text-fill: red;");
			v.getChildren().add(l);
		}
		return v;
	}

	private static boolean finite(double v) {
		return !Double.isNaN(v) && !Double.isInfinite(v);
	}

	private static NumberAxis axis(String label, double min, double max) {
		double pad = max > min ? (max - min) * 0.05 : Math.max(Math.abs(max) * 0.05, 0.5);
		NumberAxis a = new NumberAxis(label, min - pad, max + pad, (max + 2 * pad - min) / 8);
		a.setAutoRanging(false);
		a.setForceZeroInRange(false);
		return a;
	}

	private static TextField readOnly(String text) {
		TextField f = new TextField(text);
		f.setEditable(false);
		f.setPrefColumnCount(10);
		return f;
	}

	/** An editable axis limit: typing a new value redraws the plot. */
	private static Spinner<Double> bound(NumberAxis axis, boolean lower) {
		double v = lower ? axis.getLowerBound() : axis.getUpperBound();
		double step = Math.max((axis.getUpperBound() - axis.getLowerBound()) / 20, 1e-9);
		Spinner<Double> sp = new Spinner<>(new SpinnerValueFactory.DoubleSpinnerValueFactory(-1e12, 1e12, v, step));
		sp.setEditable(true);
		sp.setPrefWidth(110);
		sp.valueProperty().addListener((o, a, b) -> {
			if (b != null) {
				if (lower) {
					axis.setLowerBound(b);
				} else {
					axis.setUpperBound(b);
				}
				if (axis.getUpperBound() > axis.getLowerBound()) {
					axis.setTickUnit((axis.getUpperBound() - axis.getLowerBound()) / 8);
				}
			}
		});
		return sp;
	}

	private static String[] row(String name, List<Measure> series, Function<Measure, Double> f) {
		String[] r = new String[series.size() + 1];
		r[0] = name;
		for (int i = 0; i < series.size(); i++) {
			r[i + 1] = ResultsWindow.format(f.apply(series.get(i)));
		}
		return r;
	}

	private static TableColumn<String[], String> column(String title, int index, double width) {
		TableColumn<String[], String> c = new TableColumn<>(title);
		c.setPrefWidth(width);
		c.setSortable(false);
		c.setCellValueFactory(cell -> new SimpleStringProperty(cell.getValue()[index]));
		return c;
	}
}
