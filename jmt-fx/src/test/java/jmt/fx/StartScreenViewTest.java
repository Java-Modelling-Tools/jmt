package jmt.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.image.ImageView;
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
	private Scene scene;

	/** Gives the first tool ("jsimw") a real icon: a generated PNG. */
	private static List<Entry> withIcon(List<Entry> tools) {
		try {
			java.io.File png = java.io.File.createTempFile("icon", ".png");
			png.deleteOnExit();
			javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(10, 10, java.awt.image.BufferedImage.TYPE_INT_ARGB), "png", png);
			List<Entry> out = new ArrayList<>(tools);
			Entry first = out.get(0);
			out.set(0, new Entry(first.id(), first.label(), first.tooltip(), first.action(), png.toURI().toURL()));
			return out;
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}

	@Start
	void start(Stage stage) {
		scene = new Scene(StartScreenView.create("JMT test", entries(LINKS), withIcon(entries(TOOLS))), 500, 600);
		stage.setScene(scene);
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

	@Test
	void stylesheetWithHoverColoursIsApplied() {
		assertTrue(scene.getRoot().getStylesheets().stream().anyMatch(u -> u.endsWith("startscreen.css")));
	}

	@Test
	void everyButtonGetsTheHoverStyleClass(FxRobot robot) {
		for (String id : TOOLS) {
			assertTrue(robot.lookup("#" + id).queryAs(Button.class).getStyleClass().contains("start-button"), id);
		}
	}

	@Test
	void buttonWithoutIconHasNoGraphic(FxRobot robot) {
		Button b = robot.lookup("#jmva").queryAs(Button.class);
		assertNull(b.getGraphic());
	}

	@Test
	void buttonWithIconShowsItAboveTheTextAtToolIconSize(FxRobot robot) {
		Button b = robot.lookup("#jsimw").queryAs(Button.class);
		assertNotNull(b.getGraphic());
		assertEquals(ContentDisplay.TOP, b.getContentDisplay());
		assertEquals(StartScreenView.ICON_SIZE, ((ImageView) b.getGraphic()).getImage().getWidth(), 0.5);
	}
}
