package jmt.fx.editor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;

import javafx.stage.Stage;
import javafx.stage.Window;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.testfx.api.FxRobot;
import org.testfx.framework.junit5.ApplicationExtension;
import org.testfx.framework.junit5.Start;

@ExtendWith(ApplicationExtension.class)
class GraphEditorWindowTest {

	private final FakeDocument doc = new FakeDocument();

	private final DocumentService service = new DocumentService() {
		@Override
		public String extension() {
			return ".jsimg";
		}

		@Override
		public GraphDocument create() {
			return doc;
		}

		@Override
		public GraphDocument open(File file) throws IOException {
			throw new IOException("no such model");
		}

		@Override
		public void save(GraphDocument document, File file) {
		}
	};

	private Stage window;

	@Start
	void start(Stage ignored) {
		window = GraphEditorWindow.show(service);
	}

	private String title(FxRobot r) {
		return r.listWindows().stream().filter(Window::isShowing).map(w -> ((Stage) w).getTitle()).filter(t -> t != null && t.startsWith("JSIMgraph"))
				.findFirst().orElseThrow();
	}

	@Test
	void opensOnANewUntitledDocument(FxRobot r) {
		assertEquals("JSIMgraph (JavaFX preview) - untitled", title(r));
	}

	@Test
	void hasTheFileMenuItems(FxRobot r) {
		r.clickOn("File");
		for (String id : new String[] { "menu-new", "menu-open", "menu-save", "menu-saveas", "menu-close" }) {
			assertTrue(r.lookup("#" + id).tryQuery().isPresent(), id);
		}
	}

	@Test
	void anEditPutsAnAsteriskInTheTitle(FxRobot r) {
		r.clickOn("#add-Server");
		var canvas = r.lookup("#canvas").query();
		r.clickOn(canvas.localToScreen(200, 200));
		assertEquals("JSIMgraph (JavaFX preview) - untitled *", title(r));
	}
}
