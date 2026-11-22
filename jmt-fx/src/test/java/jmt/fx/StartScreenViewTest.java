package jmt.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.Scene;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

import jmt.fx.StartScreenView.Entry;

@ExtendWith(ApplicationExtension.class)
class StartScreenViewTest {

	private static final List<String> TOOLS = List.of("jsimw", "jsimg", "jmva", "jmch", "jaba", "jwat");
	private static final List<String> LINKS = List.of("intro", "docs", "credits", "upgrade");

	private final List<String> launched = new ArrayList<>();

	@Start
	void start(Stage stage) {
		stage.setScene(new Scene(StartScreenView.create("JMT test", entries(LINKS), entries(TOOLS)), 500, 600));
		stage.show();
	}

	private List<Entry> entries(List<String> ids) {
		return ids.stream().map(id -> new Entry(id, id.toUpperCase(), "tip " + id, () -> launched.add(id))).toList();
	}

	@Test
	void everyButtonLaunchesItsOwnAction(FxRobot robot) {
		for (String id : TOOLS) {
			robot.clickOn("#" + id);
		}
		for (String id : LINKS) {
			robot.clickOn("#" + id);
		}
		List<String> expected = new ArrayList<>(TOOLS);
		expected.addAll(LINKS);
		assertEquals(expected, launched);
	}
}
