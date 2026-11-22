package common.startScreen;

import javafx.application.Application;

/** Entry point for {@link FxStartScreen}: a main class that extends Application cannot start from the classpath. */
public final class FxStartScreenLauncher {

	private FxStartScreenLauncher() {
	}

	public static void main(String[] args) {
		Application.launch(FxStartScreen.class, args);
	}
}
