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
		assertEquals(List.of("Classes", "Stations", "Service Demands", "Comment", "Saturation Sectors - Graph", "Convex Hull - Graph", "Utilization - Graph", "All in one", "Saturation Sectors - Text"), window.tabTitles());
		r.clickOn("#tab-stations");
		assertEquals(3, r.lookup("#stations").queryAs(TableView.class).getItems().size());
		r.clickOn("#solve");
		for (int i = 0; i < 100 && !session.model().hasResults(); i++) {
			Thread.sleep(100);
		}
		WaitForAsyncUtils.waitForFxEvents();
		assertTrue(r.lookup("#sectors2d").tryQuery().isPresent(), "two-class models get the sector chart");
		r.clickOn("#tab-convex-hull-graph");
		assertTrue(r.lookup("#hull2d").tryQuery().isPresent(), "and the convex hull");
		r.clickOn("#tab-utilization-graph");
		assertTrue(r.lookup("#utilization").tryQuery().isPresent(), "and the utilization chart");
		r.clickOn("#tab-saturation-sectors-text");
		assertTrue(r.lookup("#sectors").queryAs(TextArea.class).getText().contains("Server1 Server3"));
		r.clickOn("#tab-all-in-one");
		assertTrue(r.lookup("#sectors2d").tryQuery().isPresent());
		r.clickOn("#tab-saturation-sectors-graph");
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
		r.clickOn("#tab-service-demands");
		TableView<?> t = r.lookup("#grid-service-demand").queryAs(TableView.class);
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
		r.clickOn("#solve");
		for (int i = 0; i < 100 && !session.model().hasResults(); i++) {
			Thread.sleep(100);
		}
		WaitForAsyncUtils.waitForFxEvents();
		assertTrue(r.lookup("#sectors3d").tryQuery().isPresent());
		r.clickOn("#tab-convex-hull-graph");
		assertTrue(r.lookup("#hull3d").tryQuery().isPresent(), "three-class models get the 3D hull");
		WaitForAsyncUtils.waitForFxEvents();
		var tags = r.lookup(".label").queryAllAs(javafx.scene.control.Label.class).stream().filter(l -> l.getParent() instanceof javafx.scene.layout.Pane && !l.getText().isEmpty() && l.getLayoutX() != 0)
				.filter(l -> l.getLayoutX() > 20 && l.getLayoutX() < 640 && l.getLayoutY() > 0 && l.getLayoutY() < 520).toList();
		assertTrue(tags.size() >= 3, "the station labels are projected onto the 3D view");
	}
}
