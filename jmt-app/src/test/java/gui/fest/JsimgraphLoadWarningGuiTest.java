package gui.fest;

import static org.fest.reflect.core.Reflection.constructor;
import static org.fest.reflect.core.Reflection.field;
import static org.fest.reflect.core.Reflection.staticField;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Dialog;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

import javax.swing.border.Border;
import javax.swing.border.LineBorder;

import org.fest.swing.core.BasicRobot;
import org.fest.swing.core.Robot;
import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.finder.JOptionPaneFinder;
import org.fest.swing.fixture.FrameFixture;
import org.fest.swing.fixture.JOptionPaneFixture;
import org.fest.swing.timing.Condition;
import org.fest.swing.timing.Pause;
import org.fest.swing.timing.Timeout;
import org.jgraph.JGraph;
import org.jgraph.graph.GraphConstants;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import QueueNet.LoadCheck;
import common.Defaults;
import jsimgraph.controller.Mediator;
import jsimgraph.JGraphMod.JmtCell;
import jsimgraph.definitions.JSimGraphModel;
import jsimgraph.mainGui.JSIMGraphMain;
import jsimgraph.JGraphMod.CellComponent;

/**
 * GUI path of #89: after File &gt; Save, JSIMgraph warns about stations with load &gt;= 1 and outlines them.
 * The load check, which would load the model into the simulation engine, is replaced by a stub: no engine runs.
 * Needs a display; see the gui-tests profile.
 */
public class JsimgraphLoadWarningGuiTest {

	private static final File MODEL = new File("../jmt-jsimg-gui/src/test/resources/jsimgraph/overloaded.jsimg");

	/** JMT's work folder for the whole test JVM, never the user's. */
	private static final File WORK_DIR = createWorkDir();

	@Rule
	public org.junit.rules.Timeout timeout = org.junit.rules.Timeout.seconds(120);
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Robot robot;
	private Function<File, List<LoadCheck.Overload>> realCheck;
	/** What the stub answers; the files it was asked to check. */
	private volatile List<LoadCheck.Overload> answer = Collections.emptyList();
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
		staticField("loadCheck").ofType(Function.class).in(Mediator.class).set(new Function<File, List<LoadCheck.Overload>>() {
			@Override
			public List<LoadCheck.Overload> apply(File f) {
				checked.add(f);
				return answer;
			}
		});
		// JSIMgraph saves its defaults on start: keep them out of the user's JMT folder, and skip the templates prompt
		System.setProperty("jmt.work.dir", WORK_DIR.getAbsolutePath());
		Defaults.reload();
		Defaults.set("showDefaultTemplates", "false");
		robot = BasicRobot.robotWithNewAwtHierarchy();
		archive = folder.newFile("overloaded.jsimg");
		Files.copy(MODEL.toPath(), archive.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
		open(archive);
	}

	@After
	public void tearDown() {
		if (realCheck != null) {
			staticField("loadCheck").ofType(Function.class).in(Mediator.class).set(realCheck);
		}
		if (robot != null) {
			robot.cleanUp();
		}
		// jmt.work.dir is left set: a JSIMgraph stuck after a timeout may still save its defaults later
	}

	@Test
	public void saveWarnsAboutTheBottleneckAndOutlinesTheOverloadedStations() {
		LoadCheck.Overload worst = overload("Queue 2", 1.25);
		answer = Arrays.asList(worst, overload("Queue 1", 1.05));
		save();

		JOptionPaneFixture pane = optionPane();
		pane.requireTitle("JMT - Warning").requireWarningMessage();
		String message = String.valueOf(pane.component().getMessage());
		assertTrue(message, message.startsWith(LoadCheck.describe(worst)));
		assertTrue(message, message.contains("The bottleneck is outlined in red in the model."));
		assertTrue(message, message.contains("1 other station(s) also have load >= 1 (outlined in orange)."));
		pane.okButton().click();

		assertEquals(Collections.singletonList(archive.getAbsoluteFile()), absolute(checked));
		Map<String, Color> outlines = outlines();
		assertEquals(Color.RED, outlines.get("Queue 2"));
		assertEquals(Color.ORANGE, outlines.get("Queue 1"));
		assertNull(outlines.get("Queue 3"));
	}

