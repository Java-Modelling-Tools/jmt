package jmt.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.List;

import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

import jmt.fx.StartScreenView.Entry;
import jmt.fx.StartScreenView.Logo;

/** The window is laid out like the Swing screen: logos, links, animation, and tool buttons at the diagram's arrow heads. */
@ExtendWith(ApplicationExtension.class)
class StartScreenLayoutTest {

	private static final double SCALE = 1.25;
	private static final List<String> TOOLS = List.of("jsimw", "jsimg", "jmva", "jmch", "jaba", "jwat");

	@Start
	void start(Stage stage) throws IOException {
		File png = File.createTempFile("logo", ".png");
		png.deleteOnExit();
		javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(10, 10, java.awt.image.BufferedImage.TYPE_INT_ARGB), "png", png);
		List<Entry> tools = TOOLS.stream().map(id -> new Entry(id, id, "tip", () -> { })).toList();
		List<Entry> links = List.of(new Entry("introEng", "Intro", "tip", () -> { }));
		List<Logo> logos = List.of(new Logo("DEIB - Politecnico di Milano", png.toURI().toURL()),
				new Logo("DISIM - Universita dell'Aquila", png.toURI().toURL()));
		stage.setScene(new Scene(StartScreenView.create("JMT test", links, tools, logos, SCALE, SCALE)));
		stage.show();
	}

	@Test
	void bothLogosAreShownWithTheirCaptions(FxRobot robot) {
		assertNotNull(robot.lookup("DEIB - Politecnico di Milano").queryAs(Label.class));
		assertNotNull(robot.lookup("DISIM - Universita dell'Aquila").queryAs(Label.class));
	}

	@Test
	void toolButtonsSitAtTheDiagramButtonLevelsInOrder(FxRobot robot) {
		double previous = -1;
		for (int i = 0; i < TOOLS.size(); i++) {
			Button b = robot.lookup("#" + TOOLS.get(i)).queryAs(Button.class);
			double expected = DiagramLayout.BASE_BUTTON_Y[i] * SCALE + (DiagramLayout.BUTTON_SIZE - 5);
			assertEquals(expected, b.getLayoutY(), 1e-9, TOOLS.get(i));
			assertTrue(b.getLayoutY() > previous);
			previous = b.getLayoutY();
			assertEquals(DiagramLayout.BUTTON_SIZE * 3.5 * SCALE, b.getPrefWidth(), 1e-9);
			assertEquals(DiagramLayout.BUTTON_SIZE * 2.0 * SCALE, b.getPrefHeight(), 1e-9);
		}
	}

	@Test
	void theAnimationCanvasIsPresentAtTheSwingSize(FxRobot robot) {
		QnAnimationView a = robot.lookup(n -> n instanceof QnAnimationView).queryAs(QnAnimationView.class);
		assertEquals(200, a.getWidth(), 0);
		assertEquals(120, a.getHeight(), 0);
	}
}
