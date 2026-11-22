package jaba.fx;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;

import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuItem;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Pane;
import javafx.stage.FileChooser;

/** The right-click menu of the Swing charts: original view, zoom in/out, save as an image. */
final class ChartMenu {
	private static final double MIN = 0.25, MAX = 5, STEP = 0.25;

	private ChartMenu() {
	}

	/** @param chart the node to zoom and save; a node with its own layout (not a Group) works best */
	static Node wrap(Node chart) {
		Group zoomed = new Group(chart);
		Pane holder = new Pane(zoomed);
		double[] scale = { 1 };
		Runnable apply = () -> {
			chart.setScaleX(scale[0]);
			chart.setScaleY(scale[0]);
			// a scaled node keeps its layout box, so move it to keep the top-left corner in place
			var b = chart.getLayoutBounds();
			chart.setTranslateX((scale[0] - 1) * b.getWidth() / 2);
			chart.setTranslateY((scale[0] - 1) * b.getHeight() / 2);
			holder.setMinSize(b.getWidth() * scale[0], b.getHeight() * scale[0]);
			holder.setPrefSize(b.getWidth() * scale[0], b.getHeight() * scale[0]);
		};
		MenuItem restore = new MenuItem("Original view"), in = new MenuItem("Zoom in"), out = new MenuItem("Zoom out"), save = new MenuItem("Save as...");
		restore.setOnAction(e -> {
			scale[0] = 1;
			apply.run();
		});
		in.setOnAction(e -> {
			scale[0] = Math.min(MAX, scale[0] + STEP);
			apply.run();
		});
		out.setOnAction(e -> {
			scale[0] = Math.max(MIN, scale[0] - STEP);
			apply.run();
		});
		save.setOnAction(e -> save(chart));
		ContextMenu menu = new ContextMenu(restore, in, out, new javafx.scene.control.SeparatorMenuItem(), save);
		chart.addEventHandler(javafx.scene.input.MouseEvent.MOUSE_PRESSED, e -> {
			if (e.getButton() == MouseButton.SECONDARY) {
				menu.show(chart, e.getScreenX(), e.getScreenY());
				e.consume();
			} else {
				menu.hide();
			}
		});
		return holder;
	}

	static void save(Node chart) {
		FileChooser fc = new FileChooser();
		fc.setTitle("Export view as ...");
		fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("PNG image", "*.png"));
		File f = fc.showSaveDialog(chart.getScene().getWindow());
		if (f == null) {
			return;
		}
		try {
			write(chart, f.getName().contains(".") ? f : new File(f.getPath() + ".png"));
		} catch (IOException ex) {
			new Alert(Alert.AlertType.ERROR, "Cannot write " + f.getName() + ": " + ex.getMessage()).showAndWait();
		}
	}

	static void write(Node chart, File f) throws IOException {
		var params = new javafx.scene.SnapshotParameters();
		params.setTransform(null);
		WritableImage img = chart.snapshot(params, null);
		BufferedImage out = new BufferedImage((int) img.getWidth(), (int) img.getHeight(), BufferedImage.TYPE_INT_ARGB);
		var reader = img.getPixelReader();
		for (int y = 0; y < out.getHeight(); y++) {
			for (int x = 0; x < out.getWidth(); x++) {
				out.setRGB(x, y, reader.getArgb(x, y));
			}
		}
		javax.imageio.ImageIO.write(out, "png", f);
	}
}
