package jmva.fx;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.cell.ChoiceBoxTableCell;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.converter.DefaultStringConverter;

import analytical.ExactConstants;
import analytical.ExactModel;
import solvers.SolverAlgorithm;

/** JavaFX JMVA: edit classes, stations, service times and visits of a product-form network and solve it with the MVA solvers. */
public final class JmvaWindow {

	private final Stage stage;
	private final BorderPane root = new BorderPane();
	private final TabPane tabs = new TabPane();
	private MvaSession session;
	private SolverAlgorithm algorithm = SolverAlgorithm.EXACT;
	private boolean solving;

	public static Stage show() {
		return new JmvaWindow(MvaSession.create()).stage;
	}

	public static Stage show(ExactModel model) {
		return new JmvaWindow(MvaSession.of(model)).stage;
	}

	JmvaWindow(MvaSession session) {
		this.session = session;
		stage = new Stage();
		stage.setTitle("JMVA (JavaFX preview)");
		stage.setScene(new Scene(root, 900, 600));
		root.setTop(menuBar());
		root.setCenter(tabs);
		tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
		rebuild();
		stage.setOnCloseRequest(e -> {
			if (!confirmDiscard()) {
				e.consume();
			}
		});
		stage.show();
	}

	private ExactModel m() {
		return session.model();
	}

	// ---- structure

	/** Recreates every tab from the model: called after any structural change, and after results arrive. */
	private void rebuild() {
		int selected = Math.max(0, tabs.getSelectionModel().getSelectedIndex());
		tabs.getTabs().setAll(tab("Description", description()), tab("Classes", classes()), tab("Stations", stations()),
				tab("Service times", matrix("Service time", (s, c) -> m().getServiceTimes()[s][c][0], this::setServiceTime)),
				tab("Service demands", matrix("Service demand", (s, c) -> m().getServiceTimes()[s][c][0] * m().getVisits()[s][c], this::setDemand)),
				tab("Visits", matrix("Visits", (s, c) -> m().getVisits()[s][c], this::setVisit)), tab("Reference station", referenceStation()),
				tab("What-if", JmvaAnalysis.whatIf(m(), this::rebuild)), tab("Solution", solution()), tab("Graphs", JmvaAnalysis.graphs(m())));
		tabs.getSelectionModel().select(Math.min(selected, tabs.getTabs().size() - 1));
		updateTitle();
	}

	private static Tab tab(String title, javafx.scene.Node content) {
		Tab t = new Tab(title, content);
		t.setId("tab-" + title.toLowerCase().replace(' ', '-'));
		return t;
	}

	private void updateTitle() {
		String name = session.file() == null ? "untitled" : session.file().getName();
		stage.setTitle("JMVA (JavaFX preview) - " + name + (session.isDirty() ? " *" : ""));
	}

	private javafx.scene.Node description() {
		TextArea area = new TextArea(m().getDescription());
		area.setId("description");
		area.textProperty().addListener((o, a, b) -> {
			m().setDescription(b);
			updateTitle();
		});
		return area;
	}

	// ---- classes and stations

