package jmva.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import analytical.ExactConstants;
import analytical.ExactModel;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.chart.LineChart;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import solvers.SolverAlgorithm;

/** The what-if setup and the graphs of a JMVA model: the Swing "What-if analysis" and "Graphs" panels. */
final class JmvaAnalysis {
	private static final String NONE = "None";
	private static final String[] TYPES = { NONE, ExactConstants.WHAT_IF_ARRIVAL, ExactConstants.WHAT_IF_CUSTOMERS, ExactConstants.WHAT_IF_MIX,
			ExactConstants.WHAT_IF_DEMANDS };

	private JmvaAnalysis() {
	}

	// ---- what-if setup

	/** @param edited run after the model changed (the caller rebuilds its tabs) */
	static Node whatIf(ExactModel m, Runnable edited) {
		ChoiceBox<String> type = new ChoiceBox<>(FXCollections.observableArrayList(TYPES));
		type.setId("whatif-type");
		type.setValue(m.isWhatIf() && m.getWhatIfType() != null ? m.getWhatIfType() : NONE);
		ChoiceBox<String> cls = new ChoiceBox<>();
		cls.setId("whatif-class");
		ChoiceBox<String> station = new ChoiceBox<>(FXCollections.observableArrayList(m.getStationNames()));
		station.setId("whatif-station");
		TextField from = new TextField("0"), to = new TextField("100"), steps = new TextField("10");
		from.setId("whatif-from");
		to.setId("whatif-to");
		steps.setId("whatif-steps");
		Label help = new Label();
		help.setWrapText(true);
		Label values = new Label(m.isWhatIf() ? "Current values: " + java.util.Arrays.toString(m.getWhatIfValues()) : "No what-if analysis is set.");
		values.setWrapText(true);

		Runnable refill = () -> {
			String t = type.getValue();
			cls.getItems().clear();
			boolean perClass = !NONE.equals(t);
			if (perClass) {
				cls.getItems().add("All classes (percent)");
				for (int c = 0; c < m.getClasses(); c++) {
					int ct = m.getClassTypes()[c];
					boolean ok = ExactConstants.WHAT_IF_ARRIVAL.equals(t) ? ct == ExactConstants.CLASS_OPEN
							: ExactConstants.WHAT_IF_DEMANDS.equals(t) ? true : ct == ExactConstants.CLASS_CLOSED;
					if (ok) {
						cls.getItems().add(m.getClassNames()[c]);
					}
				}
				cls.setValue(m.getWhatIfClass() >= 0 && cls.getItems().contains(m.getClassNames()[m.getWhatIfClass()]) ? m.getClassNames()[m.getWhatIfClass()]
						: cls.getItems().get(0));
			}
			cls.setDisable(!perClass || ExactConstants.WHAT_IF_MIX.equals(t));
			station.setDisable(!ExactConstants.WHAT_IF_DEMANDS.equals(t));
			if (station.getValue() == null && !station.getItems().isEmpty()) {
				station.setValue(station.getItems().get(Math.max(0, m.getWhatIfStation())));
			}
			help.setText(switch (t) {
			case ExactConstants.WHAT_IF_ARRIVAL -> "Solve models with increasing arrival rates: all open classes by a percentage, or one class between two rates.";
			case ExactConstants.WHAT_IF_CUSTOMERS -> "Solve models with a changing population: all closed classes by a percentage, or one class between two values.";
			case ExactConstants.WHAT_IF_MIX -> "Solve models keeping the population but changing the share of the first closed class (0 to 1). Needs exactly two closed classes.";
			case ExactConstants.WHAT_IF_DEMANDS -> "Solve models with a changing service demand at the selected station: all classes by a percentage, or one class between two values.";
			default -> "Select a control parameter to solve several models while it changes. The indices appear in the Graphs tab.";
			});
		};
		type.valueProperty().addListener((o, a, b) -> refill.run());
		refill.run();

		// algorithm comparison for what-if
		VBox compare = new VBox(4, new Label("Compare more algorithms in the what-if (optional):"));
		for (SolverAlgorithm a : SolverAlgorithm.values()) {
			if (!algorithmFits(m, a)) {
				continue;
			}
			CheckBox cb = new CheckBox(a.toString());
			cb.setSelected(m.getWhatifAlgorithms().contains(a));
			cb.setOnAction(e -> m.setWhatifAlgorithm(a, cb.isSelected()));
			compare.getChildren().add(cb);
		}

		Button apply = new Button("Apply");
		apply.setId("whatif-apply");
		apply.setOnAction(e -> {
			try {
				apply(m, type.getValue(), cls.getValue(), station.getValue(), from.getText(), to.getText(), steps.getText());
				edited.run();
			} catch (IllegalArgumentException ex) {
				new Alert(Alert.AlertType.ERROR, ex.getMessage()).showAndWait();
			}
		});
		GridPane g = new GridPane();
		g.setHgap(8);
		g.setVgap(6);
		g.addRow(0, new Label("Control parameter"), type);
		g.addRow(1, new Label("Class"), cls);
		g.addRow(2, new Label("Station"), station);
		g.addRow(3, new Label("From"), from);
		g.addRow(4, new Label("To"), to);
		g.addRow(5, new Label("Number of executions"), steps);
		VBox box = new VBox(10, help, g, apply, values, compare);
		box.setPadding(new Insets(8));
		return box;
	}

