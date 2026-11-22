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
		w.root.setTop(w.menuBar());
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

	private MenuBar menuBar() {
		MenuItem neu = item("New", KeyCode.N, this::newDocument);
		MenuItem open = item("Open...", KeyCode.O, this::open);
		MenuItem save = item("Save", KeyCode.S, this::save);
		MenuItem saveAs = item("Save As...", null, this::saveAs);
		MenuItem close = item("Close", KeyCode.W, () -> {
			if (confirmDiscard()) {
				stage.close();
			}
		});
		Menu file = new Menu("File");
		file.getItems().addAll(neu, open, save, saveAs, close);
		Menu edit = new Menu("Edit");
		edit.getItems().addAll(item("Undo", KeyCode.Z, () -> pane.undo()), item("Redo", KeyCode.Y, () -> pane.redo()),
				item("Duplicate station", KeyCode.D, () -> pane.duplicate()));
		Menu model = new Menu("Model");
		model.getItems().add(item("Add open class...", null, this::addClass));
		model.getItems().add(item("Edit class...", null, () -> {
			ParamDialogs.chooseClass(doc);
			updateTitle();
		}));
		MenuBar bar = new MenuBar(file, edit, model);
		if (simulator != null) {
			Menu sim = new Menu("Simulate");
			sim.getItems().add(item("Settings...", null, () -> {
				maxSeconds = SimulationDialog.show(doc, maxSeconds);
				updateTitle();
			}));
			sim.getItems().add(item("Run simulation", KeyCode.R, this::simulate));
			sim.getItems().add(item("Stop simulation", null, () -> {
				cancelled = true;
				simulator.cancel();
			}));
			bar.getMenus().add(sim);
		}
		return bar;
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
		stage.setTitle("JSIMgraph (JavaFX preview) - " + name + (doc.isDirty() ? " *" : ""));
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
		Thread t = new Thread(() -> {
			try {
				var result = simulator.run(d, maxSeconds);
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
			ResultsWindow.show(stage, result);
		}
	}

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
