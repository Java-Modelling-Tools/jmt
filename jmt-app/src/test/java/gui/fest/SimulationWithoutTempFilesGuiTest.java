package gui.fest;

import static org.fest.reflect.core.Reflection.field;
import static org.fest.reflect.core.Reflection.method;
import static org.fest.reflect.core.Reflection.staticField;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.BiFunction;

import javax.xml.parsers.DocumentBuilderFactory;

import org.fest.swing.core.BasicRobot;
import org.fest.swing.core.Robot;
import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.fixture.FrameFixture;
import org.fest.swing.timing.Condition;
import org.fest.swing.timing.Pause;
import org.fest.swing.timing.Timeout;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.w3c.dom.Document;

import common.Defaults;
import common.controller.DispatcherThread;
import common.definitions.GuiInterface;
import common.definitions.SimulationDefinition;
import jsimgraph.controller.Mediator;
import jsimgraph.mainGui.JSIMGraphMain;
import jsimwiz.JSIMWizMain;

/**
 * GUI path of #23: JSIMgraph and JSIMwiz hand the model to the simulator in memory and leave no
 * ~JModelSimulation*.xml file in the temp folder. The dispatcher is a stub: no engine runs.
 * Needs a display; see the gui-tests profile.
 */
public class SimulationWithoutTempFilesGuiTest {

	private static final File MODEL = new File("../examples/jsim/qn_models/open_1class_1stat_mm1k.jsimg");
	private static final File TEMP = new File(System.getProperty("java.io.tmpdir"));
	/** JMT's work folder for the whole test JVM, never the user's. */
	private static final File WORK_DIR = createWorkDir();

	@Rule
	public org.junit.rules.Timeout timeout = org.junit.rules.Timeout.seconds(120);
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Robot robot;
	private BiFunction<GuiInterface, SimulationDefinition, DispatcherThread> realGraphFactory;
	private BiFunction<GuiInterface, SimulationDefinition, DispatcherThread> realWizFactory;
	private File model;
	private Set<String> tempFilesBefore;

	@Before
	@SuppressWarnings("unchecked")
	public void setUp() throws Exception {
		Assume.assumeFalse("FEST needs a display", GraphicsEnvironment.isHeadless());
		Assume.assumeTrue("example model not found: " + MODEL.getAbsolutePath(), MODEL.isFile());
		BiFunction<GuiInterface, SimulationDefinition, DispatcherThread> stub = new BiFunction<GuiInterface, SimulationDefinition, DispatcherThread>() {
			@Override
			public DispatcherThread apply(GuiInterface gui, SimulationDefinition sd) {
				return new StubDispatcherThread(gui, sd);
			}
		};
		realGraphFactory = staticField("dispatcherFactory").ofType(BiFunction.class).in(Mediator.class).get();
		realWizFactory = staticField("dispatcherFactory").ofType(BiFunction.class).in(JSIMWizMain.class).get();
		staticField("dispatcherFactory").ofType(BiFunction.class).in(Mediator.class).set(stub);
		staticField("dispatcherFactory").ofType(BiFunction.class).in(JSIMWizMain.class).set(stub);
		StubDispatcherThread.STARTED.clear();
		// JSIMgraph and JSIMwiz save their defaults: keep them out of the user's JMT folder, skip the templates prompt
		System.setProperty("jmt.work.dir", WORK_DIR.getAbsolutePath());
		Defaults.reload();
		Defaults.set("showDefaultTemplates", "false");
		Defaults.save();

		// a copy without the stored results, so that the run does not ask to overwrite them
		String xml = new String(Files.readAllBytes(MODEL.toPath()), StandardCharsets.UTF_8);
		assertTrue("results not found in " + MODEL, xml.contains("</results>"));
		model = folder.newFile("mm1k.jsimg");
		Files.write(model.toPath(), xml.replaceAll("(?s)<results.*</results>", "").getBytes(StandardCharsets.UTF_8));

		robot = BasicRobot.robotWithNewAwtHierarchy();
		tempFilesBefore = modelTempFiles();
	}

	@After
	public void tearDown() {
		if (realGraphFactory != null) {
			staticField("dispatcherFactory").ofType(BiFunction.class).in(Mediator.class).set(realGraphFactory);
		}
		if (realWizFactory != null) {
			staticField("dispatcherFactory").ofType(BiFunction.class).in(JSIMWizMain.class).set(realWizFactory);
		}
		if (robot != null) {
			robot.cleanUp();
		}
		// jmt.work.dir is left set: a window stuck after a timeout may still save its defaults later
	}

	@Test
	public void jsimgraphRunsTheModelFromMemory() throws Exception {
		JSIMGraphMain main = GuiActionRunner.execute(new GuiQuery<JSIMGraphMain>() {
			@Override
			protected JSIMGraphMain executeInEDT() {
				return new JSIMGraphMain();
			}
		});
		FrameFixture window = new FrameFixture(robot, main);
		final Mediator mediator = field("mediator").ofType(Mediator.class).in(main).get();
		GuiActionRunner.execute(new GuiQuery<Void>() {
			@Override
			protected Void executeInEDT() {
				mediator.openModel(model);
				return null;
			}
		});
		robot.waitForIdle();
		window.menuItemWithPath("Solve", "Start Simulation").click();
		assertRanFromMemory();
	}

	@Test
	public void jsimwizRunsTheModelFromMemory() throws Exception {
		final JSIMWizMain wizard = GuiActionRunner.execute(new GuiQuery<JSIMWizMain>() {
			@Override
			protected JSIMWizMain executeInEDT() {
				return new JSIMWizMain();
			}
		});
		FrameFixture window = new FrameFixture(robot, wizard);
		window.show();
		GuiActionRunner.execute(new GuiQuery<Void>() {
			@Override
			protected Void executeInEDT() {
				method("openFile").withParameterTypes(File.class).in(wizard).invoke(model);
				return null;
			}
		});
		robot.waitForIdle();
		window.menuItemWithPath("Simulation", "Start Simulation").click();
		assertRanFromMemory();
	}

	// ---- helpers ----

	/** The run got the model as XML in memory, and no model file was written to the temp folder. */
	private void assertRanFromMemory() throws Exception {
		Pause.pause(new Condition("simulation started") {
			@Override
			public boolean test() {
				return !StubDispatcherThread.STARTED.isEmpty();
			}
		}, Timeout.timeout(10, TimeUnit.SECONDS));
		StubDispatcherThread run = StubDispatcherThread.STARTED.get(0);
		assertNull("started from a model file: " + run.simulationFile, run.simulationFile);
		assertNotNull(run.simulationXml);
		Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new ByteArrayInputStream(run.simulationXml));
		assertEquals("sim", doc.getDocumentElement().getTagName());
		assertTrue(new String(run.simulationXml, StandardCharsets.UTF_8).contains("M/M/1/11"));
		assertEquals("results go to the temp folder, as before", TEMP.getAbsoluteFile(), run.resultsHint.getParentFile().getAbsoluteFile());
		Set<String> created = modelTempFiles(); // also catches the results hint, which must never be created
		created.removeAll(tempFilesBefore);
		assertTrue("model files left in " + TEMP + ": " + created, created.isEmpty());
	}

	private static Set<String> modelTempFiles() {
		String[] names = TEMP.list((dir, name) -> name.startsWith("~JModelSimulation"));
		return new HashSet<String>(names == null ? Arrays.<String>asList() : Arrays.asList(names));
	}

	private static File createWorkDir() {
		try {
			File dir = Files.createTempDirectory("jmt-fest-work").toFile();
			dir.deleteOnExit();
			return dir;
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
