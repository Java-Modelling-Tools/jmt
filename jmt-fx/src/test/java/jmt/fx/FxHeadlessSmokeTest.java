package jmt.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class FxHeadlessSmokeTest {

	private Button button;

	@Start
	void start(Stage stage) {
		button = new Button("before");
		button.setId("b");
		button.setOnAction(e -> button.setText("after"));
		stage.setScene(new Scene(button, 120, 60));
		stage.show();
	}

	@Test
	void clickingTheButtonChangesItsText(FxRobot robot) {
		robot.clickOn("#b");
		assertEquals("after", button.getText());
	}
}
