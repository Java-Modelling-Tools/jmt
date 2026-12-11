package gui.fest;

import static org.fest.reflect.core.Reflection.constructor;
import static org.fest.reflect.core.Reflection.field;
import static org.fest.reflect.core.Reflection.staticField;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Dialog;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;
import java.util.function.Function;

import org.fest.swing.core.BasicRobot;
import org.fest.swing.core.Robot;
import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.finder.JFileChooserFinder;
import org.fest.swing.finder.JOptionPaneFinder;
import org.fest.swing.fixture.FrameFixture;
import org.fest.swing.fixture.JFileChooserFixture;
import org.fest.swing.fixture.JOptionPaneFixture;
import org.fest.swing.timing.Condition;
import org.fest.swing.timing.Pause;
import org.fest.swing.timing.Timeout;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import QueueNet.LoadCheck;
import common.Defaults;
import common.controller.DispatcherThread;
import common.definitions.GuiInterface;
import common.definitions.SimulationDefinition;
import jsimgraph.controller.Mediator;
import jsimgraph.mainGui.JSIMGraphMain;

/**
 * GUI path of "save before run": Solve &gt; Start Simulation saves the model first, and does not run when the
 * save is cancelled or fails. The simulation dispatcher and the load check are stubs: no engine runs.
 * Needs a display; see the gui-tests profile.
 */
public class JsimgraphSaveBeforeRunGuiTest {

	private static final File MODEL = new File("../jmt-jsimg-gui/src/test/resources/jsimgraph/overloaded.jsimg");
	private static final long LONG_AGO = 1000000000000L; // 2001

	/** JMT's work folder for the whole test JVM, never the user's. */
	private static final File WORK_DIR = createWorkDir();

	@Rule
	public org.junit.rules.Timeout timeout = org.junit.rules.Timeout.seconds(120);
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Robot robot;
	private Function<File, List<LoadCheck.Overload>> realCheck;
	private BiFunction<GuiInterface, SimulationDefinition, DispatcherThread> realFactory;
	private final List<File> checked = new CopyOnWriteArrayList<File>();

	private FrameFixture window;
	private Mediator mediator;
	private File archive;

	@Before
	@SuppressWarnings("unchecked")
	public void setUp() throws Exception {
		Assume.assumeFalse("FEST needs a display", GraphicsEnvironment.isHeadless());
		Assume.assumeTrue("test model not found: " + MODEL.getAbsolutePath(), MODEL.isFile());
		realCheck = staticField("loadCheck").ofType(Function.class).in(Mediator.class).get();
		realFactory = staticField("dispatcherFactory").ofType(BiFunction.class).in(Mediator.class).get();
		final List<LoadCheck.Overload> overloaded = Collections.singletonList(
				constructor().withParameterTypes(String.class, double.class).in(LoadCheck.Overload.class).newInstance("Queue 2", 1.25));
		staticField("loadCheck").ofType(Function.class).in(Mediator.class).set(new Function<File, List<LoadCheck.Overload>>() {
			@Override
			public List<LoadCheck.Overload> apply(File f) {
				checked.add(f);
				return overloaded;
			}
		});
		staticField("dispatcherFactory").ofType(BiFunction.class).in(Mediator.class)
				.set(new BiFunction<GuiInterface, SimulationDefinition, DispatcherThread>() {
					@Override
					public DispatcherThread apply(GuiInterface gui, SimulationDefinition sd) {
						return new StubDispatcherThread(gui, sd);
					}
				});
		StubDispatcherThread.STARTED.clear();
		StubDispatcherThread.onStart = null;
		// JSIMgraph saves its defaults on start: keep them out of the user's JMT folder, and skip the templates prompt
		System.setProperty("jmt.work.dir", WORK_DIR.getAbsolutePath());
		Defaults.reload();
		Defaults.set("showDefaultTemplates", "false");

		robot = BasicRobot.robotWithNewAwtHierarchy();
		archive = folder.newFile("overloaded.jsimg");
		// the model has a parametric analysis, which runs the engine through PADispatcherThread: turn it off,
		// and drop its stored results, which are parametric results
		String xml = new String(Files.readAllBytes(MODEL.toPath()), StandardCharsets.UTF_8);
		String parametric = "<parametric classPath=\"jmt.gui.common.definitions.parametric.RoutingProbabilitiesParametricAnalysis\" enabled=\"true\">";
		assertTrue("parametric analysis not found in " + MODEL, xml.contains(parametric));
		xml = xml.replace(parametric, parametric.replace("\"true\"", "\"false\"")).replaceAll("(?s)<results.*</results>", "");
		Files.write(archive.toPath(), xml.getBytes(StandardCharsets.UTF_8));
		open(archive);
	}

