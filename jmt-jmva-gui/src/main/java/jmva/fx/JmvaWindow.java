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

	private static final String[] MEASURES = { "Number of customers", "Throughput", "Residence time", "Utilization" };

	private final Stage stage;
	private final BorderPane root = new BorderPane();
	private final TabPane tabs = new TabPane();
	private MvaSession session;
	private SolverAlgorithm algorithm = SolverAlgorithm.EXACT;
	private boolean solving;

	public static Stage show() {
		return new JmvaWindow(MvaSession.create()).stage;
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
				tab("Visits", matrix("Visits", (s, c) -> m().getVisits()[s][c], this::setVisit)), tab("Solution", solution()));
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
		t.getColumns().add(name);
		t.getColumns().add(type);
		t.getColumns().add(value);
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
		type.setCellFactory(ChoiceBoxTableCell.forTableColumn(new DefaultStringConverter(), ExactConstants.STATION_TYPENAMES[ExactConstants.STATION_DELAY],
				ExactConstants.STATION_TYPENAMES[ExactConstants.STATION_LI]));
		type.setOnEditCommit(e -> edit(() -> {
			int[] types = m.getStationTypes().clone();
			types[e.getRowValue()] = e.getNewValue().equals(ExactConstants.STATION_TYPENAMES[ExactConstants.STATION_DELAY]) ? ExactConstants.STATION_DELAY
					: ExactConstants.STATION_LI;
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
		return new VBox(6, t, new HBox(6, add, remove));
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
		st[sc[0]][sc[1]][0] = v;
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

	private javafx.scene.Node solution() {
		ExactModel m = m();
		ChoiceBox<SolverAlgorithm> alg = new ChoiceBox<>(FXCollections.observableArrayList(SolverAlgorithm.values()));
		alg.setId("algorithm");
		alg.setValue(algorithm);
		alg.valueProperty().addListener((o, a, b) -> algorithm = b);
		Button solve = button("solve", "Solve", this::solve);
		VBox box = new VBox(8, new HBox(8, new Label("Algorithm"), alg, solve));
		box.setPadding(new Insets(8));
		if (!m.hasResults() || m.getQueueLen(m.getAlgorithmType()) == null) {
			box.getChildren().add(new Label("No results yet: press Solve."));
			return box;
		}
		SolverAlgorithm used = m.getAlgorithmType();
		TabPane results = new TabPane();
		results.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
		double[][][][] data = { m.getQueueLen(used), m.getThroughput(used), m.getResidTimes(used), m.getUtilization(used) };
		for (int k = 0; k < MEASURES.length; k++) {
			double[][][] d = data[k];
			if (d != null) {
				results.getTabs().add(tab(MEASURES[k], grid("result-" + k, (s, c) -> d[s][c][0], null)));
			}
		}
		box.getChildren().add(results);
		return box;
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
				tabs.getSelectionModel().select(tabs.getTabs().size() - 1);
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
		model.getItems().add(item("Solve", KeyCode.R, this::solve));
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
