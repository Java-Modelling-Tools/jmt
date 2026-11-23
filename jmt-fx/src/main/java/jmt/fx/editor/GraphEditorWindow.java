package jmt.fx.editor;

import java.io.File;
import java.io.IOException;
import java.util.Optional;

import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Button;
import javafx.scene.control.Separator;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.VBox;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.BorderPane;
import javafx.stage.FileChooser;
import javafx.stage.Stage;

/** The JavaFX JSIMgraph window: File menu (new, open, save, save as, close) around a {@link GraphEditorPane}. */
public final class GraphEditorWindow {

	private final DocumentService service;
	private final SimulationService simulator;
	private final Stage stage;
	private GraphEditorPane pane;
	private boolean simulating;
	private final BorderPane root = new BorderPane();
	private GraphDocument doc;

	private GraphEditorWindow(DocumentService service, SimulationService simulator, Stage stage) {
		this.service = service;
		this.simulator = simulator;
		this.stage = stage;
	}

	/** Opens a window on a new empty document, without a Simulate menu. */
	public static Stage show(DocumentService service) {
		return show(service, null);
	}

	/** Opens a window on a new empty document; {@code simulator} may be null. */
	public static Stage show(DocumentService service, SimulationService simulator) {
		Stage stage = new Stage();
		GraphEditorWindow w = new GraphEditorWindow(service, simulator, stage);
		w.root.setTop(new VBox(w.menuBar(), w.topBar()));
		w.setDocument(service.create());
		stage.setScene(new Scene(w.root, 1000, 700));
		stage.setOnCloseRequest(e -> {
			if (!w.confirmDiscard()) {
				e.consume();
			}
		});
		stage.show();
		return stage;
	}

	private java.util.List<SimulationService.Measure> lastResults;

	private MenuBar menuBar() {
		Menu file = new Menu("File");
		file.getItems().addAll(item("New", KeyCode.N, this::newDocument), item("Open", KeyCode.O, this::open), item("Save", KeyCode.S, this::save),
				item("Save As...", null, this::saveAs), item("Close", KeyCode.W, this::closeModel), new SeparatorMenuItem(), item("Exit", null, this::closeModel));
		Menu edit = new Menu("Edit");
		edit.getItems().addAll(item("Undo", KeyCode.Z, () -> pane.undo()), item("Redo", KeyCode.Y, () -> pane.redo()), new SeparatorMenuItem(),
				item("Cut", KeyCode.X, this::cut), item("Copy", KeyCode.C, this::copy), item("Paste", KeyCode.V, this::paste),
				item("Delete", null, () -> pane.deleteSelection()), item("Select All", KeyCode.A, () -> pane.selectAll()));
		Menu define = new Menu("Define");
		define.getItems().addAll(item("Customer Classes...", null, () -> {
			ParamDialogs.chooseClass(doc);
			updateTitle();
		}), item("Add Open Class...", null, this::addClass), item("Blocking Region from Selection", null, this::newRegion), item("Blocking Regions...", null, this::editRegions), simulationItem("Performance Indices...", 2), simulationItem("Simulation Parameters...", 1),
				item("What-if Analysis...", null, this::whatIfDialog), new SeparatorMenuItem(), unavailable("Default Parameters..."));
		MenuBar bar = new MenuBar(file, edit, define);
		if (simulator != null) {
			Menu solve = new Menu("Solve");
			solve.getItems().addAll(item("Start Simulation", null, this::simulate), unavailable("Pause Simulation"), item("Stop Simulation", null, () -> {
				cancelled = true;
				simulator.cancel();
			}), new SeparatorMenuItem(), item("Export to JMVA...", null, this::exportToMva), new SeparatorMenuItem(), item("Show Results", null, this::showResults));
			bar.getMenus().add(solve);
		}
		Menu help = new Menu("Help");
		help.getItems().addAll(item("JSIMgraph Help", null, () -> info("JSIMgraph", "Draw the network with the toolbar, double-click a station or a class to set its parameters, "
				+ "then choose Solve > Start Simulation.")), new SeparatorMenuItem(), item("About JSIMgraph", null, () -> info("About JSIMgraph", "JSIMgraph, part of Java Modelling Tools.")));
		bar.getMenus().add(help);
		return bar;
	}