	@After
	public void tearDown() {
		if (realCheck != null) {
			staticField("loadCheck").ofType(Function.class).in(Mediator.class).set(realCheck);
		}
		if (realFactory != null) {
			staticField("dispatcherFactory").ofType(BiFunction.class).in(Mediator.class).set(realFactory);
		}
		StubDispatcherThread.onStart = null;
		if (robot != null) {
			robot.cleanUp();
		}
		// jmt.work.dir is left set: a JSIMgraph stuck after a timeout may still save its defaults later
	}

	@Test
	public void runSavesTheModelBeforeStartingTheSimulation() {
		assertTrue(archive.setLastModified(LONG_AGO));
		final long[] modifiedAtStart = new long[1];
		StubDispatcherThread.onStart = new Runnable() {
			@Override
			public void run() {
				modifiedAtStart[0] = archive.lastModified();
			}
		};
		run();
		waitForStart();
		assertTrue("the model was not saved before the run", modifiedAtStart[0] > LONG_AGO);
		assertTrue(StubDispatcherThread.STARTED.get(0).simulationFile != null);
	}

	@Test
	public void saveBeforeRunDoesNotShowTheLoadWarning() {
		run();
		waitForStart();
		Pause.pause(new Condition("load check after the save") {
			@Override
			public boolean test() {
				return !checked.isEmpty();
			}
		}, Timeout.timeout(10, TimeUnit.SECONDS));
		Pause.pause(300);
		robot.waitForIdle();
		assertFalse("the run must not stop on the load warning", dialogShowing());
	}

	@Test
	public void unsavedModelAsksWhereToSaveAndCancelDoesNotRun() {
		forgetArchive();
		run();
		JFileChooserFixture chooser = JFileChooserFinder.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot);
		chooser.cancel();
		robot.waitForIdle();
		Pause.pause(500);
		assertEquals("no run after a cancelled save", 0, StubDispatcherThread.STARTED.size());
	}

	@Test
	public void unsavedModelIsSavedWhereTheUserChoosesThenRuns() {
		forgetArchive();
		final File chosen = new File(folder.getRoot(), "chosen.jsimg");
		final boolean[] existsAtStart = new boolean[1];
		StubDispatcherThread.onStart = new Runnable() {
			@Override
			public void run() {
				existsAtStart[0] = chosen.length() > 0;
			}
		};
		run();
		JFileChooserFixture chooser = JFileChooserFinder.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot);
		chooser.fileNameTextBox().setText(chosen.getAbsolutePath());
		chooser.approve();
		waitForStart();
		assertTrue("the chosen file was not written before the run", existsAtStart[0]);
		assertTrue(window.component().getTitle(), window.component().getTitle().contains("chosen.jsimg"));
	}

	@Test
	public void failedSaveShowsTheErrorAndDoesNotRun() {
		Assume.assumeTrue(archive.setWritable(false));
		Assume.assumeFalse("running as a user that can write read-only files", archive.canWrite());
		run();
		JOptionPaneFixture pane = JOptionPaneFinder.findOptionPane().withTimeout(10, TimeUnit.SECONDS).using(robot);
		pane.requireTitle("Error").requireErrorMessage();
		pane.okButton().click();
		robot.waitForIdle();
		Pause.pause(500);
		assertEquals("no run after a failed save", 0, StubDispatcherThread.STARTED.size());
	}

	// ---- helpers ----

	private static File createWorkDir() {
		try {
			File dir = Files.createTempDirectory("jmt-fest-work").toFile();
			dir.deleteOnExit();
			return dir;
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}

	private void open(final File file) {
		JSIMGraphMain main = GuiActionRunner.execute(new GuiQuery<JSIMGraphMain>() {
			@Override
			protected JSIMGraphMain executeInEDT() {
				return new JSIMGraphMain();
			}
		});
		window = new FrameFixture(robot, main);
		mediator = field("mediator").ofType(Mediator.class).in(main).get();
		GuiActionRunner.execute(new GuiQuery<Void>() {
			@Override
			protected Void executeInEDT() {
				mediator.openModel(file);
				return null;
			}
		});
		robot.waitForIdle();
	}

	/** As for a model built from scratch: there is no file to save to yet. */
	private void forgetArchive() {
		field("openedArchive").ofType(File.class).in(mediator).set(null);
	}

	private void run() {
		window.menuItemWithPath("Solve", "Start Simulation").click();
	}

	private void waitForStart() {
		Pause.pause(new Condition("simulation started") {
			@Override
			public boolean test() {
				return !StubDispatcherThread.STARTED.isEmpty();
			}
		}, Timeout.timeout(10, TimeUnit.SECONDS));
	}

	private boolean dialogShowing() {
		return GuiActionRunner.execute(new GuiQuery<Boolean>() {
			@Override
			protected Boolean executeInEDT() {
				for (Window w : Window.getWindows()) {
					if (w instanceof Dialog && w.isShowing()) {
						return true;
					}
				}
				return false;
			}
		});
	}
}
