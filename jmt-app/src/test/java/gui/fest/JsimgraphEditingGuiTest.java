package gui.fest;

import static org.fest.reflect.core.Reflection.field;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JRadioButton;
import javax.swing.JTable;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;

import org.fest.swing.core.BasicRobot;
import org.fest.swing.core.GenericTypeMatcher;
import org.fest.swing.core.MouseButton;
import org.fest.swing.core.Robot;
import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.finder.JFileChooserFinder;
import org.fest.swing.finder.JOptionPaneFinder;
import org.fest.swing.data.TableCell;
import org.fest.swing.fixture.DialogFixture;
import org.fest.swing.fixture.FrameFixture;
import org.fest.swing.fixture.JTableFixture;
import org.fest.swing.fixture.JFileChooserFixture;
import org.fest.swing.fixture.JOptionPaneFixture;
import org.fest.swing.timing.Condition;
import org.fest.swing.timing.Pause;
import org.fest.swing.timing.Timeout;
import org.jgraph.JGraph;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import common.Defaults;
import common.definitions.CommonModel;
import common.definitions.SimulationDefinition;
import jsimgraph.JGraphMod.JmtCell;
import jsimgraph.controller.Mediator;
import jsimgraph.mainGui.JSIMGraphMain;
import jmt.framework.gui.components.JMTDialog;
import util.TextButtonMatcher;

/**
 * JSIMgraph model editing driven as a user does: the station toolbar, the canvas, the edit keys and
 * the file menu. Nothing is solved or simulated. Needs a display; see the gui-tests profile.
 */
public class JsimgraphEditingGuiTest {

	/** JMT's work folder for the whole test JVM, never the user's. */
	private static final File WORK_DIR = createWorkDir();

	@Rule
	public org.junit.rules.Timeout timeout = org.junit.rules.Timeout.seconds(90);
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Robot robot;
	private FrameFixture window;
	private Mediator mediator;
	private JGraph graph;

	@Before
	public void setUp() {
		Assume.assumeFalse("FEST needs a display", GraphicsEnvironment.isHeadless());
		// JSIMgraph saves its defaults: keep them out of the user's JMT folder, skip the templates prompt
		System.setProperty("jmt.work.dir", WORK_DIR.getAbsolutePath());
		Defaults.reload();
		Defaults.set("showDefaultTemplates", "false");
		Defaults.save();
		robot = BasicRobot.robotWithNewAwtHierarchy();
		GuiActionRunner.execute(new GuiQuery<Void>() {
			@Override
			protected Void executeInEDT() {
				new JSIMGraphMain();
				return null;
			}
		});
		JSIMGraphMain main = FestWindows.showing(JSIMGraphMain.class);
		window = new FrameFixture(robot, main);
		mediator = field("mediator").ofType(Mediator.class).in(main).get();
		window.menuItemWithPath("File", "New").click();
		robot.waitForIdle();
		graph = mediator.getGraph();
	}

	@After
	public void tearDown() {
		if (robot != null) {
			robot.cleanUp(); // disposes the windows and releases the FEST screen lock, also after a failure
		}
		// jmt.work.dir is left set: a window stuck after a timeout may still save its defaults later
	}

	// ---- inserting, connecting, deleting ----

	@Test
	public void toolbarButtonsInsertStationsWhereTheUserClicks() {
		insert("Source", 100, 100);
		insert("Queue", 300, 100);
		insert("Sink", 500, 100);
		assertEquals(1, model().getStationKeysSource().size());
		assertEquals(1, model().getStationKeysServer().size());
		assertEquals(1, model().getStationKeysSink().size());
		Rectangle queue = bounds(model().getStationKeysServer().get(0));
		assertTrue("queue at " + queue, queue.contains(300, 100) || queue.getCenterX() > 200 && queue.getCenterX() < 400);
	}

	@Test
	public void connectDrawsALinkBetweenTwoStations() {
		Object source = insert("Source", 100, 100);
		Object queue = insert("Queue", 350, 100);
		connect(source, queue);
		assertTrue(model().areConnected(source, queue));
		assertFalse(model().areConnected(queue, source));
	}

