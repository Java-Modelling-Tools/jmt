package common.startScreen;

import javafx.application.Application;

/**
 * Entry point of the JMT jar: the JavaFX landing window. Command-line use (a command, or a model file to open)
 * and {@code -Djmt.ui=swing} keep the Swing start screen. This is a separate class because a main method in a
 * class that extends Application cannot start from the classpath.
 */
public final class FxStartScreenLauncher {

	private FxStartScreenLauncher() {
	}

	public static void main(String[] args) {
		if (args.length > 0 || "swing".equalsIgnoreCase(System.getProperty("jmt.ui"))) {
			GraphStartScreen.main(args);
		} else {
			Application.launch(FxStartScreen.class, args);
		}
	}
}
