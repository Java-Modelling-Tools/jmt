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
		assertTrue(r.lookup("#sectors2d").tryQuery().isPresent(), "two-class models get the sector chart");
		assertTrue(r.lookup("#utilization").tryQuery().isPresent(), "and the utilization chart");
		assertTrue(r.lookup("#hull2d").tryQuery().isPresent(), "and the convex hull");
		File png = File.createTempFile("jaba-chart", ".png");
		png.deleteOnExit();
		javafx.application.Platform.runLater(() -> {
			try {
				ChartMenu.write(r.lookup("#sectors2d").query(), png);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		WaitForAsyncUtils.waitForFxEvents();
		assertTrue(png.length() > 1000, "the chart can be saved as a png");
	}

	@Test
	void classesStayBetweenTwoAndThree(FxRobot r) {
		r.clickOn("#tab-classes");
		r.clickOn("#add-class");
		assertEquals(3, session.model().getClasses());
		r.clickOn("#add-class");
		assertEquals(3, session.model().getClasses());
	}

	@Test
	void editingACellByTypingChangesTheModel(FxRobot r) {
		r.clickOn("#tab-service-times");
		TableView<?> t = r.lookup("#grid-service-time").queryAs(TableView.class);
		double before = session.model().getServiceTimes()[0][0][0];
		r.doubleClickOn(r.lookup(".table-row-cell").nth(0).lookup(".table-cell").nth(1).queryAs(javafx.scene.Node.class));
		r.write("7.5");
		r.press(javafx.scene.input.KeyCode.ENTER).release(javafx.scene.input.KeyCode.ENTER);
		WaitForAsyncUtils.waitForFxEvents();
		assertEquals(7.5, session.model().getServiceTimes()[0][0][0], 1e-9, "was " + before);
		assertTrue(t.getItems().size() > 0);
	}

	@Test
	void threeClassModelsGetTheTriangle(FxRobot r) throws Exception {
		r.interact(() -> {
			try {
				session = JabaSession.open(new File("../examples/jaba/3cl_3stat_1commonsat.jaba"));
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
			window = new JabaWindow(session);
		});
		r.clickOn("#tab-solution");
		r.clickOn("#solve");
		for (int i = 0; i < 100 && !session.model().hasResults(); i++) {
			Thread.sleep(100);
		}
		WaitForAsyncUtils.waitForFxEvents();
		assertTrue(r.lookup("#sectors3d").tryQuery().isPresent());
		assertTrue(r.lookup("#hull3d").tryQuery().isPresent(), "three-class models get the 3D hull");
		WaitForAsyncUtils.waitForFxEvents();
		var tags = r.lookup(".label").queryAllAs(javafx.scene.control.Label.class).stream().filter(l -> l.getParent() instanceof javafx.scene.layout.Pane && !l.getText().isEmpty() && l.getLayoutX() != 0)
				.filter(l -> l.getLayoutX() > 20 && l.getLayoutX() < 520 && l.getLayoutY() > 0 && l.getLayoutY() < 420).toList();
		assertTrue(tags.size() >= 3, "the station labels are projected onto the 3D view");
	}
}
