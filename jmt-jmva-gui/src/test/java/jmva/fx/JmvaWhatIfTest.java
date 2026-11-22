package jmva.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;

import javafx.scene.chart.LineChart;
import javafx.scene.control.TableView;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

@ExtendWith(ApplicationExtension.class)
class JmvaWhatIfTest {

	private MvaSession session;

	@Start
	void start(Stage ignored) throws Exception {
		session = MvaSession.open(new File("../examples/jmva/2cl_3stat_whatif_servtime.jmva"));
		new JmvaWindow(session);
	}

	private void solve(FxRobot r) throws Exception {
		session.model().discardResults();
		r.clickOn("#tab-solution");
		r.clickOn("#solve");
		for (int i = 0; i < 200 && !session.model().hasResults(); i++) {
			Thread.sleep(100);
		}
		WaitForAsyncUtils.waitForFxEvents();
	}

	@Test
	void whatIfSolveFillsTheGraphAndTheExecutionPicker(FxRobot r) throws Exception {
		assertTrue(session.model().isWhatIf());
		solve(r);
		assertTrue(session.model().getIterations() > 1);
		assertTrue(r.lookup("#iteration").tryQuery().isPresent(), "the what-if execution can be picked");
		assertEquals(session.model().getStations() + 1, r.lookup("#result-0").queryAs(TableView.class).getItems().size(), "aggregate row");
		r.clickOn("#tab-graphs");
		LineChart<?, ?> chart = r.lookup("#graph").queryAs(LineChart.class);
		assertFalse(chart.getData().isEmpty());
		assertEquals(session.model().getIterations(), chart.getData().get(0).getData().size());
	}

	@Test
	void applyingWhatIfNoneRemovesIt(FxRobot r) {
		r.clickOn("#tab-what-if");
		r.clickOn("#whatif-type").clickOn("None");
		r.clickOn("#whatif-apply");
		assertFalse(session.model().isWhatIf());
	}
}
