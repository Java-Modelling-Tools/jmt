package jaba.fx;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import jaba.JabaModel;
import jaba.JabaResults;

/** JavaFX JABA: edit the service demands of a closed network with two or three classes and compute its saturation sectors. */
public final class JabaWindow {

	private final Stage stage;
	private final BorderPane root = new BorderPane();
	private final TabPane tabs = new TabPane();
	private JabaSession session;
	private boolean solving;

	public static Stage show() {
		return new JabaWindow(JabaSession.create()).stage;
	}

	JabaWindow(JabaSession session) {
		this.session = session;
		stage = new Stage();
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

	private JabaModel m() {
		return session.model();
	}

	private void rebuild() {
		int selected = Math.max(0, tabs.getSelectionModel().getSelectedIndex());
		tabs.getTabs().setAll(tab("Description", description()), tab("Classes", classes()), tab("Stations", stations()),
				tab("Service times", matrix("Service time", (s, c) -> m().getServiceTimes()[s][c][0], this::setServiceTime)),
				tab("Visits", matrix("Visits", (s, c) -> m().getVisits()[s][c], this::setVisit)), tab("Solution", new javafx.scene.control.ScrollPane(solution())));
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
		stage.setTitle("JABA (JavaFX preview) - " + name + (session.isDirty() ? " *" : ""));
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

	// ---- tables

	private static TableColumn<Integer, String> column(String title, double width, java.util.function.Function<Integer, String> value) {
		TableColumn<Integer, String> c = new TableColumn<>(title);
		c.setPrefWidth(width);
		c.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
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

	private static Button button(String id, String text, Runnable r) {
		Button b = new Button(text);
		b.setId(id);
		b.setOnAction(e -> r.run());
		return b;
	}

	/** Applies an edit to the model; a rejected value shows a message, and the tables are rebuilt from the model either way. */
	private void edit(Runnable change) {
		try {
			change.run();
		} catch (IllegalArgumentException e) {
			new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
		}
		rebuild();
	}

	private javafx.scene.Node classes() {
		JabaModel m = m();
		TableView<Integer> t = rows(m.getClasses());
		t.setId("classes");
		TableColumn<Integer, String> name = column("Name", 220, i -> m.getClassNames()[i]);
		name.setCellFactory(TextFieldTableCell.forTableColumn());
		name.setOnEditCommit(e -> edit(() -> {
			String[] names = m.getClassNames().clone();
			names[e.getRowValue()] = e.getNewValue().trim();
			m.setClassNames(names);
		}));
		t.getColumns().add(name);
		Button add = button("add-class", "Add class (max 3)", () -> {
			if (m.getClasses() < 3) {
				edit(() -> {
					m.resize(m.getStations(), m.getClasses() + 1);
					String[] names = m.getClassNames().clone();
					names[names.length - 1] = "Class" + names.length;
					m.setClassNames(names);
				});
			}
		});
		Button remove = button("remove-class", "Remove selected (min 2)", () -> {
			Integer i = t.getSelectionModel().getSelectedItem();
			if (i != null && m.getClasses() > 2) {
				edit(() -> m.deleteClass(i));
			}
		});
		return new VBox(6, new Label("JABA works on two or three customer classes."), t, new HBox(6, add, remove));
	}

	private javafx.scene.Node stations() {
		JabaModel m = m();
		TableView<Integer> t = rows(m.getStations());
		t.setId("stations");
		TableColumn<Integer, String> name = column("Name", 220, i -> m.getStationNames()[i]);
		name.setCellFactory(TextFieldTableCell.forTableColumn());
		name.setOnEditCommit(e -> edit(() -> {
			String[] names = m.getStationNames().clone();
			names[e.getRowValue()] = e.getNewValue().trim();
			m.setStationNames(names);
		}));
		t.getColumns().add(name);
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

	private void setServiceTime(int[] sc, double v) {
		double[][][] src = m().getServiceTimes();
		double[][][] st = new double[src.length][][];
		for (int i = 0; i < src.length; i++) {
			st[i] = new double[src[i].length][];
			for (int j = 0; j < src[i].length; j++) {
				st[i][j] = src[i][j].clone();
			}
		}
		st[sc[0]][sc[1]][0] = v;
		m().setServiceTimes(st);
	}

	/** The 2D hull chart lets the user drag a station: its demands become the new service times (one visit) and the model is solved again. */
	private void moveStation(int station, double[] demands) {
		double[][][] src = m().getServiceTimes();
		double[][][] st = new double[src.length][][];
		for (int i = 0; i < src.length; i++) {
			st[i] = new double[src[i].length][];
			for (int j = 0; j < src[i].length; j++) {
				st[i][j] = src[i][j].clone();
			}
		}
		st[station][0][0] = demands[0];
		st[station][1][0] = demands[1];
		m().setServiceTimes(st);
		m().setVisits(m().createUnitaryVisits());
		solve();
	}

	private void setVisit(int[] sc, double v) {
		double[][] vs = m().getVisits().clone();
		for (int i = 0; i < vs.length; i++) {
			vs[i] = vs[i].clone();
		}
		vs[sc[0]][sc[1]] = v;
		m().setVisits(vs);
	}

	private static double nonNegative(String text) {
		try {
			double v = Double.parseDouble(text.trim());
			if (v >= 0) {
				return v;
			}
		} catch (NumberFormatException e) {
			// falls through
		}
		throw new IllegalArgumentException("Enter a number that is not negative.");
	}

	private static String format(double v) {
		return Double.isNaN(v) || Double.isInfinite(v) ? "-" : String.format("%.6g", v);
	}

	private javafx.scene.Node matrix(String title, BiFunction<Integer, Integer, Double> get, BiConsumer<int[], Double> setter) {
		JabaModel m = m();
		TableView<Integer> t = rows(m.getStations());
		t.setId("grid-" + title.toLowerCase().replace(' ', '-'));
		t.getColumns().add(column("Station", 160, i -> m.getStationNames()[i]));
		for (int c = 0; c < m.getClasses(); c++) {
			int cc = c;
			TableColumn<Integer, String> col = column(m.getClassNames()[c], 110, i -> format(get.apply(i, cc)));
			col.setCellFactory(TextFieldTableCell.forTableColumn());
			col.setOnEditCommit(e -> edit(() -> setter.accept(new int[] { e.getRowValue(), cc }, nonNegative(e.getNewValue()))));
			t.getColumns().add(col);
		}
		return new VBox(6, new Label(title + " of each class at each station (double-click a cell to edit). The solver uses service time x visits."), t);
	}

	// ---- solution

	/** The solver reports each sector as small HTML; this turns it into plain lines. */
	static String plain(Object sector) {
		return sector.toString().replace("<br>", "\n").replaceAll("<[^>]*>", "").replaceAll("[ \\t]{2,}", "  ").trim();
	}

	static String sectorsText(JabaResults r) {
		StringBuilder b = new StringBuilder();
		for (Object s : r.getSaturationSectors()) {
			b.append(plain(s)).append("\n\n");
		}
		return b.toString();
	}

	private javafx.scene.Node solution() {
		JabaModel m = m();
		VBox box = new VBox(8, button("solve", "Solve", this::solve));
		box.setPadding(new Insets(8));
		if (!m.hasResults() || !m.areResultsOK() || m.getResults() == null) {
			box.getChildren().add(new Label("No results yet: press Solve."));
			return box;
		}
		JabaResults r = m.getResults();
		TextArea text = new TextArea(sectorsText(r));
		text.setId("sectors");
		text.setEditable(false);
		text.setPrefRowCount(12);
		box.getChildren().addAll(new Label("Saturation sectors: the mixes of customers (fractions of the population per class) that saturate each station"), text);
		java.util.Vector<Object> sec = r.getSaturationSectors();
		if (sec != null && !sec.isEmpty() && (m.getClasses() == 2 || m.getClasses() == 3)) {
			boolean two = SectorsView.is2D(sec);
			box.getChildren().addAll(new Label(two ? "Saturation sectors (two classes)" : "Saturation sectors (three classes: each point is a mix of the classes)"),
					two ? SectorsView.sectors2D(sec, m.getClassNames()) : SectorsView.sectors3D(sec, m.getClassNames()));
		}
		if (m.getClasses() == 2 && r.getUtilization() != null) {
			box.getChildren().addAll(new Label("Utilization of each station as the population mix changes"),
					SectorsView.utilization(r.getUtilization(), m.getStationNames(), m.getClassNames()[0]));
		}
		if (m.getClasses() == 2 && r.getConvex() != null && r.getAllConvex() != null) {
			box.getChildren().addAll(new Label("Convex hull of the service demands"), HullView.hull2D(m, this::moveStation));
		} else if (m.getClasses() == 3 && r.getFaces() != null && !r.getFaces().isEmpty()) {
			box.getChildren().addAll(new Label("Convex hull of the service demands"), HullView.hull3D(m));
		}
		if (m.getClasses() == 2 && r.getConvex() != null) {
			box.getChildren().addAll(new Label("Service demands of the stations (x: " + m.getClassNames()[0] + ", y: " + m.getClassNames()[1]
					+ ") and their convex hull (red)"), ChartMenu.wrap(plot(m, r)));
		}
		return box;
	}

	private static Canvas plot(JabaModel m, JabaResults r) {
		double w = 420, h = 300, pad = 40;
		Canvas c = new Canvas(w, h);
		c.setId("plot");
		double[][][] st = m.getServiceTimes();
		double[][] vs = m.getVisits();
		int n = m.getStations();
		double[] x = new double[n], y = new double[n];
		double max = 1e-9;
		for (int s = 0; s < n; s++) {
			x[s] = st[s][0][0] * vs[s][0];
			y[s] = st[s][1][0] * vs[s][1];
			max = Math.max(max, Math.max(x[s], y[s]));
		}
		double scale = Math.min(w - 2 * pad, h - 2 * pad) / max;
		GraphicsContext g = c.getGraphicsContext2D();
		g.setFill(Color.WHITE);
		g.fillRect(0, 0, w, h);
		g.setStroke(Color.GRAY);
		g.strokeLine(pad, h - pad, w - pad / 2, h - pad);
		g.strokeLine(pad, h - pad, pad, pad / 2);
		g.setStroke(Color.RED);
		g.setLineWidth(2);
		List<java.awt.geom.Point2D> hull = new ArrayList<>(r.getConvex());
		hull.sort(Comparator.comparingDouble(java.awt.geom.Point2D::getX));
		for (int i = 0; i + 1 < hull.size(); i++) {
			g.strokeLine(pad + hull.get(i).getX() * scale, h - pad - hull.get(i).getY() * scale, pad + hull.get(i + 1).getX() * scale,
					h - pad - hull.get(i + 1).getY() * scale);
		}
		g.setFill(Color.BLACK);
		for (int s = 0; s < n; s++) {
			g.fillOval(pad + x[s] * scale - 3, h - pad - y[s] * scale - 3, 6, 6);
			g.fillText(m.getStationNames()[s], pad + x[s] * scale + 6, h - pad - y[s] * scale - 4);
		}
		return c;
	}

	private void solve() {
		if (solving) {
			return;
		}
		solving = true;
		stage.getScene().setCursor(javafx.scene.Cursor.WAIT);
		JabaSession s = session;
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
		}, "jaba-fx-solver");
		t.setDaemon(true);
		t.start();
	}

	// ---- files

	private MenuBar menuBar() {
		Menu file = new Menu("File");
		file.getItems().addAll(item("New", KeyCode.N, () -> {
			if (confirmDiscard()) {
				session = JabaSession.create();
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
		fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JABA models", "*.jaba"));
		return fc;
	}

	private void open() {
		if (!confirmDiscard()) {
			return;
		}
		File f = chooser("Open model").showOpenDialog(stage);
		if (f != null) {
			try {
				session = JabaSession.open(f);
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
		return write(f.getName().contains(".") ? f : new File(f.getPath() + ".jaba"));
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

	private void exportResults() {
		JabaModel m = m();
		if (!m.hasResults() || !m.areResultsOK() || m.getResults() == null) {
			new Alert(Alert.AlertType.INFORMATION, "Solve the model first.").showAndWait();
			return;
		}
		FileChooser fc = new FileChooser();
		fc.setTitle("Export results");
		fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Text", "*.txt"));
		File f = fc.showSaveDialog(stage);
		if (f != null) {
			try {
				java.nio.file.Files.writeString(f.toPath(), sectorsText(m.getResults()));
			} catch (IOException e) {
				new Alert(Alert.AlertType.ERROR, "Cannot write " + f.getName() + ": " + e.getMessage()).showAndWait();
			}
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

	List<String> tabTitles() {
		List<String> out = new ArrayList<>();
		tabs.getTabs().forEach(t -> out.add(t.getText()));
		return out;
	}
}
