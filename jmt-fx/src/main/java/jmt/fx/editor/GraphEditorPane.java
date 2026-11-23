package jmt.fx.editor;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;

/**
 * Editor for one {@link GraphDocument}: a toolbar (select, connect, one button per station type, delete),
 * the canvas, and a status line. Calls {@code onChange} after every redraw so the owner can refresh its title.
 */
public final class GraphEditorPane extends BorderPane {

	private final EditorState state;
	private final GraphCanvas canvas;

	public GraphEditorPane(GraphDocument doc, Runnable onChange) {
		state = new EditorState(doc);
		Label status = new Label();
		canvas = new GraphCanvas(doc, state, () -> {
			status.setText(state.message());
			onChange.run();
		});

		ToggleGroup tools = new ToggleGroup();
		ToggleButton select = Icons.apply(tool(tools, "tool-select", "Select", state::useSelect), "Select", "Select");
		ToggleButton connect = Icons.apply(tool(tools, "tool-connect", "Connect", state::useConnect), "Link", "Draw a connection between two stations");
		select.setSelected(true);
		ToolBar bar = new ToolBar(select, new Separator());
		// the Swing editor's order; types it does not offer (the terminal) are left out
		java.util.List<String> order = java.util.List.of("Source", "Sink", "Router", "Delay", "Server", "Queue", "Fork", "Join", "Scaler", "Semaphore", "Logger",
				"ClassSwitch", "Place", "Transition");
		java.util.List<String> types = new java.util.ArrayList<>(doc.stationTypes());
		types.removeIf(t -> !order.contains(t));
		types.sort(java.util.Comparator.comparingInt(order::indexOf));
		for (String type : types) {
			bar.getItems().add(Icons.apply(tool(tools, "add-" + type, type, () -> state.useAdd(type)), iconFor(type), "Insert a new " + type));
		}
		Button delete = Icons.apply(new Button("Delete"), "Delete2", "Delete");
		delete.setId("delete");
		delete.setOnAction(e -> {
			state.deleteSelection();
			canvas.refresh();
		});
		Button undo = Icons.apply(new Button("Undo"), "Undo", "Undo");
		undo.setId("undo");
		undo.setOnAction(e -> undo());
		Button redo = Icons.apply(new Button("Redo"), "Redo", "Redo");
		redo.setId("redo");
		redo.setOnAction(e -> redo());
		Button duplicate = Icons.apply(new Button("Duplicate"), "Copy", "Duplicate the selected station");
		duplicate.setId("duplicate");
		duplicate.setOnAction(e -> duplicate());
		Button zoomIn = new Button("Zoom +");
		zoomIn.setId("zoom-in");
		zoomIn.setOnAction(e -> zoom(zoom * 1.25));
		Button zoomOut = new Button("Zoom -");
		zoomOut.setId("zoom-out");
		zoomOut.setOnAction(e -> zoom(zoom / 1.25));
		Button zoomReset = new Button("100%");
		zoomReset.setId("zoom-reset");
		zoomReset.setOnAction(e -> zoom(1));
		bar.getItems().addAll(connect, new Separator(), undo, redo, new Separator(), duplicate, delete, new Separator(), zoomOut, zoomReset, zoomIn);

		// after a station is placed the state falls back to Select: keep the toggle in step
		canvas.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_RELEASED, e -> {
			if (state.tool() == EditorState.Tool.SELECT) {
				select.setSelected(true);
			}
		});

		setTop(bar);
		setCenter(new ScrollPane(new javafx.scene.Group(canvas)));
		BorderPane.setMargin(status, new Insets(4, 8, 4, 8));
		setBottom(status);
	}

	/** The Swing icon of a station type; the queue station is drawn with the "Server" image. */
	private static String iconFor(String type) {
		return type.equals("Queue") ? "Server" : type;
	}

	/** Redraws after a change made outside the pane. */
	public void refresh() {
		canvas.refresh();
	}

	public void copy() {
		state.copySelection();
	}

	/** Pastes what the last copy kept, next to the original stations. */
	public void paste() {
		state.paste();
		canvas.refresh();
	}

	public void selectAll() {
		state.selectAll();
		canvas.refresh();
	}

	/** Deletes the selection (the toolbar and menu share this). */
	public void deleteSelection() {
		state.deleteSelection();
		canvas.refresh();
	}

	private ToggleButton tool(ToggleGroup g, String id, String text, Runnable activate) {
		ToggleButton b = new ToggleButton(text);
		b.setId(id);
		b.setToggleGroup(g);
		b.setOnAction(e -> {
			if (b.isSelected()) {
				activate.run();
				canvas.refresh();
			} else {
				b.setSelected(true); // one tool is always active
			}
		});
		return b;
	}

	private double zoom = 1;

	/** Scales the drawing; mouse coordinates stay in model units because JavaFX maps events through the transform. */
	public void zoom(double z) {
		zoom = Math.max(0.25, Math.min(4, z));
		canvas.getTransforms().setAll(new javafx.scene.transform.Scale(zoom, zoom, 0, 0));
	}

	public double zoomLevel() {
		return zoom;
	}

	public void duplicate() {
		state.duplicateSelection();
		canvas.refresh();
	}

	public void undo() {
		state.undo();
		canvas.refresh();
	}

	public void redo() {
		state.redo();
		canvas.refresh();
	}

	public EditorState state() {
		return state;
	}
}