	static boolean algorithmFits(ExactModel m, SolverAlgorithm a) {
		return (m.isClosed() || m.isMixed() ? a.supportsClosedClasses() : true) && (m.isOpen() || m.isMixed() ? a.supportsOpenClasses() : true)
				&& (!m.isLd() || a.supportsLoadDependent()) && (!m.isPriority() || a.supportsPriorities());
	}

	private static void apply(ExactModel m, String type, String className, String stationName, String from, String to, String steps) {
		if (NONE.equals(type)) {
			m.removeWhatIf();
			m.setWhatIfValues(null);
			m.setWhatIfType(null);
			return;
		}
		double f, t;
		int n;
		try {
			f = Double.parseDouble(from.trim());
			t = Double.parseDouble(to.trim());
			n = Integer.parseInt(steps.trim());
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("From, To and the number of executions must be numbers.");
		}
		if (n < 2) {
			n = 2;
		}
		boolean mix = ExactConstants.WHAT_IF_MIX.equals(type);
		int c = -1;
		if (!mix && className != null && !className.startsWith("All classes")) {
			c = List.of(m.getClassNames()).indexOf(className);
		}
		if (mix) {
			int closed = 0;
			for (int ct : m.getClassTypes()) {
				closed += ct == ExactConstants.CLASS_CLOSED ? 1 : 0;
			}
			if (closed != 2) {
				throw new IllegalArgumentException("The population mix analysis needs exactly two closed classes.");
			}
			f = f > 1 ? 0 : f;
			t = t > 1 ? 1 : t;
		} else if (c < 0) {
			f /= 100;
			t /= 100;
		}
		int s = ExactConstants.WHAT_IF_DEMANDS.equals(type) ? Math.max(0, List.of(m.getStationNames()).indexOf(stationName)) : -1;
		double[] values;
		try {
			values = m.generateWhatIfValues(type, f, t, n, c, s);
		} catch (ArithmeticException e) {
			throw new IllegalArgumentException("Closed classes with no customers cannot be used in a what-if analysis.");
		}
		m.setWhatIfType(type);
		m.setWhatIfClass(c);
		m.setWhatIfStation(s);
		m.setWhatIfValues(values);
	}

	// ---- graphs

	private static final String[] PER_STATION_CLASS = { "Number of Customers", "Throughput", "Residence Time", "Response Time", "Utilization" };

