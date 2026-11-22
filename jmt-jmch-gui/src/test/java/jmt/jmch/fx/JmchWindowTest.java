package jmt.jmch.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import javafx.scene.control.TableView;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

@ExtendWith(ApplicationExtension.class)
class JmchWindowTest {
	private JmchWindow window;

	@Start
	void start(Stage ignored) {
		window = new JmchWindow();
	}

	@Test
	void anAnimationRunsToTheEndAndFillsTheResults(FxRobot r) throws Exception {
		r.clickOn("#policy-fcfs");
		r.clickOn("#step");
		WaitForAsyncUtils.waitForFxEvents();
		SimPane pane = (SimPane) window.simulationTabForTest().getContent();
		assertEquals(1, pane.playerForTest().model.generated());
		for (int i = 0; i < 500 && !pane.playerForTest().model.finished(); i++) {
			pane.playerForTest().model.step();
		}
		r.interact(() -> pane.playerForTest().step.fire());
		WaitForAsyncUtils.waitForFxEvents();
		for (int i = 0; i < 300 && window.rowsForTest().size() < 2; i++) {
			Thread.sleep(100);
			WaitForAsyncUtils.waitForFxEvents();
		}
		assertTrue(window.rowsForTest().stream().anyMatch(x -> x.type().equals("ANIM")), "animation line");
		assertTrue(window.rowsForTest().stream().anyMatch(x -> x.type().equals("JSIM")), "engine line");
		r.clickOn("#tab-results");
		assertTrue(r.lookup("#results").queryAs(TableView.class).getItems().size() >= 2);
	}

	@Test
	void markovQueueShowsItsMeasures(FxRobot r) {
		r.clickOn("#markov-mm1");
		MarkovPane pane = (MarkovPane) window.simulationTabForTest().getContent();
		assertFalse(pane.metricsForTest().isEmpty());
		// lambda 0.5, S 1.0 -> utilization 0.5
		assertTrue(pane.metricsForTest().get(0).contains("0.5000"), pane.metricsForTest().toString());
	}
}
