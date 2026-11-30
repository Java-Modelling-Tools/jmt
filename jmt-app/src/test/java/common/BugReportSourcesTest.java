package common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import analytical.ExactModel;
import common.definitions.CommonModel;
import common.xml.FileFormat;
import common.xml.ModelLoader;
import common.xml.swing.SwingModelFileView;
import jaba.JabaModel;
import jaba.JabaWizard;
import jmt.framework.gui.report.BugReportSource;
import jmt.framework.gui.report.BugReporter;
import jmva.JMVAWizard;
import jsimgraph.controller.Mediator;
import jsimgraph.mainGui.JSIMGraphMain;
import jsimwiz.JSIMWizMain;
import jsimwiz.definitions.JSIMModel;

/** Each tool with a model hands it over for a report without touching what the user has open. */
public class BugReportSourcesTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	@Before
	public void display() {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		Defaults.set("showDefaultTemplates", "false");
	}

	@After
	public void close() throws Exception {
		if (!GraphicsEnvironment.isHeadless()) {
			edt(() -> {
				for (Window window : Window.getWindows()) {
					window.dispose();
				}
				return null;
			});
		}
	}

	@Test
	public void jsimgraphWritesItsModel() throws Exception {
		JSIMGraphMain window = edt(() -> new JSIMGraphMain());
		Mediator mediator = mediator(window);
		edt(() -> {
			mediator.openModel(example("jsim/qn_models/closed_2class_3stat_switch.jsimg"));
			CommonModel model = mediator.getModel();
			model.setClassName(model.getClassKeys().get(0), "ReportedClass");
			return null;
		});
		File copy = write(window, "JSIMgraph", "jsimg");
		assertTrue(edt(() -> mediator.getModel().toBeSaved()));
		JSIMModel loaded = new JSIMModel();
		load(ModelLoader.JSIM, loaded, copy);
		assertEquals("ReportedClass", loaded.getClassName(loaded.getClassKeys().get(0)));
	}

	@Test
	public void jsimwizWritesItsModel() throws Exception {
		JSIMModel model = new JSIMModel();
		load(ModelLoader.JSIM, model, example("jsim/qn_models/closed_2class_3stat_switch.jsimg"));
		JSIMWizMain window = edt(() -> new JSIMWizMain(model));
		edt(() -> {
			model.setClassName(model.getClassKeys().get(0), "ReportedClass");
			return null;
		});
		File copy = write(window, "JSIMwiz", "jsimw");
		assertTrue(edt(() -> model.toBeSaved()));
		JSIMModel loaded = new JSIMModel();
		load(ModelLoader.JSIM, loaded, copy);
		assertEquals("ReportedClass", loaded.getClassName(loaded.getClassKeys().get(0)));
	}

	@Test
	public void jmvaWritesItsModel() throws Exception {
		ExactModel model = new ExactModel();
		load(ModelLoader.JMVA, model, example("jmva/2cl_3stat_closed.jmva"));
		JMVAWizard window = edt(() -> new JMVAWizard(model));
		model.setDescription("reported");
		File copy = write(window, "JMVA", "jmva");
		assertTrue(model.isChanged());
		assertTrue(new String(Files.readAllBytes(copy.toPath()), StandardCharsets.UTF_8).contains("reported"));
		load(ModelLoader.JMVA, new ExactModel(), copy);
	}

	@Test
	public void jabaWritesItsModel() throws Exception {
		JabaModel model = new JabaModel();
		load(ModelLoader.JABA, model, example("jaba/2cl_3stat_1commonsat.jaba"));
		JabaWizard window = edt(() -> new JabaWizard(model));
		model.setDescription("reported");
		File copy = write(window, "JABA", "jaba");
		assertTrue(model.isChanged());
		assertTrue(new String(Files.readAllBytes(copy.toPath()), StandardCharsets.UTF_8).contains("reported"));
		load(ModelLoader.JABA, new JabaModel(), copy);
	}

	@Test
	public void aFailingSimulationOffersTheReport() throws Exception {
		JSIMGraphMain window = edt(() -> new JSIMGraphMain());
		Mediator mediator = mediator(window);
		final String[] offered = new String[1];
		Timer closer = new Timer(100, new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				for (Window w : Window.getWindows()) {
					if (w instanceof JDialog && w.isShowing()) {
						JOptionPane pane = (JOptionPane) ((JDialog) w).getContentPane().getComponent(0);
						offered[0] = Arrays.toString(pane.getOptions());
						w.dispose();
					}
				}
			}
		});
		closer.start();
		try {
			// from another thread, as the simulation does it
			mediator.handleException(new IllegalStateException("simulation broke"));
		} finally {
			closer.stop();
		}
		assertEquals("[OK, " + BugReporter.MENU_ITEM + "]", offered[0]);
	}

	private File write(Object window, String tool, String extension) throws Exception {
		assertTrue(tool + " cannot hand over its model", window instanceof BugReportSource);
		BugReportSource source = (BugReportSource) window;
		assertEquals(tool, source.toolName());
		assertEquals(extension, source.modelExtension());
		File file = folder.newFile("copy." + extension);
		edt(() -> {
			source.writeModel(file);
			return null;
		});
		return file;
	}

	private static void load(FileFormat format, Object model, File file) {
		ModelLoader loader = new ModelLoader(format, format, new SwingModelFileView(format, format));
		int state = loader.loadModel(model, null, file);
		assertTrue(file + ": " + loader.getFailureMotivation(),
				state == ModelLoader.SUCCESS || state == ModelLoader.WARNING);
	}

	private static File example(String path) {
		return new File("../examples/" + path).getAbsoluteFile();
	}

	private static Mediator mediator(JSIMGraphMain window) throws Exception {
		Field field = JSIMGraphMain.class.getDeclaredField("mediator");
		field.setAccessible(true);
		return (Mediator) field.get(window);
	}

	private static <T> T edt(Callable<T> task) throws Exception {
		FutureTask<T> future = new FutureTask<T>(task);
		SwingUtilities.invokeAndWait(future);
		return future.get();
	}

	@Test
	public void jwatAndJmchOfferTheReportUnderHelp() throws Exception {
		for (javax.swing.JFrame window : new javax.swing.JFrame[] { edt(() -> new jwat.MainJwatWizard()),
				edt(() -> new jmt.jmch.wizard.MainWizard()) }) {
			assertTrue(window.getClass().getName(), edt(() -> offers(window.getRootPane())));
		}
	}

	/** The wizards put their menu bar among the window's contents, so the whole tree is searched. */
	private static boolean offers(java.awt.Component component) {
		if (component instanceof javax.swing.JMenu) {
			javax.swing.JMenu menu = (javax.swing.JMenu) component;
			for (int j = 0; j < menu.getItemCount(); j++) {
				if (menu.getItem(j) != null && BugReporter.MENU_ITEM.equals(menu.getItem(j).getText())) {
					return true;
				}
			}
		}
		if (component instanceof java.awt.Container) {
			for (java.awt.Component child : ((java.awt.Container) component).getComponents()) {
				if (offers(child)) {
					return true;
				}
			}
		}
		return false;
	}
}