	/** Chart of the what-if results: one line per selected series against the control parameter. */
	static Node graphs(ExactModel m) {
		if (!m.hasResults() || !m.isWhatIf() || m.getQueueLen().isEmpty()) {
			return new VBox(new Label(m.isWhatIf() ? "Solve the model to see the graphs." : "Set a what-if analysis (What-if tab) and solve the model to see the graphs."));
		}
		List<String> measures = new ArrayList<>(List.of(PER_STATION_CLASS));
		measures.addAll(List.of("System Response Time", "System Response Time (No Ref. Stat.)", "System Throughput", "System Number of Customers", "System Power"));
		ChoiceBox<String> measure = new ChoiceBox<>(FXCollections.observableArrayList(measures));
		measure.setId("graph-measure");
		measure.setValue(measures.get(0));
		ListView<String> series = new ListView<>();
		series.setId("graph-series");
		series.getSelectionModel().setSelectionMode(SelectionMode.MULTIPLE);
		series.setPrefHeight(160);
		NumberAxis x = new NumberAxis(), y = new NumberAxis();
		x.setLabel(m.getWhatIfType());
		x.setForceZeroInRange(false);
		LineChart<Number, Number> chart = new LineChart<>(x, y);
		chart.setId("graph");
		chart.setCreateSymbols(true);
		chart.setAnimated(false);
		chart.setPrefHeight(380);
		Map<String, Function<SolverAlgorithm, double[]>> lines = new java.util.LinkedHashMap<>();
		Runnable fillSeries = () -> {
			lines.clear();
			String ms = measure.getValue();
			int idx = measures.indexOf(ms);
			String[] cn = m.getClassNames(), sn = m.getStationNames();
			if (idx < PER_STATION_CLASS.length) {
				for (int s = 0; s < sn.length; s++) {
					for (int c = 0; c < cn.length; c++) {
						int ss = s, cc = c;
						lines.put(sn[s] + " / " + cn[c], a -> cell(m, idx, a, ss, cc));
					}
				}
				for (int c = 0; c < cn.length; c++) {
					int cc = c;
					lines.put("All stations / " + cn[c], a -> perClass(m, idx, a, cc));
				}
				for (int s = 0; s < sn.length; s++) {
					int ss = s;
					lines.put(sn[s] + " / all classes", a -> perStation(m, idx, a, ss));
				}
				lines.put("All stations / all classes", a -> global(m, idx, a));
			} else {
				for (int c = 0; c < cn.length; c++) {
					int cc = c;
					lines.put(cn[c], a -> systemPerClass(m, idx, a, cc));
				}
				lines.put("All classes", a -> systemGlobal(m, idx, a));
			}
			series.getItems().setAll(lines.keySet());
			series.getSelectionModel().selectRange(0, Math.min(3, lines.size()));
		};
		Runnable draw = () -> {
			chart.getData().clear();
			String ms = measure.getValue();
			y.setLabel(ms);
			double[] xs = m.getWhatIfValues();
			Map<SolverAlgorithm, double[][][]> have = m.getQueueLen();
			for (String name : series.getSelectionModel().getSelectedItems()) {
				for (SolverAlgorithm a : have.keySet()) {
					double[] ys = lines.get(name).apply(a);
					if (ys == null) {
						continue;
					}
					XYChart.Series<Number, Number> s = new XYChart.Series<>();
					s.setName(have.size() > 1 ? name + " (" + a + ")" : name);
					for (int i = 0; i < xs.length && i < ys.length; i++) {
						s.getData().add(new XYChart.Data<>(xs[i], ys[i]));
					}
					chart.getData().add(s);
				}
			}
		};
		measure.valueProperty().addListener((o, a, b) -> {
			fillSeries.run();
			draw.run();
		});
		series.getSelectionModel().getSelectedItems().addListener((javafx.collections.ListChangeListener<String>) c -> draw.run());
		fillSeries.run();
		draw.run();
		HBox top = new HBox(8, new Label("Index"), measure);
		VBox left = new VBox(6, top, new Label("Lines (Ctrl/Shift-click for several)"), series);
		left.setPrefWidth(280);
		HBox box = new HBox(10, left, chart);
		box.setPadding(new Insets(8));
		HBox.setHgrow(chart, javafx.scene.layout.Priority.ALWAYS);
		return box;
	}

	private static double[] cell(ExactModel m, int measure, SolverAlgorithm a, int s, int c) {
		double[][][] d = switch (measure) {
		case 0 -> m.getQueueLen(a);
		case 1 -> m.getThroughput(a);
		case 2 -> m.getResidTimes(a);
		case 3 -> m.getRespTimes(a);
		default -> m.getUtilization(a);
		};
		return d == null ? null : d[s][c];
	}

	private static double[] perClass(ExactModel m, int measure, SolverAlgorithm a, int c) {
		double[][] d = switch (measure) {
		case 0 -> m.getPerClassQ(a);
		case 1 -> m.getPerClassX(a);
		case 2 -> m.getPerClassR(a, true);
		default -> null;
		};
		return d == null ? null : d[c];
	}

	private static double[] perStation(ExactModel m, int measure, SolverAlgorithm a, int s) {
		double[][] d = switch (measure) {
		case 0 -> m.getPerStationQ(a);
		case 1 -> m.getPerStationX(a);
		case 2 -> m.getPerStationResidT(a);
		case 3 -> m.getPerStationRespT(a);
		default -> m.getPerStationU(a);
		};
		return d == null ? null : d[s];
	}

	private static double[] global(ExactModel m, int measure, SolverAlgorithm a) {
		return switch (measure) {
		case 0 -> m.getGlobalQ(a);
		case 1 -> m.getGlobalX(a);
		case 2 -> m.getGlobalR(a, true);
		default -> null;
		};
	}

	private static double[] systemPerClass(ExactModel m, int measure, SolverAlgorithm a, int c) {
		double[][] d = switch (measure) {
		case 5 -> m.getPerClassR(a, true);
		case 6 -> m.getPerClassR(a, false);
		case 7 -> m.getPerClassX(a);
		case 8 -> m.getPerClassQ(a);
		default -> m.getPerClassSP(a, true);
		};
		return d == null ? null : d[c];
	}

	private static double[] systemGlobal(ExactModel m, int measure, SolverAlgorithm a) {
		return switch (measure) {
		case 5 -> m.getGlobalR(a, true);
		case 6 -> m.getGlobalR(a, false);
		case 7 -> m.getGlobalX(a);
		case 8 -> m.getGlobalQ(a);
		default -> m.getGlobalSP(a, true);
		};
	}
}