	@Test
	public void deleteRemovesTheSelectedStationAndItsLinks() {
		Object source = insert("Source", 100, 100);
		Object queue = insert("Queue", 350, 100);
		connect(source, queue);
		select(queue);
		key(KeyEvent.VK_DELETE, 0);
		confirm("Delete all the selected").yesButton().click();
		robot.waitForIdle();
		assertFalse(model().getStationKeys().contains(queue));
		assertTrue(model().getForwardConnections(source).isEmpty());
	}

	@Test
	public void deleteAsksAndNoKeepsTheStation() {
		Object queue = insert("Queue", 200, 150);
		select(queue);
		window.menuItemWithPath("Edit", "Delete").click();
		confirm("Delete all the selected").noButton().click();
		robot.waitForIdle();
		assertTrue(model().getStationKeys().contains(queue));
	}

	// ---- copy, cut, paste ----

	@Test
	public void copyAndPasteAddsAStationWithANewName() {
		Object queue = insert("Queue", 200, 150);
		select(queue);
		ctrl(KeyEvent.VK_C);
		ctrl(KeyEvent.VK_V);
		List<Object> queues = new ArrayList<Object>(model().getStationKeysServer());
		assertEquals(2, queues.size());
		assertNotEquals(model().getStationName(queues.get(0)), model().getStationName(queues.get(1)));
	}

	@Test
	public void cutAndPasteMovesTheStationThroughTheClipboard() {
		Object queue = insert("Queue", 200, 150);
		String name = model().getStationName(queue);
		select(queue);
		ctrl(KeyEvent.VK_X);
		confirm("Cut all the selected").yesButton().click();
		robot.waitForIdle();
		assertTrue(model().getStationKeysServer().isEmpty());
		window.menuItemWithPath("Edit", "Paste").click();
		robot.waitForIdle();
		assertEquals(1, model().getStationKeysServer().size());
		assertEquals(name, model().getStationName(model().getStationKeysServer().get(0)));
	}

	// ---- the station dialog ----

	@Test
	public void doubleClickOpensTheStationDialogWhereTheNameIsChanged() {
		Object queue = insert("Queue", 200, 150);
		DialogFixture dialog = openStation(queue);
		dialog.requireVisible();
		assertEquals("Editing Queue 1 Properties...", dialog.component().getTitle());
		JTabbedPane tabs = dialog.tabbedPane().component();
		assertEquals("Queue Section", tabs.getTitleAt(0));
		assertEquals("Service Section", tabs.getTitleAt(1));
		assertEquals("Routing Section", tabs.getTitleAt(2));
		dialog.textBox(new GenericTypeMatcher<JTextField>(JTextField.class) {
			@Override
			protected boolean isMatching(JTextField f) {
				return "Queue 1".equals(f.getText()) && f.isShowing();
			}
		}).deleteText().enterText("Disk").pressAndReleaseKeys(KeyEvent.VK_ENTER);
		assertEquals("Disk", model().getStationName(queue));
		dialog.button(new TextButtonMatcher("Done")).click();
		robot.waitForIdle();
		assertFalse(dialog.component().isShowing());
	}

	@Test
	public void finiteCapacityIsSetInTheStationDialog() {
		Object queue = insert("Queue", 200, 150);
		assertEquals(Integer.valueOf(-1), model().getStationQueueCapacity(queue));
		DialogFixture dialog = openStation(queue);
		dialog.radioButton(new GenericTypeMatcher<JRadioButton>(JRadioButton.class) {
			@Override
			protected boolean isMatching(JRadioButton b) {
				return "Finite".equals(b.getText()) && b.isShowing();
			}
		}).click();
		assertTrue("not finite: " + model().getStationQueueCapacity(queue), model().getStationQueueCapacity(queue) > 0);
		dialog.spinner().enterTextAndCommit("7");
		robot.waitForIdle();
		assertEquals(Integer.valueOf(7), model().getStationQueueCapacity(queue));
		dialog.radioButton(new GenericTypeMatcher<JRadioButton>(JRadioButton.class) {
			@Override
			protected boolean isMatching(JRadioButton b) {
				return "Infinite".equals(b.getText()) && b.isShowing();
			}
		}).click();
		assertEquals(Integer.valueOf(-1), model().getStationQueueCapacity(queue));
		dialog.button(new TextButtonMatcher("Done")).click();
	}