	private MenuItem simulationItem(String text, int section) {
		MenuItem m = item(text, null, () -> {
			maxSeconds = SimulationDialog.show(doc, maxSeconds, section);
			updateTitle();
		});
		return m;
	}

	private static MenuItem unavailable(String text) {
		MenuItem m = new MenuItem(text);
		m.setDisable(true);
		return m;
	}

	private void info(String title, String text) {
		Alert a = new Alert(Alert.AlertType.INFORMATION, text);
		a.setTitle(title);
		a.setHeaderText(null);
		a.showAndWait();
	}

	private void closeModel() {
		if (confirmDiscard()) {
			stage.close();
		}
	}

	private void copy() {
		pane.copy();
	}

	private void cut() {
		copy();
		pane.deleteSelection();
	}

	/** A copy is a new station with the parameters of the copied one, and the connections among the copied stations. */
	private void paste() {
		pane.paste();
	}

	/** Puts the selected stations in a blocking region and opens its dialog. */
	private void newRegion() {
		Object key = pane.state().regionFromSelection();
		pane.refresh();
		if (key == null) {
			info("Blocking region", pane.state().message());
		} else {
			doc.regions().stream().filter(r -> r.key().equals(key)).findFirst().ifPresent(r -> RegionDialog.edit(doc, r));
			pane.refresh();
		}
	}

	private void editRegions() {
		java.util.List<GraphDocument.Region> all = doc.regions();
		if (all.isEmpty()) {
			info("Blocking regions", "The model has no blocking region. Select some stations and use Define > Blocking Region from Selection.");
			return;
		}
		javafx.scene.control.ChoiceDialog<String> pick = new javafx.scene.control.ChoiceDialog<>(all.get(0).name(), all.stream().map(GraphDocument.Region::name).toList());
		pick.setTitle("Blocking regions");
		pick.setHeaderText(null);
		pick.setContentText("Region:");
		pick.showAndWait().ifPresent(n -> all.stream().filter(r -> r.name().equals(n)).findFirst().ifPresent(r -> RegionDialog.edit(doc, r)));
		pane.refresh();
	}

	private void exportToMva() {
		try {
			java.util.List<String> lost = doc.exportToMva();
			if (!lost.isEmpty()) {
				Alert a = new Alert(Alert.AlertType.WARNING, String.join("\n", lost));
				a.setHeaderText("The model was exported with changes");
				a.showAndWait();
			}
		} catch (UnsupportedOperationException e) {
			info("Export to JMVA", "This document cannot be exported.");
		} catch (IllegalStateException e) {
			new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
		}
	}

	private void showResults() {
		if (lastResults == null) {
			info("Results", "No simulation has been run yet.");
		} else {
			ResultsWindow.show(stage, lastResults);
		}
	}

