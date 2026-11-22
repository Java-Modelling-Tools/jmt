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
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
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

	/** A company logo: the image next to a bold caption. */
	public record Logo(String caption, URL image) {
	}

	/** Without logos and at scale 1; see {@link #create(String, List, List, List, double, double)}. */
	public static Parent create(String title, List<Entry> links, List<Entry> tools) {
		return create(title, links, tools, List.of(), 1.0, 1.0);
	}

	/**
	 * The landing window content, laid out like the Swing screen: title on top; the flowchart with logos,
	 * link buttons and the sample animation on its left; the tool buttons at the flowchart's arrow heads.
	 *
	 * @param wScale horizontal GUI scaling, hScale vertical (1.25 on the Swing screen)
	 */
	public static Parent create(String title, List<Entry> links, List<Entry> tools, List<Logo> logos, double wScale, double hScale) {
		Label heading = new Label(title);
		heading.setId("title");
		heading.setStyle("-fx-font-weight: bold; -fx-font-size: 16px;");
		heading.setPadding(new Insets(8, 0, 0, 8));

		double diagramW = 440 * wScale, diagramH = 560 * hScale;
		double inset = DiagramLayout.BUTTON_SIZE - 5; // the Swing diagram panel's top border
		DiagramView diagram = new DiagramView(new DiagramLayout((int) diagramW, wScale, hScale), diagramW + 1, diagramH + inset, inset);

		VBox logoBox = new VBox(4);
		for (Logo l : logos) {
			ImageView img = new ImageView(new Image(l.image().toExternalForm(), 70 * wScale, 70 * hScale, true, true));
			Label caption = new Label(l.caption());
			caption.setStyle("-fx-font-weight: bold;");
			HBox row = new HBox(10, img, caption);
			row.setAlignment(Pos.CENTER_LEFT);
			logoBox.getChildren().add(row);
		}

		VBox linkBox = column(links);
		linkBox.setSpacing(20 * hScale);
		for (var n : linkBox.getChildren()) {
			((Button) n).setPrefSize(150 * wScale, 20 * hScale);
		}
		linkBox.setAlignment(Pos.CENTER);

		QnAnimationView animation = new QnAnimationView();
		BorderPane left = new BorderPane();
		left.setTop(logoBox);
		left.setCenter(linkBox);
		left.setBottom(animation);
		BorderPane.setAlignment(animation, Pos.CENTER);
		left.setPadding(new Insets(40, 0, 0, 0));
		left.setMaxWidth(260 * wScale);
		StackPane diagramArea = new StackPane(diagram, left);
		StackPane.setAlignment(left, Pos.CENTER_LEFT);
		diagramArea.setMinSize(diagramW + 1, diagramH + inset);
		diagramArea.setPrefSize(diagramW + 1, diagramH + inset);
		diagramArea.setMaxSize(diagramW + 1, diagramH + inset);

		Pane toolPane = new Pane();
		double bw = DiagramLayout.BUTTON_SIZE * 3.5 * wScale, bh = DiagramLayout.BUTTON_SIZE * 2.0 * hScale;
		for (int i = 0; i < tools.size(); i++) {
			Button b = button(tools.get(i));
			b.setMinSize(bw, bh);
			b.setPrefSize(bw, bh);
			int[] ys = DiagramLayout.BASE_BUTTON_Y;
			double y = i < ys.length ? ys[i] * hScale : ys[ys.length - 1] * hScale + (i - ys.length + 1) * 100 * hScale;
			b.setLayoutX(5);
			b.setLayoutY(y + inset);
			toolPane.getChildren().add(b);
		}
		toolPane.setMinWidth(bw + 5);
		toolPane.setPrefWidth(bw + 5);

		// the animation only runs while the window is on screen
		diagramArea.sceneProperty().addListener((o, was, scene) -> {
			if (scene == null) {
				animation.stop();
			} else {
				scene.windowProperty().addListener((o2, w0, w) -> {
					if (w == null) {
						animation.stop();
					} else {
						w.showingProperty().addListener((o3, a, showing) -> {
							if (showing) {
								animation.start();
							} else {
								animation.stop();
							}
						});
					}
				});
			}
		});

		HBox body = new HBox(diagramArea, toolPane);
		body.setPadding(new Insets(20));
		VBox root = new VBox(heading, body);
		root.getStylesheets().add(StartScreenView.class.getResource("startscreen.css").toExternalForm());
		return root;
	}

	private static Button button(Entry e) {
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
		return b;
	}

	private static VBox column(List<Entry> entries) {
		VBox box = new VBox(12);
		box.setAlignment(Pos.TOP_CENTER);
		for (Entry e : entries) {
			box.getChildren().add(button(e));
		}
		return box;
	}
}