	@Test
	public void serversAndServiceTimeDistributionAreSetInTheServiceSection() {
		Object clazz = addClass();
		Object queue = insert("Queue", 200, 150);
		DialogFixture dialog = openStation(queue);
		dialog.tabbedPane().selectTab("Service Section");
		dialog.spinner().enterTextAndCommit("3");
		robot.waitForIdle();
		assertEquals(Integer.valueOf(3), model().getStationNumberOfServers(queue));

		// Cancel in the distribution editor keeps the exponential
		DialogFixture editor = editDistribution(dialog);
		editor.comboBox().selectItem("Deterministic");
		editor.button(new TextButtonMatcher("Cancel")).click();
		assertEquals("Exponential", distributionName(queue, clazz));
		// OK applies the chosen one
		editor = editDistribution(dialog);
		editor.comboBox().selectItem("Deterministic");
		editor.button(new TextButtonMatcher("OK")).click();
		robot.waitForIdle();
		assertEquals("Deterministic", distributionName(queue, clazz));
		dialog.button(new TextButtonMatcher("Done")).click();
	}

	@Test
	public void routingStrategyIsChosenInTheRoutingSection() {
		Object clazz = addClass();
		Object queue = insert("Queue", 200, 150);
		assertEquals("Random", routingName(queue, clazz));
		DialogFixture dialog = openStation(queue);
		dialog.tabbedPane().selectTab("Routing Section");
		JTableFixture table = new JTableFixture(robot, robot.finder().find(dialog.component(), new GenericTypeMatcher<JTable>(JTable.class) {
			@Override
			protected boolean isMatching(JTable t) {
				return t.getClass().getName().endsWith("RoutingSelectionTable") && t.isShowing();
			}
		}));
		table.enterValue(TableCell.row(0).column(1), "Round Robin");
		robot.waitForIdle();
		assertEquals("Round Robin", routingName(queue, clazz));
		dialog.button(new TextButtonMatcher("Done")).click();
	}

	// ---- classes and performance indices ----

	@Test
	public void classesDialogAddsAndRenamesClasses() {
		window.menuItemWithPath("Define", "Customer Classes...").click();
		DialogFixture dialog = new DialogFixture(robot, FestWindows.showing(JMTDialog.class));
		assertEquals("Define customer classes", dialog.component().getTitle());
		dialog.button(new TextButtonMatcher("Add Class")).click();
		dialog.button(new TextButtonMatcher("Add Class")).click();
		JTableFixture table = dialog.table();
		assertEquals(2, table.rowCount());
		assertEquals(2, model().getClassKeys().size());
		table.enterValue(TableCell.row(0).column(1), "Web");
		dialog.button(new TextButtonMatcher("Done")).click();
		robot.waitForIdle();
		assertEquals("Web", model().getClassName(model().getClassKeys().get(0)));
	}

	@Test
	public void performanceIndexIsAddedOnlyOnceThereAreClassesAndStations() {
		Object queue = insert("Queue", 200, 150);
		// without a class the index is refused
		addIndex(SimulationDefinition.MEASURE_QL);
		assertTrue(model().getMeasureKeys().isEmpty());

		window.menuItemWithPath("Define", "Customer Classes...").click();
		DialogFixture classes = new DialogFixture(robot, FestWindows.showing(JMTDialog.class));
		classes.button(new TextButtonMatcher("Add Class")).click();
		classes.button(new TextButtonMatcher("Done")).click();
		robot.waitForIdle();

		addIndex(SimulationDefinition.MEASURE_QL);
		assertEquals(1, model().getMeasureKeys().size());
		Object measure = model().getMeasureKeys().get(0);
		assertEquals(SimulationDefinition.MEASURE_QL, model().getMeasureType(measure));
		assertNotEquals(null, queue);
	}

	// ---- save and reopen ----

