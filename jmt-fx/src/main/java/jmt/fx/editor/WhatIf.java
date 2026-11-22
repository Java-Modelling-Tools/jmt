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

/** What-if analysis: repeat the simulation with the arrival rates of all open classes scaled to a range of percentages of the current ones. */
final class WhatIf {

	/** @param from first percentage of the initial arrival rate, @param to last one, @param steps number of runs (at least 2 when from != to) */
	record Setup(boolean enabled, int from, int to, int steps) {
		static final Setup OFF = new Setup(false, 100, 150, 3);

		double percent(int i) {
			return steps <= 1 ? from : from + (to - from) * (double) i / (steps - 1);
		}
	}

	record Step(double percent, List<Measure> measures) {
	}

	private WhatIf() {
	}

	/** @return the edited setup, or the given one if cancelled */
	static Setup dialog(Stage owner, GraphDocument doc, Setup current) {
		boolean hasOpen = doc.classes().stream().anyMatch(ClassParams::open);
		CheckBox enable = new CheckBox("Enable What-If analysis");
		enable.setId("whatif-enable");
		enable.setSelected(current.enabled() && hasOpen);
		enable.setDisable(!hasOpen);
		Spinner<Integer> from = new Spinner<>(1, 10000, current.from());
		Spinner<Integer> to = new Spinner<>(1, 10000, current.to());
		Spinner<Integer> steps = new Spinner<>(1, 50, current.steps());
		from.setId("whatif-from");
		to.setId("whatif-to");
		steps.setId("whatif-steps");
		for (Spinner<Integer> s : List.of(from, to, steps)) {
			s.setEditable(true);
			s.disableProperty().bind(enable.selectedProperty().not());
		}
		GridPane g = new GridPane();
		g.setHgap(8);
		g.setVgap(8);
		g.addRow(0, new Label("From (%):"), from);
		g.addRow(1, new Label("To (%):"), to);
		g.addRow(2, new Label("Steps:"), steps);
		Label help = new Label(hasOpen
				? "Repeat the simulation with a different arrival rate for all open classes.\nThe 'To' value is the percentage of the final arrival rate with respect to the initial value.\nEnabling What-If analysis disables the statistical outputs of a single run."
				: "What-If analysis needs at least one open class.");
		Dialog<ButtonType> d = new Dialog<>();
		d.initOwner(owner);
		d.setTitle("What-If Analysis");
		VBox box = new VBox(10, new Label("Parameter selection: arrival rates"), help, enable, g);
		box.setPadding(new Insets(8));
		d.getDialogPane().setContent(box);
		d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
		if (d.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
			return current;
		}
		commit(from, to, steps);
		return new Setup(enable.isSelected(), from.getValue(), to.getValue(), steps.getValue());
	}

	private static void commit(Spinner<?>... spinners) {
		for (Spinner<?> s : spinners) {
			s.increment(0); // applies the text typed in an editable spinner
		}
	}

	/** Runs one simulation per step on the calling thread, restoring the original rates at the end. */
	static List<Step> run(GraphDocument doc, SimulationService sim, int maxSeconds, Setup setup) throws Exception {
		List<ClassParams> original = new ArrayList<>(doc.classes());
		List<Step> out = new ArrayList<>();
		try {
			for (int i = 0; i < setup.steps(); i++) {
				double f = setup.percent(i) / 100;
				for (int c = 0; c < original.size(); c++) {
					ClassParams p = original.get(c);
					if (p.open()) {
						doc.setClass(c, new ClassParams(p.name(), true, p.rate() * f, p.population()));
					}
				}
				out.add(new Step(setup.percent(i), sim.run(doc, maxSeconds)));
			}
		} finally {
			for (int c = 0; c < original.size(); c++) {
				doc.setClass(c, original.get(c));
			}
		}
		return out;
	}

	/** A tab per index; for each station and class a plot of the mean (with its confidence interval) against the arrival-rate percentage, and a table. */
	static Stage show(Stage owner, List<Step> steps) {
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
			rows.forEach((key, series) -> box.getChildren().add(section(steps, series)));
			tabs.getTabs().add(new Tab(type, new ScrollPane(box)));
		});
		Stage stage = new Stage();
		stage.initOwner(owner);
		stage.setTitle("JSIMgraph - what-if analysis results (" + steps.size() + " models)");
		stage.setScene(new Scene(tabs, 900, 640));
		stage.show();
		return stage;
	}

	private static VBox section(List<Step> steps, List<Measure> series) {
		Measure first = series.get(0);
		XYChart.Series<Number, Number> mean = new XYChart.Series<>();
		mean.setName("Mean");
		XYChart.Series<Number, Number> lo = new XYChart.Series<>();
		lo.setName("Lower limit");
		XYChart.Series<Number, Number> hi = new XYChart.Series<>();
		hi.setName("Upper limit");
		for (int i = 0; i < series.size(); i++) {
			Measure m = series.get(i);
			double x = steps.get(i).percent();
			add(mean, x, m.mean());
			add(lo, x, m.lower());
			add(hi, x, m.upper());
		}
		NumberAxis x = new NumberAxis();
		x.setLabel("Ratio between assumed arrival rate and the initial one [%]");
		x.setForceZeroInRange(false);
		NumberAxis y = new NumberAxis();
		y.setLabel(first.type());
		y.setForceZeroInRange(false);
		LineChart<Number, Number> chart = new LineChart<>(x, y);
		chart.getData().addAll(List.of(mean, lo, hi));
		chart.setPrefHeight(260);
		TableView<String[]> table = new TableView<>();
		table.setPrefHeight(130);
		table.getColumns().add(column("*", 0, 130));
		for (int i = 0; i < series.size(); i++) {
			table.getColumns().add(column(String.format("%.2f %%", steps.get(i).percent()), i + 1, 100));
		}
		table.getItems().add(row("Mean value", series, Measure::mean));
		table.getItems().add(row("Max (Conf.Int.)", series, Measure::upper));
		table.getItems().add(row("Min (Conf.Int.)", series, Measure::lower));
		String where = (first.station().isEmpty() ? "Network" : first.station()) + " / " + (first.className().isEmpty() ? "all classes" : first.className());
		boolean missed = series.stream().anyMatch(m -> !m.successful());
		VBox v = new VBox(6, new Label(where), chart, table);
		if (missed) {
			Label l = new Label("Some values were not computed with the requested precision");
			l.setStyle("-fx-text-fill: red;");
			v.getChildren().add(l);
		}
		return v;
	}

	private static void add(XYChart.Series<Number, Number> s, double x, double y) {
		if (!Double.isNaN(y) && !Double.isInfinite(y)) {
			s.getData().add(new XYChart.Data<>(x, y));
		}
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