	private static TableColumn<Integer, String> column(String title, double width, BiFunction<Integer, Void, String> value) {
		TableColumn<Integer, String> c = new TableColumn<>(title);
		c.setPrefWidth(width);
		c.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue(), null)));
		return c;
	}

	private static TableView<Integer> rows(int n) {
		TableView<Integer> t = new TableView<>();
		t.setEditable(true);
		for (int i = 0; i < n; i++) {
			t.getItems().add(i);
		}
		return t;
	}

	private static String number(double v) {
		return v == Math.rint(v) && Math.abs(v) < 1e9 ? String.valueOf((long) v) : String.valueOf(v);
	}

	private javafx.scene.Node classes() {
		ExactModel m = m();
		TableView<Integer> t = rows(m.getClasses());
		t.setId("classes");
		TableColumn<Integer, String> name = column("Name", 180, (i, v) -> m.getClassNames()[i]);
		name.setCellFactory(TextFieldTableCell.forTableColumn());
		name.setOnEditCommit(e -> edit(() -> {
			String[] names = m.getClassNames().clone();
			names[e.getRowValue()] = e.getNewValue().trim();
			m.setClassNames(names);
		}));
		TableColumn<Integer, String> type = column("Type", 100, (i, v) -> ExactConstants.CLASS_TYPENAMES[m.getClassTypes()[i]]);
		type.setCellFactory(ChoiceBoxTableCell.forTableColumn(new DefaultStringConverter(), ExactConstants.CLASS_TYPENAMES));
		type.setOnEditCommit(e -> edit(() -> {
			int[] types = m.getClassTypes().clone();
			types[e.getRowValue()] = e.getNewValue().equals(ExactConstants.CLASS_TYPENAMES[1]) ? ExactConstants.CLASS_OPEN : ExactConstants.CLASS_CLOSED;
			m.setClassTypes(types);
		}));
		TableColumn<Integer, String> value = column("Population (closed) / arrival rate (open)", 280, (i, v) -> number(m.getClassData()[i]));
		value.setCellFactory(TextFieldTableCell.forTableColumn());
		value.setOnEditCommit(e -> edit(() -> {
			double[] data = m.getClassData().clone();
			data[e.getRowValue()] = positive(e.getNewValue(), m.getClassTypes()[e.getRowValue()] == ExactConstants.CLASS_CLOSED);
			m.setClassData(data);
		}));
		TableColumn<Integer, String> prio = column("Priority", 80, (i, v) -> String.valueOf(priorities(m)[i]));
		prio.setCellFactory(TextFieldTableCell.forTableColumn());
		prio.setOnEditCommit(e -> edit(() -> {
			int[] p = priorities(m);
			p[e.getRowValue()] = (int) positive(e.getNewValue(), true);
			m.setClassPriorities(p);
		}));
		t.getColumns().add(name);
		t.getColumns().add(type);
		t.getColumns().add(value);
		t.getColumns().add(prio);
		Button add = button("add-class", "Add class", () -> edit(() -> {
			m.resize(m.getStations(), m.getClasses() + 1);
			String[] names = m.getClassNames().clone();
			names[names.length - 1] = "Class" + names.length;
			m.setClassNames(names);
		}));
		Button remove = button("remove-class", "Remove selected", () -> {
			Integer i = t.getSelectionModel().getSelectedItem();
			if (i != null && m.getClasses() > 1) {
				edit(() -> m.deleteClass(i));
			}
		});
		return new VBox(6, t, new HBox(6, add, remove));
	}

	/** The class priorities, padded for classes added after the array was created. */
	private static int[] priorities(ExactModel m) {
		return java.util.Arrays.copyOf(m.getClassPriorities(), m.getClasses());
	}

	private javafx.scene.Node stations() {
		ExactModel m = m();
		TableView<Integer> t = rows(m.getStations());
		t.setId("stations");
		TableColumn<Integer, String> name = column("Name", 180, (i, v) -> m.getStationNames()[i]);
		name.setCellFactory(TextFieldTableCell.forTableColumn());
		name.setOnEditCommit(e -> edit(() -> {
			String[] names = m.getStationNames().clone();
			names[e.getRowValue()] = e.getNewValue().trim();
			m.setStationNames(names);
		}));
		TableColumn<Integer, String> type = column("Type", 220, (i, v) -> ExactConstants.STATION_TYPENAMES[m.getStationTypes()[i]]);
		type.setCellFactory(ChoiceBoxTableCell.forTableColumn(new DefaultStringConverter(), ExactConstants.STATION_TYPENAMES));
		type.setOnEditCommit(e -> edit(() -> {
			int[] types = m.getStationTypes().clone();
			types[e.getRowValue()] = List.of(ExactConstants.STATION_TYPENAMES).indexOf(e.getNewValue());
			m.setStationTypes(types);
		}));
		TableColumn<Integer, String> servers = column("Servers", 80, (i, v) -> String.valueOf(m.getStationServers()[i]));
		servers.setCellFactory(TextFieldTableCell.forTableColumn());
		servers.setOnEditCommit(e -> edit(() -> {
			int[] sv = m.getStationServers().clone();
			sv[e.getRowValue()] = (int) positive(e.getNewValue(), true);
			m.setStationServers(sv);
		}));
		t.getColumns().add(name);
		t.getColumns().add(type);
		t.getColumns().add(servers);
		Button add = button("add-station", "Add station", () -> edit(() -> {
			m.resize(m.getStations() + 1, m.getClasses());
			String[] names = m.getStationNames().clone();
			names[names.length - 1] = "Station" + names.length;
			m.setStationNames(names);
		}));
		Button remove = button("remove-station", "Remove selected", () -> {
			Integer i = t.getSelectionModel().getSelectedItem();
			if (i != null && m.getStations() > 1) {
				edit(() -> m.deleteStation(i));
			}
		});
		Button ld = button("ld-settings", "LD settings...", () -> {
			Integer i = t.getSelectionModel().getSelectedItem();
			if (i == null || m.getStationTypes()[i] != ExactConstants.STATION_LD) {
				new Alert(Alert.AlertType.INFORMATION, "Select a Load Dependent station first.").showAndWait();
			} else {
				ldDialog(i);
			}
		});
		return new VBox(6, t, new HBox(6, add, remove, ld));
	}

	/** Service time of each class at a load-dependent station for every number of customers in it. */
	private void ldDialog(int s) {
		ExactModel m = m();
		double[][][] st = copy3(m.getServiceTimes());
		int n = st[s][0].length;
		TableView<Integer> t = rows(n);
		t.setId("ld-table");
		t.getColumns().add(column("Customers", 90, (i, v) -> String.valueOf(i + 1)));
		for (int c = 0; c < m.getClasses(); c++) {
			int cc = c;
			TableColumn<Integer, String> col = column(m.getClassNames()[c], 110, (i, v) -> format(st[s][cc][i]));
			col.setCellFactory(TextFieldTableCell.forTableColumn());
			col.setOnEditCommit(e -> {
				try {
					st[s][cc][e.getRowValue()] = positive(e.getNewValue(), false);
				} catch (IllegalArgumentException ex) {
					new Alert(Alert.AlertType.ERROR, ex.getMessage()).showAndWait();
				}
				t.refresh();
			});
			t.getColumns().add(col);
		}
		Alert a = new Alert(Alert.AlertType.NONE, null, ButtonType.OK, ButtonType.CANCEL);
		a.setTitle("Load dependent service times: " + m.getStationNames()[s]);
		a.getDialogPane().setContent(new VBox(6, new Label("Service time when there are 1.." + n + " customers in the station (double-click to edit)"), t));
		a.getDialogPane().setPrefWidth(560);
		if (a.showAndWait().orElse(ButtonType.CANCEL) == ButtonType.OK) {
			edit(() -> m.setServiceTimes(st));
		}
	}

	private javafx.scene.Node referenceStation() {
		ExactModel m = m();
		VBox box = new VBox(8, new Label("The station used to compute the system throughput and response time of each closed class (open classes use the "
				+ "arrival process). Its visits cannot be zero."));
		box.setPadding(new Insets(8));
		int[] ref = m.getReferenceStation();
		for (int c = 0; c < m.getClasses(); c++) {
			if (m.getClassTypes()[c] != ExactConstants.CLASS_CLOSED) {
				continue;
			}
			int cc = c;
			ChoiceBox<String> choice = new ChoiceBox<>(FXCollections.observableArrayList(m.getStationNames()));
			choice.setId("reference-" + c);
			choice.setValue(m.getStationNames()[Math.max(0, Math.min(ref[c], m.getStations() - 1))]);
			choice.setOnAction(e -> edit(() -> {
				int[] r = m.getReferenceStation().clone();
				r[cc] = choice.getSelectionModel().getSelectedIndex();
				m.setReferenceStation(r);
			}));
			box.getChildren().add(new HBox(8, new Label(m.getClassNames()[c]), choice));
		}
		return box;
	}

	private static Button button(String id, String text, Runnable r) {
		Button b = new Button(text);
		b.setId(id);
		b.setOnAction(e -> r.run());
		return b;
	}

	private static double positive(String text, boolean whole) {
		try {
			double v = Double.parseDouble(text.trim());
			if (v >= 0 && (!whole || v == Math.rint(v))) {
				return v;
			}
		} catch (NumberFormatException e) {
			// falls through
		}
		throw new IllegalArgumentException(whole ? "Enter a whole number that is not negative." : "Enter a number that is not negative.");
	}

	/** Applies an edit to the model; a rejected value shows a message and the table is rebuilt from the model. */
	private void edit(Runnable change) {
		try {
			change.run();
		} catch (IllegalArgumentException e) {
			new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
		}
		rebuild();
	}

	// ---- matrices

	private void setServiceTime(int[] sc, double v) {
		double[][][] st = copy3(m().getServiceTimes());
		java.util.Arrays.fill(st[sc[0]][sc[1]], v);
		m().setServiceTimes(st);
	}

	private void setVisit(int[] sc, double v) {
		double[][] vs = m().getVisits().clone();
		for (int i = 0; i < vs.length; i++) {
			vs[i] = vs[i].clone();
		}
		vs[sc[0]][sc[1]] = v;
		m().setVisits(vs);
	}

	/** Sets a service demand the way the Swing panel does: one visit and the demand as service time. */
	private void setDemand(int[] sc, double v) {
		double[][][] st = copy3(m().getServiceTimes());
		java.util.Arrays.fill(st[sc[0]][sc[1]], v);
		double[][] vs = m().getVisits().clone();
		for (int i = 0; i < vs.length; i++) {
			vs[i] = vs[i].clone();
		}
		vs[sc[0]][sc[1]] = 1;
		m().setServiceTimes(st);
		m().setVisits(vs);
	}

	private static double[][][] copy3(double[][][] a) {
		double[][][] out = new double[a.length][][];
		for (int i = 0; i < a.length; i++) {
			out[i] = new double[a[i].length][];
			for (int j = 0; j < a[i].length; j++) {
				out[i][j] = a[i][j].clone();
			}
		}
		return out;
	}

	/** Stations by classes grid of numbers; editable when {@code setter} is given. */
	private TableView<Integer> grid(String id, BiFunction<Integer, Integer, Double> get, BiConsumer<int[], Double> setter) {
		ExactModel m = m();
		TableView<Integer> t = rows(m.getStations());
		t.setId(id);
		t.setEditable(setter != null);
		TableColumn<Integer, String> st = column("Station", 160, (i, v) -> m.getStationNames()[i]);
		t.getColumns().add(st);
		for (int c = 0; c < m.getClasses(); c++) {
			int cc = c;
			TableColumn<Integer, String> col = column(m.getClassNames()[c], 110, (i, v) -> format(get.apply(i, cc)));
			if (setter != null) {
				col.setCellFactory(TextFieldTableCell.forTableColumn());
				col.setOnEditCommit(e -> edit(() -> setter.accept(new int[] { e.getRowValue(), cc }, positive(e.getNewValue(), false))));
			}
			t.getColumns().add(col);
		}
		return t;
	}

	private javafx.scene.Node matrix(String title, BiFunction<Integer, Integer, Double> get, BiConsumer<int[], Double> setter) {
		return new VBox(6, new Label(title + " of each class at each station (double-click a cell to edit)"), grid("grid-" + title.toLowerCase().replace(' ', '-'), get, setter));
	}

	private static String format(double v) {
		return Double.isNaN(v) || Double.isInfinite(v) ? "-" : String.format("%.6g", v);
	}

	// ---- solution

	private int iteration;
	private SolverAlgorithm shown;

	private javafx.scene.Node solution() {
		ExactModel m = m();
		List<SolverAlgorithm> fitting = new ArrayList<>();
		for (SolverAlgorithm a : SolverAlgorithm.values()) {
			if (JmvaAnalysis.algorithmFits(m, a)) {
				fitting.add(a);
			}
		}
		if (!fitting.contains(algorithm) && !fitting.isEmpty()) {
			algorithm = fitting.get(0);
		}
		ChoiceBox<SolverAlgorithm> alg = new ChoiceBox<>(FXCollections.observableArrayList(fitting));
		alg.setId("algorithm");
		alg.setValue(algorithm);
		alg.valueProperty().addListener((o, a, b) -> {
			if (b != null) {
				algorithm = b;
			}
		});
		TextField tol = new TextField(String.valueOf(m.getTolerance()));
		tol.setId("tolerance");
		tol.setPrefColumnCount(8);
		TextField samples = new TextField(String.valueOf(m.getMaxSamples()));
		samples.setId("max-samples");
		samples.setPrefColumnCount(8);
		tol.setOnAction(e -> {
			try {
				m.setTolerance(Double.parseDouble(tol.getText().trim()));
			} catch (NumberFormatException ex) {
				tol.setText(String.valueOf(m.getTolerance()));
			}
		});
		samples.setOnAction(e -> {
			try {
				m.setMaxSamples(Integer.parseInt(samples.getText().trim()));
			} catch (NumberFormatException ex) {
				samples.setText(String.valueOf(m.getMaxSamples()));
			}
		});
		tol.focusedProperty().addListener((o, a, b) -> {
			if (!b) {
				tol.getOnAction().handle(null);
			}
		});
		samples.focusedProperty().addListener((o, a, b) -> {
			if (!b) {
				samples.getOnAction().handle(null);
			}
		});
		Button solve = button("solve", "Solve", this::solve);
		HBox controls = new HBox(8, new Label("Algorithm"), alg, new Label("Tolerance"), tol, new Label("Max samples"), samples, solve);
		controls.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
		VBox box = new VBox(8, controls);
		box.setPadding(new Insets(8));
		if (!m.hasResults() || m.getQueueLen().isEmpty()) {
			box.getChildren().add(new Label("No results yet: press Solve."));
			return box;
		}
		List<SolverAlgorithm> have = new ArrayList<>(m.getQueueLen().keySet());
		if (shown == null || !have.contains(shown)) {
			shown = have.contains(m.getAlgorithmType()) ? m.getAlgorithmType() : have.get(0);
		}
		SolverAlgorithm used = shown;
		HBox pick = new HBox(8);
		pick.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
		if (have.size() > 1) {
			ChoiceBox<SolverAlgorithm> which = new ChoiceBox<>(FXCollections.observableArrayList(have));
			which.setId("shown-algorithm");
			which.setValue(used);
			which.valueProperty().addListener((o, a, b) -> {
				shown = b;
				rebuild();
			});
			pick.getChildren().addAll(new Label("Results of"), which);
		}
		int its = m.getIterations();
		if (m.isWhatIf() && its > 1) {
			iteration = Math.min(iteration, its - 1);
			ChoiceBox<String> it = new ChoiceBox<>();
			it.setId("iteration");
			for (int i = 0; i < its; i++) {
				it.getItems().add(String.format("%s = %.6g", m.getWhatIfType(), m.getWhatIfValues()[i]));
			}
			it.getSelectionModel().select(iteration);
			it.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> {
				iteration = b.intValue();
				rebuild();
			});
			pick.getChildren().addAll(new Label("What-if execution"), it);
		} else {
			iteration = 0;
		}
		if (!pick.getChildren().isEmpty()) {
			box.getChildren().add(pick);
		}
		int k = iteration;
		TabPane results = new TabPane();
		results.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
		results.getTabs().add(tab("Number of customers", resultGrid("result-0", m.getQueueLen(used), k, m.getPerStationQ(used), m.getPerClassQ(used), m.getGlobalQ(used))));
		results.getTabs().add(tab("Throughput", resultGrid("result-1", m.getThroughput(used), k, m.getPerStationX(used), m.getPerClassX(used), m.getGlobalX(used))));
		results.getTabs().add(tab("Residence time", resultGrid("result-2", m.getResidTimes(used), k, m.getPerStationResidT(used), m.getPerClassR(used, true), m.getGlobalR(used, true))));
		results.getTabs().add(tab("Response time", resultGrid("result-3", m.getRespTimes(used), k, m.getPerStationRespT(used), null, null)));
		results.getTabs().add(tab("Utilization", resultGrid("result-4", m.getUtilization(used), k, m.getPerStationU(used), null, null)));
		results.getTabs().add(tab("System", systemGrid(used, k)));
		box.getChildren().add(results);
		return box;
	}

	/** Stations by classes of one measure, plus the aggregate over classes (last column) and over stations (last row). */
	private javafx.scene.Node resultGrid(String id, double[][][] d, int k, double[][] perStation, double[][] perClass, double[] global) {
		if (d == null) {
			return new Label("Not available for this model.");
		}
		ExactModel m = m();
		int n = m.getStations();
		TableView<Integer> t = rows(n + 1);
		t.setId(id);
		t.setEditable(false);
		t.getColumns().add(column("Station", 160, (i, v) -> i < n ? m.getStationNames()[i] : "Aggregate"));
		for (int c = 0; c < m.getClasses(); c++) {
			int cc = c;
			t.getColumns().add(column(m.getClassNames()[c], 110, (i, v) -> i < n ? format(d[i][cc][k]) : perClass == null ? "-" : format(perClass[cc][k])));
		}
		t.getColumns().add(column("Aggregate", 110, (i, v) -> i < n ? (perStation == null ? "-" : format(perStation[i][k])) : global == null ? "-" : format(global[k])));
		return t;
	}

	private javafx.scene.Node systemGrid(SolverAlgorithm a, int k) {
		ExactModel m = m();
		String[] cols = { "Throughput", "Number of customers", "System response time", "System response time (no ref. station)", "System power" };
		double[][][][] per = { wrap(m.getPerClassX(a)), wrap(m.getPerClassQ(a)), wrap(m.getPerClassR(a, true)), wrap(m.getPerClassR(a, false)), wrap(m.getPerClassSP(a, true)) };
		double[][] glob = { m.getGlobalX(a), m.getGlobalQ(a), m.getGlobalR(a, true), m.getGlobalR(a, false), m.getGlobalSP(a, true) };
		int n = m.getClasses();
		TableView<Integer> t = rows(n + 1);
		t.setId("result-system");
		t.setEditable(false);
		t.getColumns().add(column("Class", 160, (i, v) -> i < n ? m.getClassNames()[i] : "All classes"));
		for (int j = 0; j < cols.length; j++) {
			int jj = j;
			t.getColumns().add(column(cols[j], 150, (i, v) -> i < n ? (per[jj] == null ? "-" : format(per[jj][0][i][k]))
					: glob[jj] == null ? "-" : format(glob[jj][k])));
		}
		return t;
	}

	private static double[][][] wrap(double[][] d) {
		return d == null ? null : new double[][][] { d };
	}

	private void solve() {
		if (solving) {
			return;
		}
		solving = true;
		stage.getScene().setCursor(javafx.scene.Cursor.WAIT);
		m().setAlgorithmType(algorithm);
		MvaSession s = session;
		Thread t = new Thread(() -> {
			Exception error = null;
			try {
				s.solve();
			} catch (Exception e) {
				error = e;
			}
			Exception err = error;
			javafx.application.Platform.runLater(() -> {
				solving = false;
				stage.getScene().setCursor(javafx.scene.Cursor.DEFAULT);
				if (err != null) {
					Alert a = new Alert(Alert.AlertType.ERROR, err.getMessage() == null ? err.toString() : err.getMessage());
					a.setHeaderText("The model could not be solved");
					a.showAndWait();
				}
				rebuild();
				for (Tab t2 : tabs.getTabs()) {
					if ("tab-solution".equals(t2.getId())) {
						tabs.getSelectionModel().select(t2);
					}
				}
			});
		}, "jmva-fx-solver");
		t.setDaemon(true);
		t.start();
	}

	// ---- files

	private MenuBar menuBar() {
		Menu file = new Menu("File");
		file.getItems().addAll(item("New", KeyCode.N, () -> {
			if (confirmDiscard()) {
				session = MvaSession.create();
				rebuild();
			}
		}), item("Open...", KeyCode.O, this::open), item("Save", KeyCode.S, this::save), item("Save As...", null, this::saveAs),
				item("Close", KeyCode.W, () -> {
					if (confirmDiscard()) {
						stage.close();
					}
				}));
		Menu model = new Menu("Model");
		model.getItems().addAll(item("Solve", KeyCode.R, this::solve), item("Randomize", null, () -> edit(() -> m().randomizeModelData())),
				item("Export results...", null, this::exportResults));
		return new MenuBar(file, model);
	}

	private static MenuItem item(String text, KeyCode key, Runnable r) {
		MenuItem mi = new MenuItem(text);
		mi.setId("menu-" + text.replace(".", "").replace(" ", "").toLowerCase());
		if (key != null) {
			mi.setAccelerator(new KeyCodeCombination(key, KeyCombination.SHORTCUT_DOWN));
		}
		mi.setOnAction(e -> r.run());
		return mi;
	}

	private FileChooser chooser(String title) {
		FileChooser fc = new FileChooser();
		fc.setTitle(title);
		fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JMVA models", "*.jmva"));
		return fc;
	}

	private void open() {
		if (!confirmDiscard()) {
			return;
		}
		File f = chooser("Open model").showOpenDialog(stage);
		if (f != null) {
			try {
				session = MvaSession.open(f);
				rebuild();
			} catch (IOException e) {
				new Alert(Alert.AlertType.ERROR, "Cannot open " + f.getName() + ": " + e.getMessage()).showAndWait();
			}
		}
	}

	private boolean save() {
		return session.file() == null ? saveAs() : write(session.file());
	}

	private boolean saveAs() {
		File f = chooser("Save model").showSaveDialog(stage);
		if (f == null) {
			return false;
		}
		return write(f.getName().contains(".") ? f : new File(f.getPath() + ".jmva"));
	}

	private boolean write(File f) {
		try {
			session.save(f);
			updateTitle();
			return true;
		} catch (IOException e) {
			new Alert(Alert.AlertType.ERROR, "Cannot save " + f.getName() + ": " + e.getMessage()).showAndWait();
			return false;
		}
	}

	/** Writes the results of the shown algorithm and what-if execution as CSV: one block per measure. */
	private void exportResults() {
		ExactModel m = m();
		if (!m.hasResults() || m.getQueueLen().isEmpty()) {
			new Alert(Alert.AlertType.INFORMATION, "Solve the model first.").showAndWait();
			return;
		}
		FileChooser fc = new FileChooser();
		fc.setTitle("Export results");
		fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("CSV", "*.csv"));
		File f = fc.showSaveDialog(stage);
		if (f == null) {
			return;
		}
		SolverAlgorithm a = shown != null && m.getQueueLen().containsKey(shown) ? shown : m.getQueueLen().keySet().iterator().next();
		String[] names = { "Number of customers", "Throughput", "Residence time", "Response time", "Utilization" };
		double[][][][] data = { m.getQueueLen(a), m.getThroughput(a), m.getResidTimes(a), m.getRespTimes(a), m.getUtilization(a) };
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < data.length; i++) {
			if (data[i] == null) {
				continue;
			}
			b.append(names[i]).append(" (").append(a).append(", execution ").append(iteration + 1).append(")\nStation");
			for (String c : m.getClassNames()) {
				b.append(',').append(c);
			}
			b.append('\n');
			for (int s = 0; s < m.getStations(); s++) {
				b.append(m.getStationNames()[s]);
				for (int c = 0; c < m.getClasses(); c++) {
					b.append(',').append(data[i][s][c][Math.min(iteration, data[i][s][c].length - 1)]);
				}
				b.append('\n');
			}
			b.append('\n');
		}
		try {
			java.nio.file.Files.writeString(f.toPath(), b.toString());
		} catch (IOException e) {
			new Alert(Alert.AlertType.ERROR, "Cannot write " + f.getName() + ": " + e.getMessage()).showAndWait();
		}
	}

	private boolean confirmDiscard() {
		if (!session.isDirty()) {
			return true;
		}
		Alert a = new Alert(Alert.AlertType.CONFIRMATION, "Save the changes first?", ButtonType.YES, ButtonType.NO, ButtonType.CANCEL);
		ButtonType r = a.showAndWait().orElse(ButtonType.CANCEL);
		return r == ButtonType.NO || (r == ButtonType.YES && save());
	}

	/** For tests: the names of the tabs. */
	List<String> tabTitles() {
		List<String> out = new ArrayList<>();
		tabs.getTabs().forEach(t -> out.add(t.getText()));
		return out;
	}
}
