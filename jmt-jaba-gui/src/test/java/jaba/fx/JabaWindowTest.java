package jaba.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.util.List;

import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.stage.Stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;
import org.testfx.util.WaitForAsyncUtils;

@ExtendWith(ApplicationExtension.class)
class JabaWindowTest {

	private JabaSession session;
	private JabaWindow window;

	@Start
	void start(Stage ignored) throws Exception {
		session = JabaSession.open(new File("../examples/jaba/2cl_3stat_1commonsat.jaba"));
		window = new JabaWindow(session);
	}

	@Test
	void solveShowsTheSectorsAndThePlot(FxRobot r) throws Exception {
		assertEquals(List.of("Description", "Classes", "Stations", "Service times", "Visits", "Solution"), window.tabTitles());
		r.clickOn("#tab-stations");
		assertEquals(3, r.lookup("#stations").queryAs(TableView.class).getItems().size());
		r.clickOn("#tab-solution");
		r.clickOn("#solve");
		for (int i = 0; i < 100 && !session.model().hasResults(); i++) {
			Thread.sleep(100);
		}
		WaitForAsyncUtils.waitForFxEvents();
		assertTrue(r.lookup("#sectors").queryAs(TextArea.class).getText().contains("Server1 Server3"));
		assertTrue(r.lookup("#plot").tryQuery().isPresent(), "two-class models get a plot");
	}

	@Test
	void classesStayBetweenTwoAndThree(FxRobot r) {
		r.clickOn("#tab-classes");
		r.clickOn("#add-class");
		assertEquals(3, session.model().getClasses());
		r.clickOn("#add-class");
		assertEquals(3, session.model().getClasses());
	}
}