	/** The icon toolbar above the drawing tools, as in the Swing editor. */
	private ToolBar topBar() {
		ToolBar bar = new ToolBar(icon("New", "Create a new model", this::newDocument), icon("Open", "Open a saved model", this::open),
				icon("Save", "Save this model", this::save), new Separator(), icon("Cut", "Cut", this::cut), icon("Copy", "Copy", this::copy),
				icon("Paste", "Paste", this::paste), icon("Delete2", "Delete", () -> pane.deleteSelection()), new Separator(),
				icon("Class", "Define customer classes", () -> {
					ParamDialogs.chooseClass(doc);
					updateTitle();
				}), icon("Measure", "Define performance indices", () -> {
					maxSeconds = SimulationDialog.show(doc, maxSeconds, 2);
					updateTitle();
				}), icon("SimParam", "Define simulation parameters", () -> {
					maxSeconds = SimulationDialog.show(doc, maxSeconds, 1);
					updateTitle();
				}));
		bar.getItems().addAll(icon("Whatif", "Define What-if analysis parameters", this::whatIfDialog), new Separator(),
				icon("toJMVA", "Export current model to JMVA", this::exportToMva), icon("BlockingRegion", "Blocking region from the selection", this::newRegion));
		if (simulator != null) {
			bar.getItems().addAll(new Separator(), icon("Sim", "Start simulation", this::simulate), disabled("Pause", "Pause simulation (not in this preview)"),
					icon("Stop", "Stop simulation", () -> {
						cancelled = true;
						simulator.cancel();
					}), icon("Results", "Show simulation results", this::showResults));
		}
		bar.getItems().addAll(new Separator(), disabled("Options", "Define default parameters (not in this preview)"),
				icon("Help", "Show JSIMgraph help", () -> info("JSIMgraph", "Draw the network with the toolbar, double-click a station or a class to set its parameters, "
						+ "then start the simulation.")));
		return bar;
	}

	private static Button icon(String name, String tip, Runnable r) {
		Button b = Icons.apply(new Button(name), name, tip);
		b.setOnAction(e -> r.run());
		return b;
	}

	private static Button disabled(String name, String tip) {
		Button b = icon(name, tip, () -> {
		});
		b.setDisable(true);
		return b;
	}

	private static MenuItem item(String text, KeyCode key, Runnable r) {
		MenuItem m = new MenuItem(text);
		m.setId("menu-" + text.replace(".", "").replace(" ", "").toLowerCase());
		if (key != null) {
			m.setAccelerator(new KeyCodeCombination(key, KeyCombination.SHORTCUT_DOWN));
		}
		m.setOnAction(e -> r.run());
		return m;
	}

	private void setDocument(GraphDocument d) {
		doc = d;
		pane = new GraphEditorPane(d, this::updateTitle);
		root.setCenter(pane);
		updateTitle();
	}

	private void updateTitle() {
		String name = doc.file() == null ? "untitled" : doc.file().getName();
		stage.setTitle("JSIMgraph - " + name + (doc.isDirty() ? " *" : ""));
	}

	private void addClass() {
		javafx.scene.control.TextInputDialog name = new javafx.scene.control.TextInputDialog("Class" + (doc.classNames().size() + 1));
		name.setTitle("Add open class");
		name.setHeaderText(null);
		name.setContentText("Class name:");
		Optional<String> n = name.showAndWait();
		if (n.isEmpty() || n.get().isBlank()) {
			return;
		}
		javafx.scene.control.TextInputDialog rate = new javafx.scene.control.TextInputDialog("1.0");
		rate.setTitle("Add open class");
		rate.setHeaderText(null);
		rate.setContentText("Arrival rate (jobs per time unit):");
		Optional<String> r = rate.showAndWait();
		if (r.isEmpty()) {
			return;
		}
		try {
			double lambda = Double.parseDouble(r.get().trim());
			if (lambda <= 0) {
				throw new NumberFormatException();
			}
			doc.addOpenClass(n.get().trim(), lambda);
			updateTitle();
		} catch (NumberFormatException e) {
			new Alert(Alert.AlertType.ERROR, "The arrival rate must be a positive number.").showAndWait();
		}
	}