	@Test
	public void savedModelReopensWithTheSameStationsAndLinks() {
		Object source = insert("Source", 100, 100);
		Object queue = insert("Queue", 350, 100);
		Object sink = insert("Sink", 600, 100);
		connect(source, queue);
		connect(queue, sink);
		File file = new File(folder.getRoot(), "edited.jsimg");
		window.menuItemWithPath("File", "Save As...").click();
		JFileChooserFixture chooser = JFileChooserFinder.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot);
		chooser.fileNameTextBox().setText(file.getAbsolutePath());
		chooser.approve();
		Pause.pause(new Condition("the model to be saved") {
			@Override
			public boolean test() {
				return file.isFile();
			}
		}, Timeout.timeout(10, TimeUnit.SECONDS));

		window.menuItemWithPath("File", "New").click();
		robot.waitForIdle();
		assertTrue(model().getStationKeys().isEmpty());
		window.menuItemWithPath("File", "Open").click();
		chooser = JFileChooserFinder.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot);
		chooser.fileNameTextBox().setText(file.getAbsolutePath());
		chooser.approve();
		robot.waitForIdle();
		Pause.pause(new Condition("the model to be opened") {
			@Override
			public boolean test() {
				return model().getStationKeys().size() == 3;
			}
		}, Timeout.timeout(10, TimeUnit.SECONDS));
		Object source2 = model().getStationKeysSource().get(0);
		Object queue2 = model().getStationKeysServer().get(0);
		Object sink2 = model().getStationKeysSink().get(0);
		assertTrue(model().areConnected(source2, queue2));
		assertTrue(model().areConnected(queue2, sink2));
		assertEquals(3, cells().size());
	}

	// ---- helpers ----

	private CommonModel model() {
		return GuiActionRunner.execute(new GuiQuery<CommonModel>() {
			@Override
			protected CommonModel executeInEDT() {
				return (CommonModel) mediator.getStationDefinition();
			}
		});
	}

	/** Clicks the toolbar button of a station type, then the canvas: returns the new station's key. */
	private Object insert(String type, int x, int y) {
		final List<Object> before = new ArrayList<Object>(model().getStationKeys());
		toolbar(("Insert a new " + type));
		robot.click(graph, new Point(x, y));
		robot.waitForIdle();
		List<Object> after = new ArrayList<Object>(model().getStationKeys());
		after.removeAll(before);
		assertEquals("one new " + type, 1, after.size());
		return after.get(0);
	}

	/** Chooses Connect, then drags from one station to the other. */
	private void connect(Object from, Object to) {
		toolbar("Draw straight line between two stations");
		Rectangle a = bounds(from);
		Rectangle b = bounds(to);
		robot.pressMouse(graph, new Point((int) a.getCenterX(), (int) a.getCenterY()), MouseButton.LEFT_BUTTON);
		robot.moveMouse(graph, new Point((int) (a.getCenterX() + b.getCenterX()) / 2, (int) a.getCenterY()));
		robot.moveMouse(graph, new Point((int) b.getCenterX(), (int) b.getCenterY()));
		robot.releaseMouse(MouseButton.LEFT_BUTTON);
		robot.waitForIdle();
	}

	private void select(Object station) {
		toolbar("Select");
		Rectangle r = bounds(station);
		robot.click(graph, new Point((int) r.getCenterX(), (int) r.getCenterY()));
		robot.waitForIdle();
	}

	/** Clicks the toolbar button (a toggle button for the modes) with this tooltip. */
	private void toolbar(final String tooltip) {
		robot.click(robot.finder().find(window.target, new GenericTypeMatcher<AbstractButton>(AbstractButton.class) {
			@Override
			protected boolean isMatching(AbstractButton b) {
				return tooltip.equals(b.getToolTipText()) && b.isShowing();
			}
		}));
		robot.waitForIdle();
	}

	/** Double-clicks a station: returns its parameters dialog. */
	private DialogFixture openStation(Object station) {
		toolbar("Select");
		Rectangle r = bounds(station);
		robot.click(graph, new Point((int) r.getCenterX(), (int) r.getCenterY()), MouseButton.LEFT_BUTTON, 2);
		return new DialogFixture(robot, FestWindows.showing(JMTDialog.class));
	}

	/** Adds one class through Define > Customer Classes...: returns its key. */
	private Object addClass() {
		window.menuItemWithPath("Define", "Customer Classes...").click();
		DialogFixture classes = new DialogFixture(robot, FestWindows.showing(JMTDialog.class));
		classes.button(new TextButtonMatcher("Add Class")).click();
		classes.button(new TextButtonMatcher("Done")).click();
		robot.waitForIdle();
		assertEquals(1, model().getClassKeys().size());
		return model().getClassKeys().get(0);
	}

	/** Clicks the Edit cell of the first class in the service table: returns the distribution editor. */
	private DialogFixture editDistribution(DialogFixture station) {
		JTableFixture table = new JTableFixture(robot, robot.finder().find(station.component(), new GenericTypeMatcher<JTable>(JTable.class) {
			@Override
			protected boolean isMatching(JTable t) {
				return t.getClass().getName().endsWith("ServiceTable") && t.isShowing();
			}
		}));
		table.cell(TableCell.row(0).column(3)).click();
		return new DialogFixture(robot, FestWindows.showing(common.editors.DistributionsEditor.class));
	}

	private String distributionName(final Object station, final Object clazz) {
		return GuiActionRunner.execute(new GuiQuery<String>() {
			@Override
			protected String executeInEDT() {
				return ((common.distributions.Distribution) model().getServiceTimeDistribution(station, clazz)).getName();
			}
		});
	}

	private String routingName(final Object station, final Object clazz) {
		return GuiActionRunner.execute(new GuiQuery<String>() {
			@Override
			protected String executeInEDT() {
				return ((common.routingStrategies.RoutingStrategy) model().getRoutingStrategy(station, clazz)).getName();
			}
		});
	}

	/** Define > Performance Indices..., chooses the index in the list, then Done. */
	private void addIndex(String index) {
		window.menuItemWithPath("Define", "Performance Indices...").click();
		DialogFixture dialog = new DialogFixture(robot, FestWindows.showing(JMTDialog.class));
		assertEquals("Define performance indices", dialog.component().getTitle());
		dialog.comboBox(new GenericTypeMatcher<JComboBox>(JComboBox.class) {
			@Override
			protected boolean isMatching(JComboBox c) {
				for (int i = 0; i < c.getItemCount(); i++) {
					if (index.equals(c.getItemAt(i))) {
						return c.isShowing();
					}
				}
				return false;
			}
		}).selectItem(index);
		robot.waitForIdle();
		dialog.button(new TextButtonMatcher("Done")).click();
		robot.waitForIdle();
	}

	/** The confirmation JSIMgraph asks before removing stations. */
	private JOptionPaneFixture confirm(String messageStart) {
		JOptionPaneFixture pane = JOptionPaneFinder.findOptionPane().withTimeout(10, TimeUnit.SECONDS).using(robot);
		pane.requireTitle("JSIMgraph - Warning");
		assertTrue(String.valueOf(pane.component().getMessage()), String.valueOf(pane.component().getMessage()).startsWith(messageStart));
		return pane;
	}

	private void ctrl(int key) {
		key(key, java.awt.event.InputEvent.CTRL_MASK);
	}

	private void key(int key, int modifiers) {
		robot.focusAndWaitForFocusGain(graph);
		robot.pressAndReleaseKey(key, modifiers);
		robot.waitForIdle();
	}

	/** The station's bounds on the canvas, in graph coordinates scaled to the view. */
	private Rectangle bounds(final Object station) {
		return GuiActionRunner.execute(new GuiQuery<Rectangle>() {
			@Override
			protected Rectangle executeInEDT() {
				JmtCell cell = mediator.getStationCell(station);
				return graph.toScreen(graph.getCellBounds(cell)).getBounds();
			}
		});
	}

	private List<Object> cells() {
		return GuiActionRunner.execute(new GuiQuery<List<Object>>() {
			@Override
			protected List<Object> executeInEDT() {
				List<Object> cells = new ArrayList<Object>();
				for (Object root : graph.getRoots()) {
					if (root instanceof JmtCell) {
						cells.add(root);
					}
				}
				return cells;
			}
		});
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
