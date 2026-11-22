package jmt.fx;

import java.net.URL;
import java.util.List;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.util.Duration;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/**
 * JavaFX landing window content: one button per tool on the right, the intro links on the left.
 * It knows nothing about the tools; callers pass the launchers, which keeps this module at layer 1.
 */
public final class StartScreenView {

	/** ICON_SIZE is the Swing screen's 40 px tool icon. */
	static final int ICON_SIZE = 40;

	/** A button with a stable id (for tests and CSS), a label, a tooltip, what it does and an optional icon. */
	public record Entry(String id, String label, String tooltip, Runnable action, URL icon) {
		public Entry(String id, String label, String tooltip, Runnable action) {
			this(id, label, tooltip, action, null);
		}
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
		root.getStylesheets().add(StartScreenView.class.getResource("startscreen.css").toExternalForm());
		return root;
	}

	private static VBox column(List<Entry> entries) {
		VBox box = new VBox(12);
		box.setAlignment(Pos.TOP_CENTER);
		for (Entry e : entries) {
			Button b = new Button(e.label());
			b.setId(e.id());
			b.setMaxWidth(Double.MAX_VALUE);
			b.getStyleClass().add("start-button");
			Tooltip tip = new Tooltip(e.tooltip());
			tip.setShowDelay(Duration.millis(300)); // same delays as the Swing screen
			tip.setShowDuration(Duration.seconds(100));
			b.setTooltip(tip);
			if (e.icon() != null) {
				b.setGraphic(new ImageView(new Image(e.icon().toExternalForm(), ICON_SIZE, ICON_SIZE, true, true)));
				b.setContentDisplay(ContentDisplay.TOP);
			}
			b.setOnAction(ev -> e.action().run());
			box.getChildren().add(b);
		}
		return box;
	}
}
