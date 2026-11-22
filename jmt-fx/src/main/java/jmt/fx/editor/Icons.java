package jmt.fx.editor;

import javafx.scene.Node;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;

/** The Swing toolbar icons, found on the classpath of the full application ({@code /common/<name>.png|gif}). */
public final class Icons {
	private static final java.util.Map<String, Image> CACHE = new java.util.HashMap<>();

	private static final String FLAT = "-fx-background-color: transparent; -fx-padding: 3; -fx-border-color: transparent;";
	private static final String RAISED = "-fx-background-color: #d8d8d8; -fx-padding: 3; -fx-border-color: #aaa; -fx-border-radius: 2; -fx-background-radius: 2;";

	private Icons() {
	}

	/** The icon, or null when it is not on the classpath (unit tests of the editor have no images). */
	public static Node icon(String name) {
		Image img = CACHE.computeIfAbsent(name, n -> {
			for (String ext : new String[] { ".png", ".gif" }) {
				try (java.io.InputStream in = Icons.class.getResourceAsStream("/common/" + n + ext)) {
					if (in != null) {
						return new Image(in);
					}
				} catch (java.io.IOException e) {
					// no icon: the button keeps its text
				}
			}
			return null;
		});
		if (img == null) {
			return null;
		}
		ImageView v = new ImageView(img);
		v.setFitWidth(26);
		v.setFitHeight(26);
		v.setPreserveRatio(true);
		v.setSmooth(true);
		return v;
	}

	/** Gives the button the icon (and its text as a tooltip) when the image exists; otherwise it keeps its text. */
	public static <T extends ButtonBase> T apply(T b, String iconName, String tip) {
		Node icon = iconName == null ? null : icon(iconName);
		if (icon != null) {
			b.setGraphic(icon);
			b.setText(null);
			b.getStyleClass().add("icon-button");
			b.setStyle(FLAT);
			b.setOnMouseEntered(e -> b.setStyle(RAISED));
			b.setOnMouseExited(e -> b.setStyle(FLAT));
		}
		b.setTooltip(new Tooltip(tip));
		return b;
	}
}