	/** Runs the simulation on a background thread and shows the performance indices when it ends. */
	private void simulate() {
		if (simulating) {
			return;
		}
		simulating = true;
		cancelled = false;
		stage.getScene().setCursor(javafx.scene.Cursor.WAIT);
		GraphDocument d = doc;
		long started = System.nanoTime();
		WhatIf.Setup w = whatIf;
		Thread t = new Thread(() -> {
			try {
				if (w.enabled()) {
					var steps = WhatIf.run(d, simulator, maxSeconds, w);
					javafx.application.Platform.runLater(() -> finishWhatIf(steps, w));
					return;
				}
				var result = simulator.run(d, maxSeconds);
				elapsed = (System.nanoTime() - started) / 1e9;
				javafx.application.Platform.runLater(() -> finishSimulation(result, null));
			} catch (Exception e) {
				javafx.application.Platform.runLater(() -> finishSimulation(null, e));
			}
		}, "jsimgraph-fx-simulation");
		t.setDaemon(true);
		t.start();
	}

	private void finishSimulation(java.util.List<SimulationService.Measure> result, Exception error) {
		simulating = false;
		stage.getScene().setCursor(javafx.scene.Cursor.DEFAULT);
		if (cancelled) {
			return;
		}
		if (error != null) {
			Alert a = new Alert(Alert.AlertType.ERROR, error.getMessage() == null ? error.toString() : error.getMessage());
			a.setHeaderText("The simulation could not be run");
			a.showAndWait();
		} else {
			lastResults = result;
			ResultsWindow.show(stage, result, elapsed);
		}
	}

	private WhatIf.Setup whatIf = WhatIf.Setup.OFF;

	private void whatIfDialog() {
		whatIf = WhatIf.dialog(stage, doc, whatIf);
	}

	private void finishWhatIf(java.util.List<WhatIf.Step> steps, WhatIf.Setup setup) {
		simulating = false;
		stage.getScene().setCursor(javafx.scene.Cursor.DEFAULT);
		updateTitle();
		if (!cancelled) {
			WhatIf.show(stage, steps, setup);
		}
	}

	private volatile double elapsed = Double.NaN;
	private int maxSeconds = 120;
	private volatile boolean cancelled;

	private void newDocument() {
		if (confirmDiscard()) {
			setDocument(service.create());
		}
	}

	private void open() {
		if (!confirmDiscard()) {
			return;
		}
		FileChooser fc = chooser("Open model");
		File f = fc.showOpenDialog(stage);
		if (f != null) {
			try {
				setDocument(service.open(f));
			} catch (IOException e) {
				error("Cannot open " + f.getName(), e);
			}
		}
	}

	private boolean save() {
		return doc.file() == null ? saveAs() : write(doc.file());
	}

	private boolean saveAs() {
		File f = chooser("Save model").showSaveDialog(stage);
		if (f == null) {
			return false;
		}
		if (!f.getName().contains(".")) {
			f = new File(f.getPath() + service.extension());
		}
		return write(f);
	}

	private boolean write(File f) {
		try {
			service.save(doc, f);
			updateTitle();
			return true;
		} catch (IOException e) {
			error("Cannot save " + f.getName(), e);
			return false;
		}
	}

	/** Asks what to do with unsaved changes; true when the caller may go on. */
	private boolean confirmDiscard() {
		if (!doc.isDirty()) {
			return true;
		}
		Alert a = new Alert(Alert.AlertType.WARNING, "Save changes before continuing?", ButtonType.YES, ButtonType.NO, ButtonType.CANCEL);
		a.setTitle("JSIMgraph - Warning");
		Optional<ButtonType> r = a.showAndWait();
		if (r.isEmpty() || r.get() == ButtonType.CANCEL) {
			return false;
		}
		return r.get() == ButtonType.NO || save();
	}

	private FileChooser chooser(String title) {
		FileChooser fc = new FileChooser();
		fc.setTitle(title);
		fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("JSIMgraph models", "*" + service.extension()));
		if (doc.file() != null) {
			fc.setInitialDirectory(doc.file().getParentFile());
		}
		return fc;
	}

	private void error(String header, IOException e) {
		Alert a = new Alert(Alert.AlertType.ERROR, e.getMessage());
		a.setHeaderText(header);
		a.showAndWait();
	}
}
