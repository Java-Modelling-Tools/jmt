package jmva.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;

import javafx.scene.control.TableView;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

import solvers.SolverAlgorithm;

/** The JavaFX JMVA window on an example model, driven headlessly through Monocle. */
@ExtendWith(ApplicationExtension.class)
class JmvaWindowTest {

	private MvaSession session;
	private JmvaWindow window;

	@Start
	void start(Stage ignored) throws Exception {
		session = MvaSession.open(new File("../examples/jmva/2cl_3stat_closed.jmva"));
		window = new JmvaWindow(session);
	}

	@Test
	void tabsShowTheModelAndSolveFillsTheSolution(FxRobot r) throws Exception {
		assertEquals(List.of("Description", "Classes", "Stations", "Service times", "Service demands", "Visits", "Reference station", "What-if", "Solution", "Graphs"), window.tabTitles());
		r.clickOn("#tab-classes");
		assertEquals(2, r.lookup("#classes").queryAs(TableView.class).getItems().size());
		r.clickOn("#tab-stations");
		assertEquals(3, r.lookup("#stations").queryAs(TableView.class).getItems().size());
		r.clickOn("#tab-service-times");
		assertEquals(3, r.lookup("#grid-service-time").queryAs(TableView.class).getItems().size());

		session.model().discardResults();
		r.clickOn("#tab-solution");
		r.clickOn("#solve");
		for (int i = 0; i < 100 && !session.model().hasResults(); i++) {
			Thread.sleep(100);
		}
		WaitForAsyncUtils.waitForFxEvents();
		assertTrue(session.model().hasResults());
		assertEquals(0.4612728673960696, session.model().getQueueLen(SolverAlgorithm.EXACT)[0][0][0], 1e-9);
		assertTrue(r.lookup("#result-0").tryQuery().isPresent(), "a results table is shown");
	}

	@Test
	void addingAClassAndAStationGrowsTheTables(FxRobot r) {
		r.clickOn("#tab-classes");
		r.clickOn("#add-class");
		assertEquals(3, session.model().getClasses());
		r.clickOn("#tab-stations");
		r.clickOn("#add-station");
		assertEquals(4, session.model().getStations());
		assertTrue(session.isDirty());
	}
}