	@Test
	public void singleOverloadedStationNamesNoOthers() {
		answer = Collections.singletonList(overload("Queue 3", 1.0));
		save();
		JOptionPaneFixture pane = optionPane();
		String message = String.valueOf(pane.component().getMessage());
		assertFalse(message, message.contains("other station"));
		pane.okButton().click();
		assertEquals(Color.RED, outlines().get("Queue 3"));
	}

	@Test
	public void stableModelGetsNoWarningAndLosesOldOutlines() {
		answer = Arrays.asList(overload("Queue 2", 1.25), overload("Queue 1", 1.05));
		save();
		optionPane().okButton().click();
		assertEquals(Color.RED, outlines().get("Queue 2"));

		answer = Collections.emptyList();
		save();
		waitForChecks(2);
		assertFalse("no warning expected for a stable model", dialogShowing());
		assertTrue("outlines left: " + outlines(), outlines().isEmpty());
	}

	@Test
	public void everySaveOfAnOverloadedModelWarnsAndMovesTheOutline() {
		answer = Arrays.asList(overload("Queue 2", 1.25), overload("Queue 1", 1.05));
		save();
		optionPane().okButton().click();

		LoadCheck.Overload worst = overload("Queue 3", 1.5);
		answer = Collections.singletonList(worst);
		save();
		JOptionPaneFixture pane = optionPane();
		assertTrue(String.valueOf(pane.component().getMessage()).startsWith(LoadCheck.describe(worst)));
		pane.okButton().click();
		assertEquals(Collections.singletonMap("Queue 3", Color.RED), outlines());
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

	/** File &gt; Save, then waits until the (stubbed) load check ran and its result reached the GUI. */
	private void save() {
		int before = checked.size();
		window.menuItemWithPath("File", "Save").click();
		waitForChecks(before + 1);
		robot.waitForIdle();
	}

	private void waitForChecks(final int n) {
		Pause.pause(new Condition(n + " load check(s)") {
			@Override
			public boolean test() {
				return checked.size() >= n;
			}
		}, Timeout.timeout(10, TimeUnit.SECONDS));
		Pause.pause(300); // the result is handed to the EDT with invokeLater
		robot.waitForIdle();
	}

	private JOptionPaneFixture optionPane() {
		return JOptionPaneFinder.findOptionPane().withTimeout(10, TimeUnit.SECONDS).using(robot);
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

	/** Station name to outline colour, for the stations that have an outline. */
	private Map<String, Color> outlines() {
		final JGraph graph = mediator.getGraph();
		final JSimGraphModel model = field("model").ofType(JSimGraphModel.class).in(mediator).get();
		return GuiActionRunner.execute(new GuiQuery<Map<String, Color>>() {
			@Override
			protected Map<String, Color> executeInEDT() {
				Map<String, Color> result = new HashMap<String, Color>();
				for (Object o : graph.getDescendants(graph.getRoots())) {
					if (o instanceof JmtCell) {
						JmtCell cell = (JmtCell) o;
						Border border = GraphConstants.getBorder(cell.getAttributes());
						if (border instanceof LineBorder) {
							result.put(model.getStationName(((CellComponent) cell.getUserObject()).getKey()), ((LineBorder) border).getLineColor());
						}
					}
				}
				return result;
			}
		});
	}

	private static LoadCheck.Overload overload(String station, double rho) {
		return constructor().withParameterTypes(String.class, double.class).in(LoadCheck.Overload.class).newInstance(station, rho);
	}

	private static List<File> absolute(List<File> files) {
		List<File> result = new ArrayList<File>();
		for (File f : files) {
			result.add(Paths.get(f.getPath()).toAbsolutePath().toFile());
		}
		return result;
	}
}
