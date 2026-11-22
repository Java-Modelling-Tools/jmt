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
import javafx.scene.layout.StackPane;
import javafx.scene.control.Spinner;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

import jaba.JabaModel;
import jaba.JabaResults;

/** JavaFX JABA, laid out like the Swing wizard: menus, toolbar, a tab per step and Back / Next / Solve / Exit buttons. */
public final class JabaWindow {

	static final String[] TAB_TITLES = { "Classes", "Stations", "Service Demands", "Comment", "Saturation Sectors - Graph", "Convex Hull - Graph",
			"Utilization - Graph", "All in one", "Saturation Sectors - Text" };
	private static final String HINT = "Right-click on the graph to export or zoom it.";

	private final Stage stage;
	private final BorderPane root = new BorderPane();
	private final TabPane tabs = new TabPane();
	private final Button back = new Button("< Back"), next = new Button("Next >"), solveButton = new Button("Solve"), exit = new Button("Exit");
	private JabaSession session;
	private boolean solving;
	/** Service times and visits are entered instead of service demands. */
	private boolean timesAndVisits;

	public static Stage show() {
		return new JabaWindow(JabaSession.create()).stage;
	}

	JabaWindow(JabaSession session) {
		this.session = session;
		stage = new Stage();
		stage.setScene(new Scene(root, 1100, 720));
		tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
		tabs.setSide(javafx.geometry.Side.TOP);
		VBox top = new VBox(menuBar(), toolBar());
		root.setTop(top);
		root.setCenter(tabs);
		solveButton.setId("solve");
		back.setId("back");
		next.setId("next");
		exit.setId("exit");
		solveButton.setOnAction(e -> solve());
		back.setOnAction(e -> tabs.getSelectionModel().selectPrevious());
		next.setOnAction(e -> tabs.getSelectionModel().selectNext());
		exit.setOnAction(e -> {
			if (confirmDiscard()) {
				stage.close();
			}
		});
		HBox buttons = new HBox(8, back, next, solveButton, exit);
		buttons.setAlignment(javafx.geometry.Pos.CENTER);
		buttons.setPadding(new Insets(6));
		root.setBottom(buttons);
		tabs.getSelectionModel().selectedIndexProperty().addListener((o, a, b) -> updateNav());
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

	private boolean solved() {
		JabaModel m = m();
		return m.hasResults() && m.areResultsOK() && m.getResults() != null && m.getResults().getSaturationSectors() != null
				&& !m.getResults().getSaturationSectors().isEmpty();
	}

	private void updateNav() {
		int i = tabs.getSelectionModel().getSelectedIndex();
		back.setDisable(i <= 0);
		next.setDisable(i >= tabs.getTabs().size() - 1);
	}

	/** A tab whose content is built when it is first shown, so results that are not looked at cost nothing. */
	private Tab lazy(String title, java.util.function.Supplier<javafx.scene.Node> content) {
		Tab t = new Tab(title);
		t.setId("tab-" + title.toLowerCase().replace(" - ", "-").replace(' ', '-'));
		Runnable fill = () -> {
			if (t.getContent() == null) {
				t.setContent(content.get());
			}
		};
		t.setUserData(fill);
		t.selectedProperty().addListener((o, a, sel) -> {
			if (sel) {
				fill.run();
			}
		});
		return t;
	}

	private void rebuild() {
		int selected = Math.max(0, tabs.getSelectionModel().getSelectedIndex());
		List<Tab> list = new ArrayList<>();
		list.add(lazy("Classes", this::classes));
		list.add(lazy("Stations", this::stations));
		if (timesAndVisits) {
			list.add(lazy("Service Times", () -> inputTab("Service Times", DESC_TIMES, "Service Demands", true,
					matrix("Service time", (s, c) -> m().getServiceTimes()[s][c][0], this::setServiceTime))));
			list.add(lazy("Visits", () -> inputTab("Visits", DESC_VISITS, "Service Demands", true,
					matrix("Visits", (s, c) -> m().getVisits()[s][c], this::setVisit))));
		} else {
			list.add(lazy("Service Demands", () -> inputTab("Service Demands", DESC_DEMANDS, "Service Times and Visits", false,
					matrix("Service demand", (s, c) -> m().getServiceTimes()[s][c][0] * m().getVisits()[s][c], this::setDemand))));
		}
		list.add(lazy("Comment", this::description));
		list.add(lazy("Saturation Sectors - Graph", this::sectorsTab));
		list.add(lazy("Convex Hull - Graph", this::hullTab));
		list.add(lazy("Utilization - Graph", this::utilizationTab));
		list.add(lazy("All in one", this::allInOne));
		list.add(lazy("Saturation Sectors - Text", this::textTab));
		tabs.getTabs().setAll(list);
		show(Math.min(selected, list.size() - 1));
		updateNav();
		updateTitle();
	}

	/** Selects a tab and makes sure its content exists (a tab that was already selected is not announced again). */
	private void show(int index) {
		tabs.getSelectionModel().select(index);
		Tab t = tabs.getTabs().get(index);
		if (t.getUserData() instanceof Runnable fill) {
			fill.run();
		}
	}

	private void updateTitle() {
		String name = session.file() == null ? "untitled" : session.file().getName();
		stage.setTitle("JABA - " + name + (session.isDirty() ? " *" : ""));
	}

	private static final String DESC_DEMANDS = "Input service demands of each station for each class. If you wish to input service times and visits instead of "
			+ "service demands, press \"Service Times and Visits\".";
	private static final String DESC_TIMES = "Input service times of each station for each class.";
	private static final String DESC_VISITS = "Average number of visits to each station for each class.";

	// ---- menus and toolbar

	private MenuBar menuBar() {
		Menu file = new Menu("File");
		file.getItems().addAll(item("New", KeyCode.N, () -> {
			if (confirmDiscard()) {
				session = JabaSession.create();
				rebuild();
			}
		}), item("Open...", KeyCode.O, this::open), item("Save", KeyCode.S, this::save), item("Save As...", null, this::saveAs),
				new javafx.scene.control.SeparatorMenuItem(), item("Export results...", null, this::exportResults), new javafx.scene.control.SeparatorMenuItem(),
				item("Exit", KeyCode.W, () -> {
					if (confirmDiscard()) {
						stage.close();
					}
				}));
		Menu action = new Menu("Action");
		action.getItems().addAll(item("Solve", KeyCode.R, this::solve), item("Randomize", null, () -> edit(() -> m().randomizeModelData())));
		Menu help = new Menu("Help");
		help.getItems().add(item("About JABA", null, () -> new Alert(Alert.AlertType.INFORMATION,
				"JABA finds the bottlenecks of a closed network with two or three customer classes: the saturation sectors, the convex hull of the "
						+ "service demands and the utilization of each station.").showAndWait()));
		return new MenuBar(file, action, help);
	}

	private javafx.scene.Node toolBar() {
		javafx.scene.control.ToolBar bar = new javafx.scene.control.ToolBar(icon("New", "New model", () -> {
			if (confirmDiscard()) {
				session = JabaSession.create();
				rebuild();
			}
		}), icon("Open", "Open model", this::open), icon("Save", "Save model", this::save), new javafx.scene.control.Separator(),
				icon("Sim", "Solve the model", this::solve), icon("Dice", "Randomize service demands", () -> edit(() -> m().randomizeModelData())),
				new javafx.scene.control.Separator(), icon("Help", "About JABA", () -> new Alert(Alert.AlertType.INFORMATION,
						"JABA finds the bottlenecks of a closed network with two or three customer classes.").showAndWait()));
		return bar;
	}

	private static Button icon(String name, String tip, Runnable r) {
		Button b = new Button();
		var url = JabaWindow.class.getResource("/common/" + name + ".png");
		if (url != null) {
			javafx.scene.image.ImageView v = new javafx.scene.image.ImageView(new javafx.scene.image.Image(url.toExternalForm(), 32, 32, true, true));
			b.setGraphic(v);
		} else {
			b.setText(name);
		}
		b.setTooltip(new javafx.scene.control.Tooltip(tip));
		b.setId("tool-" + name.toLowerCase());
		b.setOnAction(e -> r.run());
		return b;
	}

	// ---- input tabs

	private static TableColumn<Integer, String> column(String title, double width, java.util.function.Function<Integer, String> value) {
		TableColumn<Integer, String> c = new TableColumn<>(title);
		c.setPrefWidth(width);
		c.setSortable(false);
		c.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
		return c;
	}

	private static TableView<Integer> rows(int n) {
		TableView<Integer> t = new TableView<>();
		t.setEditable(true);
		t.getStyleClass().add("jaba-table");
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

	private static Label heading(String title, String text) {
		Label l = new Label(title);
		l.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
		return l;
	}

	private static Label text(String s) {
		Label l = new Label(s);
		l.setWrapText(true);
		return l;
	}

	/** The row-number column of the Swing tables. */
	private static TableColumn<Integer, String> numberColumn() {
		TableColumn<Integer, String> c = column("*", 36, i -> String.valueOf(i + 1));
		c.setStyle("-fx-alignment: CENTER;");
		return c;
	}

	/** The column with the delete button of each row. */
	private TableColumn<Integer, Void> deleteColumn(java.util.function.IntConsumer delete, boolean allowed) {
		TableColumn<Integer, Void> c = new TableColumn<>("");
		c.setPrefWidth(36);
		c.setSortable(false);
		c.setCellFactory(col -> new javafx.scene.control.TableCell<>() {
			private final Button b = new Button("\u2715");
			{
				b.setDisable(!allowed);
				b.setOnAction(e -> delete.accept(getIndex()));
			}

			@Override
			protected void updateItem(Void v, boolean empty) {
				super.updateItem(v, empty);
				setGraphic(empty ? null : b);
			}
		});
		return c;
	}

	private javafx.scene.Node numberRow(String label, int min, int max, int value, java.util.function.IntConsumer resize) {
		Spinner<Integer> sp = new Spinner<>(min, max, value);
		sp.setPrefWidth(70);
		sp.setId("number");
		sp.valueProperty().addListener((o, a, b) -> {
			if (!b.equals(a)) {
				resize.accept(b);
			}
		});
		HBox h = new HBox(6, new Label(label), sp);
		h.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
		return h;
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
		TableColumn<Integer, String> type = column("Type (Closed)", 110, i -> "closed");
		t.getColumns().add(numberColumn());
		t.getColumns().add(name);
		t.getColumns().add(type);
		t.getColumns().add(deleteColumn(i -> {
			if (m.getClasses() > 2) {
				edit(() -> m.deleteClass(i));
			}
		}, m.getClasses() > 2));
		Runnable add = () -> {
			if (m.getClasses() < 3) {
				edit(() -> {
					m.resize(m.getStations(), m.getClasses() + 1);
					String[] names = m.getClassNames().clone();
					names[names.length - 1] = "Class" + names.length;
					m.setClassNames(names);
				});
			}
		};
		Button newClass = button("add-class", "New Class", add);
		newClass.setDisable(m.getClasses() >= 3);
		VBox box = new VBox(10, numberRow("Number (Max=3):", 2, 3, m.getClasses(), n -> {
			while (m.getClasses() < n) {
				add.run();
			}
			while (m.getClasses() > n) {
				edit(() -> m.deleteClass(m.getClasses() - 1));
			}
		}), heading("Classes characteristics", ""), text("Number, customized name and type of classes. JABA works on closed networks with two or three "
				+ "customer classes. You can add classes one by one or define the total number at once."), alignRight(newClass), t);
		box.setPadding(new Insets(10));
		VBox.setVgrow(t, javafx.scene.layout.Priority.ALWAYS);
		return box;
	}

	private static javafx.scene.Node alignRight(javafx.scene.Node n) {
		HBox h = new HBox(n);
		h.setAlignment(javafx.geometry.Pos.CENTER_RIGHT);
		return h;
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
		t.getColumns().add(numberColumn());
		t.getColumns().add(name);
		t.getColumns().add(column("Type", 160, i -> "Load Independent"));
		t.getColumns().add(deleteColumn(i -> {
			if (m.getStations() > 1) {
				edit(() -> m.deleteStation(i));
			}
		}, m.getStations() > 1));
		Runnable add = () -> edit(() -> {
			m.resize(m.getStations() + 1, m.getClasses());
			String[] names = m.getStationNames().clone();
			names[names.length - 1] = "Station" + names.length;
			m.setStationNames(names);
		});
		VBox box = new VBox(10, numberRow("Number:", 1, 100, m.getStations(), n -> {
			while (m.getStations() < n) {
				add.run();
			}
			while (m.getStations() > n) {
				edit(() -> m.deleteStation(m.getStations() - 1));
			}
		}), heading("Stations characteristics", ""), text("Number, customized name and type of stations. You can add stations one by one or define "
				+ "the total number at once."), alignRight(button("add-station", "New Station", add)), t);
		box.setPadding(new Insets(10));
		VBox.setVgrow(t, javafx.scene.layout.Priority.ALWAYS);
		return box;
	}

	/** The Swing layout of the demand tabs: a description column with a switch button, and the table. */
	private javafx.scene.Node inputTab(String title, String description, String switchLabel, boolean toDemands, javafx.scene.Node table) {
		Label d = text(description);
		d.setPrefWidth(250);
		Button sw = button("switch-input", switchLabel, () -> {
			timesAndVisits = !toDemands;
			rebuild();
		});
		VBox left = new VBox(8, heading(title, ""), d);
		BorderPane side = new BorderPane();
		side.setTop(left);
		side.setBottom(sw);
		side.setPadding(new Insets(10));
		side.setPrefWidth(280);
		BorderPane p = new BorderPane(table);
		p.setLeft(side);
		BorderPane.setMargin(table, new Insets(10));
		return p;
	}

	private javafx.scene.Node description() {
		TextArea area = new TextArea(m().getDescription());
		area.setId("description");
		area.textProperty().addListener((o, a, b) -> {
			m().setDescription(b);
			updateTitle();
		});
		VBox box = new VBox(8, heading("Comment", ""), text("Input an optional short comment."), area);
		box.setPadding(new Insets(10));
		VBox.setVgrow(area, javafx.scene.layout.Priority.ALWAYS);
		return box;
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

	/** Sets a service demand the way the Swing panel does: one visit and the demand as service time. */
	private void setDemand(int[] sc, double v) {
		setServiceTime(sc, v);
		double[][] vs = m().getVisits().clone();
		for (int i = 0; i < vs.length; i++) {
			vs[i] = vs[i].clone();
		}
		vs[sc[0]][sc[1]] = 1;
		m().setVisits(vs);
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
		return Double.isNaN(v) || Double.isInfinite(v) ? "-" : String.format("%.3f", v);
	}

	private javafx.scene.Node matrix(String title, BiFunction<Integer, Integer, Double> get, BiConsumer<int[], Double> setter) {
		JabaModel m = m();
		TableView<Integer> t = rows(m.getStations());
		t.setId("grid-" + title.toLowerCase().replace(' ', '-'));
		t.getColumns().add(column("*", 160, i -> m.getStationNames()[i]));
		for (int c = 0; c < m.getClasses(); c++) {
			int cc = c;
			TableColumn<Integer, String> col = column(m.getClassNames()[c], 110, i -> format(get.apply(i, cc)));
			col.setStyle("-fx-alignment: CENTER;");
			col.setCellFactory(TextFieldTableCell.forTableColumn());
			col.setOnEditCommit(e -> edit(() -> setter.accept(new int[] { e.getRowValue(), cc }, nonNegative(e.getNewValue()))));
			t.getColumns().add(col);
		}
		return t;
	}

	// ---- results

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

	private javafx.scene.Node notSolved(String what) {
		Label l = new Label(what + " will be here displayed once you solve the model.");
		l.setId("not-solved");
		StackPane p = new StackPane(l);
		StackPane.setAlignment(l, javafx.geometry.Pos.TOP_CENTER);
		p.setStyle("-fx-background-color: white; -fx-border-color: lightgray;");
		p.setPadding(new Insets(8));
		BorderPane bp = new BorderPane(p);
		bp.setPadding(new Insets(10));
		return bp;
	}

	private static javafx.scene.Node framed(javafx.scene.Node chart, String hint) {
		VBox box = new VBox(6, new javafx.scene.control.ScrollPane(center(chart)), text(hint));
		box.setPadding(new Insets(10));
		VBox.setVgrow(box.getChildren().get(0), javafx.scene.layout.Priority.ALWAYS);
		((javafx.scene.control.ScrollPane) box.getChildren().get(0)).setFitToWidth(true);
		return box;
	}

	private static javafx.scene.Node center(javafx.scene.Node n) {
		HBox h = new HBox(n);
		h.setAlignment(javafx.geometry.Pos.TOP_CENTER);
		h.setStyle("-fx-background-color: white;");
		return h;
	}

	private javafx.scene.Node sectorsTab() {
		if (!solved()) {
			return notSolved("Saturation Sectors");
		}
		JabaModel m = m();
		java.util.Vector<Object> sec = m.getResults().getSaturationSectors();
		return framed(SectorsView.is2D(sec) ? SectorsView.sectors2D(sec, m.getClassNames(), 760, 540) : SectorsView.sectors3D(sec, m.getClassNames(), 440), HINT);
	}

	private javafx.scene.Node hullTab() {
		if (!solved()) {
			return notSolved("Convex Hull");
		}
		JabaModel m = m();
		JabaResults r = m.getResults();
		if (m.getClasses() == 2 && r.getAllConvex() != null) {
			return framed(HullView.hull2D(m, this::moveStation, 820, 520), HINT);
		}
		if (m.getClasses() == 3 && r.getFaces() != null && !r.getFaces().isEmpty()) {
			return framed(HullView.hull3D(m, 640, 520), HINT);
		}
		return notSolved("Convex Hull");
	}

	private javafx.scene.Node utilizationTab() {
		if (!solved()) {
			return notSolved("Utilization");
		}
		JabaModel m = m();
		if (m.getClasses() != 2 || m.getResults().getUtilization() == null) {
			return notSolved("Utilization (available for two classes)");
		}
		return framed(SectorsView.utilization(m.getResults().getUtilization(), m.getStationNames(), m.getClassNames()[0], 820, 520), HINT);
	}

	private javafx.scene.Node allInOne() {
		if (!solved()) {
			return notSolved("Graphs");
		}
		JabaModel m = m();
		JabaResults r = m.getResults();
		java.util.Vector<Object> sec = r.getSaturationSectors();
		javafx.scene.layout.GridPane g = new javafx.scene.layout.GridPane();
		g.setHgap(8);
		g.setVgap(8);
		g.setPadding(new Insets(10));
		if (m.getClasses() == 2) {
			g.add(SectorsView.sectors2D(sec, m.getClassNames(), 520, 340), 0, 0);
			if (r.getAllConvex() != null) {
				g.add(HullView.hull2D(m, this::moveStation, 560, 340), 1, 0);
			}
			if (r.getUtilization() != null) {
				g.add(SectorsView.utilization(r.getUtilization(), m.getStationNames(), m.getClassNames()[0], 520, 300), 0, 1);
			}
		} else {
			g.add(SectorsView.sectors3D(sec, m.getClassNames(), 300), 0, 0);
			if (r.getFaces() != null && !r.getFaces().isEmpty()) {
				g.add(HullView.hull3D(m, 520, 420), 1, 0);
			}
		}
		javafx.scene.control.ScrollPane sp = new javafx.scene.control.ScrollPane(g);
		return sp;
	}

	private javafx.scene.Node textTab() {
		if (!solved()) {
			return notSolved("Saturation Sectors");
		}
		TextArea text = new TextArea(sectorsText(m().getResults()));
		text.setId("sectors");
		text.setEditable(false);
		BorderPane bp = new BorderPane(text);
		bp.setPadding(new Insets(10));
		return bp;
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
				if (solved()) {
					show(4);
				}
			});
		}, "jaba-fx-solver");
		t.setDaemon(true);
		t.start();
	}

	// ---- files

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
