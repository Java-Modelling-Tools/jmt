package jmt.fx;

import java.util.List;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * JavaFX landing window content: one button per tool on the right, the intro links on the left.
 * It knows nothing about the tools; callers pass the launchers, which keeps this module at layer 1.
 */
public final class StartScreenView {

	/** A button with a stable id (for tests and CSS), a label, a tooltip and what it does. */
	public record Entry(String id, String label, String tooltip, Runnable action) {
	}

	private StartScreenView() {
	}

	public static Parent create(String title, List<Entry> links, List<Entry> tools) {
		Label heading = new Label(title);
		heading.setId("title");
		heading.setStyle("-fx-font-weight: bold; -fx-font-size: 16px;");

		VBox left = column(links);
		VBox right = column(tools);
		Region spacer = new Region();
		HBox.setHgrow(spacer, Priority.ALWAYS);

		VBox root = new VBox(10, heading, new HBox(20, left, spacer, right));
		root.setPadding(new Insets(20));
		return root;
	}

	private static VBox column(List<Entry> entries) {
		VBox box = new VBox(12);
		box.setAlignment(Pos.TOP_CENTER);
		for (Entry e : entries) {
			Button b = new Button(e.label());
			b.setId(e.id());
			b.setMaxWidth(Double.MAX_VALUE);
			b.setTooltip(new Tooltip(e.tooltip()));
			b.setOnAction(ev -> e.action().run());
			box.getChildren().add(b);
		}
		return box;
	}
}
