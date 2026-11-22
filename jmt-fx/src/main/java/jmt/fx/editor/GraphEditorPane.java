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
		ToggleButton select = tool(tools, "tool-select", "Select", state::useSelect);
		ToggleButton connect = tool(tools, "tool-connect", "Connect", state::useConnect);
		select.setSelected(true);
		ToolBar bar = new ToolBar(select, connect, new Separator());
		for (String type : doc.stationTypes()) {
			bar.getItems().add(tool(tools, "add-" + type, type, () -> state.useAdd(type)));
		}
		Button delete = new Button("Delete");
		delete.setId("delete");
		delete.setOnAction(e -> {
			state.deleteSelection();
			canvas.refresh();
		});
		Button undo = new Button("Undo");
		undo.setId("undo");
		undo.setOnAction(e -> undo());
		Button redo = new Button("Redo");
		redo.setId("redo");
		redo.setOnAction(e -> redo());
		Button duplicate = new Button("Duplicate");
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
		bar.getItems().addAll(new Separator(), undo, redo, new Separator(), duplicate, delete, new Separator(), zoomOut, zoomReset, zoomIn);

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
