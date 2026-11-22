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
	private final Stage stage;
	private final BorderPane root = new BorderPane();
	private GraphDocument doc;

	private GraphEditorWindow(DocumentService service, Stage stage) {
		this.service = service;
		this.stage = stage;
	}

	/** Opens a window on a new empty document. */
	public static Stage show(DocumentService service) {
		Stage stage = new Stage();
		GraphEditorWindow w = new GraphEditorWindow(service, stage);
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
		return new MenuBar(file);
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
		root.setCenter(new GraphEditorPane(d, this::updateTitle));
		updateTitle();
	}

	private void updateTitle() {
		String name = doc.file() == null ? "untitled" : doc.file().getName();
		stage.setTitle("JSIMgraph (JavaFX preview) - " + name + (doc.isDirty() ? " *" : ""));
	}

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
