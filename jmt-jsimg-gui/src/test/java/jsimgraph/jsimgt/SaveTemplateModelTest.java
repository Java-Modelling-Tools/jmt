package jsimgraph.jsimgt;

import static jsimgraph.jsimgt.TestModels.parse;
import static jsimgraph.jsimgt.TestModels.st;
import static jsimgraph.jsimgt.TestModels.template;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import jsimgraph.controller.Mediator;
import jsimgraph.mainGui.JSIMGraphMain;

/** The dialog and the canvas; skipped without a display (run with xvfb-run). */
public class SaveTemplateModelTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static final Supplier<File> NO_FOLDER = () -> null;
	private static final BooleanSupplier YES = () -> true;

	private static <T> T onEdt(Callable<T> c) throws Exception {
		AtomicReference<T> result = new AtomicReference<T>();
		AtomicReference<Exception> failure = new AtomicReference<Exception>();
		SwingUtilities.invokeAndWait(() -> {
			try {
				result.set(c.call());
			} catch (Exception e) {
				failure.set(e);
			}
		});
		if (failure.get() != null) {
			throw failure.get();
		}
		return result.get();
	}

	private static Mediator mediator() throws Exception {
		common.Defaults.set("showDefaultTemplates", "false");
		JSIMGraphMain main = onEdt(JSIMGraphMain::new);
		Field f = JSIMGraphMain.class.getDeclaredField("mediator");
		f.setAccessible(true);
		Mediator m = (Mediator) f.get(main);
		onEdt(() -> {
			m.newModel();
			return null;
		});
		return m;
	}

	private static boolean insert(Mediator m, TemplateSpec spec, Supplier<File> logs, BooleanSupplier replace, String... values) throws Exception {
		return onEdt(() -> {
			m.getModel().resetSaveState(); // no "save changes?" prompt in a test
			JsimgtWizardPanel panel = new JsimgtWizardPanel(m, spec);
			for (int i = 0; i < values.length; i += 2) {
				panel.setValue(values[i], values[i + 1]);
			}
			return panel.insertEmbedded(logs, replace);
		});
	}

	private static TemplateSpec plain(jsimgraph.definitions.JSimGraphModel m) throws JsimgtException {
		return parse(template(m, "", "", ""));
	}

	private static TemplateSpec load(File f) throws Exception {
		try (InputStream in = new FileInputStream(f)) {
			return JsimgtParser.parse(in);
		}
	}

	@Test
	public void savesTheCanvasModelAndInstantiatesItAgain() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		Mediator m = mediator();
		assertTrue(insert(m, plain(TestModels.queue()), NO_FOLDER, YES));
		File dir = folder.newFolder();
		File saved = onEdt(() -> {
			SaveTemplateDialog d = new SaveTemplateDialog(m, dir);
			d.setDetails("Web farm", "me", "web-farm");
			d.setGroup("S", "A");
			d.askFor("Servers at S");
			return d.save(false);
		});
		assertEquals(new File(dir, "web-farm.jsimgt"), saved);
		TemplateSpec spec = load(saved);
		assertEquals(1, spec.embedded().groups.size());
		assertEquals(1, spec.embedded().binds.size());

		assertTrue(insert(m, spec, NO_FOLDER, YES, "n_A", "3"));
		assertEquals(5, m.getModel().getStationKeys().size());
		for (Object k : m.getModel().getStationKeys()) {
			assertNotNull(m.getModel().getStationName(k), onEdt(() -> m.getStationCell(k)));
		}
		assertEquals(3, m.getModel().getForwardConnections(st(m.getModel(), "Src")).size());
	}

	@Test
	public void doesNotOverwriteUnlessToldAndChecksTheFileName() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		Mediator m = mediator();
		insert(m, plain(TestModels.queue()), NO_FOLDER, YES);
		File dir = folder.newFolder();
		File existing = new File(dir, "mine.jsimgt");
		Files.write(existing.toPath(), "keep".getBytes(StandardCharsets.UTF_8));
		onEdt(() -> {
			SaveTemplateDialog d = new SaveTemplateDialog(m, dir);
			d.setDetails("n", "me", "mine");
			try {
				d.save(false);
				fail("overwrote");
			} catch (JsimgtException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains("exists"));
			}
			assertEquals("keep", new String(Files.readAllBytes(existing.toPath()), StandardCharsets.UTF_8));
			d.save(true);
			d.setDetails("n", "me", "../escape");
			try {
				d.save(true);
				fail("bad file name accepted");
			} catch (JsimgtException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains("file name"));
			}
			d.setDetails("n", "", "other");
			try {
				d.save(true);
				fail("no author accepted");
			} catch (JsimgtException expected) {
				assertTrue(expected.getMessage(), expected.getMessage().contains("author"));
			}
			return null;
		});
		assertEquals(3, load(existing).embedded().model.getElementsByTagName("node").getLength());
		assertFalse(new File(dir.getParentFile(), "escape.jsimgt").exists());
	}

	@Test
	public void asksForTheLogFolderAndCancellingChangesNothing() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		Mediator m = mediator();
		insert(m, plain(TestModels.queue()), NO_FOLDER, YES);
		TemplateSpec withLogger = plain(TestModels.queueWithLogger());
		assertFalse(insert(m, withLogger, NO_FOLDER, YES));
		assertEquals(3, m.getModel().getStationKeys().size());
		assertFalse(insert(m, withLogger, () -> folder.getRoot(), () -> false));
		assertEquals(3, m.getModel().getStationKeys().size());
		assertTrue(insert(m, withLogger, () -> folder.getRoot(), YES));
		assertEquals(4, m.getModel().getStationKeys().size());
		assertEquals(folder.getRoot().getAbsolutePath(), m.getModel().getLoggingGlbParameter("path"));
	}
}
