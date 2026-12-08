package gui.fest;

import static org.fest.reflect.core.Reflection.field;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JTabbedPane;
import javax.swing.JTable;

import org.fest.swing.core.BasicRobot;
import org.fest.swing.core.GenericTypeMatcher;
import org.fest.swing.core.Robot;
import org.fest.swing.data.TableCell;
import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.finder.JFileChooserFinder;
import org.fest.swing.fixture.FrameFixture;
import org.fest.swing.fixture.JCheckBoxFixture;
import org.fest.swing.fixture.JComboBoxFixture;
import org.fest.swing.fixture.JFileChooserFixture;
import org.fest.swing.fixture.JTableFixture;
import org.fest.swing.timing.Condition;
import org.fest.swing.timing.Pause;
import org.fest.swing.timing.Timeout;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import common.Defaults;
import common.definitions.CommonModel;
import common.definitions.SimulationDefinition;
import jmva.JMVAWizard;
import jsimwiz.JSIMWizMain;
import jsimwiz.panels.JSimProblemsWindow;
import util.TextButtonMatcher;

/**
 * JSIMwiz's tabs driven as a user does: classes, stations, connections, station parameters,
 * performance indices, finite capacity regions, simulation parameters, what-if analysis, the
 * diagnostic window and the file menu. Nothing is simulated. Needs a display; see the gui-tests profile.
 */
public class JsimwizPanelsGuiTest {

	/** JMT's work folder for the whole test JVM, never the user's. */
	private static final File WORK_DIR = createWorkDir();

	@Rule
	public org.junit.rules.Timeout timeout = org.junit.rules.Timeout.seconds(90);
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Robot robot;
	private FrameFixture window;
	private JSIMWizMain main;

	@Before
	public void setUp() {
		Assume.assumeFalse("FEST needs a display", GraphicsEnvironment.isHeadless());
		// JSIMwiz saves its defaults: keep them out of the user's JMT folder
		System.setProperty("jmt.work.dir", WORK_DIR.getAbsolutePath());
		Defaults.reload();
		robot = BasicRobot.robotWithNewAwtHierarchy();
		GuiActionRunner.execute(new GuiQuery<Void>() {
			@Override
			protected Void executeInEDT() {
				new JSIMWizMain().setVisible(true);
				return null;
			}
		});
		main = FestWindows.showing(JSIMWizMain.class);
		window = new FrameFixture(robot, main);
	}

	@After
	public void tearDown() {
		if (robot != null) {
			robot.cleanUp(); // disposes the windows and releases the FEST screen lock, also after a failure
		}
		// jmt.work.dir is left set: a window stuck after a timeout may still save its defaults later
	}

	// ---- wizard navigation ----

	@Test
	public void nextAndBackWalkThroughTheNineTabs() {
		String[] names = { "Classes", "Stations", "Connections", "Station Parameters", "Performance Indices",
				"Reference Stations", "Finite Capacity Regions", "Simulation", "What-if Analysis" };
		assertEquals(names.length, tabCount());
		for (int i = 0; i < names.length; i++) {
			assertEquals(names[i], selectedTab());
			if (i < names.length - 1) {
				window.button(new TextButtonMatcher("Next >")).click();
				robot.waitForIdle();
			}
		}
		window.button(new TextButtonMatcher("< Back")).click();
		robot.waitForIdle();
		assertEquals("Simulation", selectedTab());
	}

	// ---- classes ----

	@Test
	public void anOpenClassBringsASourceAndASink() {
		Object clazz = addClass();
		assertEquals(CommonModel.CLASS_TYPE_OPEN, model().getClassType(clazz));
		assertEquals(1, model().getStationKeysSource().size());
		assertEquals(1, model().getStationKeysSink().size());
	}

	@Test
	public void classesAreRenamedRetypedAndDeletedInTheTable() {
		Object clazz = addClass();
		addClass();
		JTableFixture table = table();
		table.enterValue(TableCell.row(0).column(0), "Web");
		assertEquals("Web", model().getClassName(clazz));
		// a closed class takes a population
		pick(table, 0, 1, "Closed");
		assertEquals(CommonModel.CLASS_TYPE_CLOSED, model().getClassType(clazz));
		table.enterValue(TableCell.row(0).column(3), "7");
		assertEquals(Integer.valueOf(7), model().getClassPopulation(clazz));

		table.cell(TableCell.row(1).column(6)).click(); // the delete button of the open class
		robot.waitForIdle();
		assertEquals(1, model().getClassKeys().size());
		assertEquals(clazz, model().getClassKeys().get(0));
		// no open class is left: the source and the sink go with it
		assertTrue(model().getStationKeysSource().isEmpty());
		assertTrue(model().getStationKeysSink().isEmpty());
	}

	@Test
	public void classSpinnerSetsTheNumberOfClasses() {
		tab("Classes");
		window.spinner().enterTextAndCommit("3");
		robot.waitForIdle();
		assertEquals(3, model().getClassKeys().size());
		window.spinner().enterTextAndCommit("1");
		robot.waitForIdle();
		assertEquals(1, model().getClassKeys().size());
	}

	// ---- stations and connections ----

	@Test
	public void stationsAreAddedRetypedAndDeletedInTheTable() {
		Object station = addStation();
		assertEquals(CommonModel.STATION_TYPE_SERVER, model().getStationType(station));
		Object second = addStation();
		JTableFixture table = table();
		table.enterValue(TableCell.row(0).column(0), "Disk");
		assertEquals("Disk", model().getStationName(station));
		pick(table, 0, 1, CommonModel.STATION_TYPE_DELAY);
		assertEquals(CommonModel.STATION_TYPE_DELAY, model().getStationType(station));

		table.cell(TableCell.row(1).column(2)).click(); // its delete button
		robot.waitForIdle();
		assertEquals(1, model().getStationKeys().size());
		assertFalse(model().getStationKeys().contains(second));
	}

	@Test
	public void connectionsTableLinksAndUnlinksStations() {
		Object cpu = addStation();
		Object disk = addStation();
		tab("Connections");
		JTableFixture table = table();
		table.cell(TableCell.row(0).column(1)).click();
		robot.waitForIdle();
		assertTrue(model().areConnected(cpu, disk));
		assertFalse(model().areConnected(disk, cpu));
		table.cell(TableCell.row(0).column(1)).click();
		robot.waitForIdle();
		assertFalse(model().areConnected(cpu, disk));
	}

	@Test
	public void stationParametersEditTheStationSelectedInTheList() {
		addClass();
		Object cpu = addStation();
		Object disk = addStation();
		tab("Station Parameters");
		window.list().selectItem(model().getStationName(disk));
		robot.waitForIdle();
		window.tabbedPane(new GenericTypeMatcher<JTabbedPane>(JTabbedPane.class) {
			@Override
			protected boolean isMatching(JTabbedPane p) {
				return p.isShowing() && p != tabs();
			}
		}).selectTab("Service Section");
		window.spinner().enterTextAndCommit("3");
		robot.waitForIdle();
		assertEquals(Integer.valueOf(3), model().getStationNumberOfServers(disk));
		assertEquals(Integer.valueOf(1), model().getStationNumberOfServers(cpu));
	}

	// ---- indices, reference stations, regions ----

	@Test
	public void performanceIndexIsAddedAndDeleted() {
		addClass();
		addStation();
		tab("Performance Indices");
		window.comboBox(new GenericTypeMatcher<JComboBox>(JComboBox.class) {
			@Override
			protected boolean isMatching(JComboBox c) {
				for (int i = 0; i < c.getItemCount(); i++) {
					if (SimulationDefinition.MEASURE_QL.equals(c.getItemAt(i))) {
						return c.isShowing();
					}
				}
				return false;
			}
		}).selectItem(SimulationDefinition.MEASURE_QL);
		robot.waitForIdle();
		assertEquals(1, model().getMeasureKeys().size());
		assertEquals(SimulationDefinition.MEASURE_QL, model().getMeasureType(model().getMeasureKeys().get(0)));

		JTableFixture table = table();
		table.cell(TableCell.row(0).column(table.target.getColumnCount() - 1)).click(); // its delete button
		robot.waitForIdle();
		assertTrue(model().getMeasureKeys().isEmpty());
	}

	@Test
	public void finiteCapacityRegionIsAddedAndDeleted() {
		addClass();
		addStation();
		tab("Finite Capacity Regions");
		window.button(new TextButtonMatcher("Add Region")).click();
		robot.waitForIdle();
		assertEquals(1, model().getRegionKeys().size());
		window.spinner().enterTextAndCommit("0");
		robot.waitForIdle();
		assertTrue(model().getRegionKeys().isEmpty());
	}

	// ---- simulation parameters and what-if ----

	@Test
	public void simulationSeedAndDurationFollowTheirCheckboxes() {
		tab("Simulation");
		JCheckBoxFixture random = window.checkBox(new TextCheckBoxMatcher("random"));
		random.uncheck();
		assertFalse(model().getUseRandomSeed());
		random.check();
		assertTrue(model().getUseRandomSeed());

		JCheckBoxFixture infinite = window.checkBox(new GenericTypeMatcher<JCheckBox>(JCheckBox.class) {
			@Override
			protected boolean isMatching(JCheckBox c) {
				return c.isShowing() && "Disables the automatic timer used to stop simulation".equals(c.getToolTipText());
			}
		});
		infinite.check();
		assertEquals(Double.valueOf(-1), model().getMaximumDuration());
		infinite.uncheck();
		assertTrue(model().getMaximumDuration() > 0);
	}

	@Test
	public void whatIfAnalysisNeedsAModelAndThenCanBeEnabled() {
		tab("What-if Analysis");
		JCheckBoxFixture enabler = window.checkBox(new TextCheckBoxMatcher("Enable What-If analysis"));
		enabler.requireDisabled();

		closedModel();
		tab("What-if Analysis");
		// the panel builds its check box again when shown
		enabler = window.checkBox(new TextCheckBoxMatcher("Enable What-If analysis"));
		enabler.requireEnabled();
		enabler.check();
		assertTrue(model().isParametricAnalysisEnabled());
		enabler.uncheck();
		assertFalse(model().isParametricAnalysisEnabled());
	}

	// ---- checks before simulating or exporting ----

	@Test
	public void startingAnEmptyModelShowsTheDiagnosticInsteadOfSimulating() {
		window.menuItemWithPath("Simulation", "Start Simulation").click();
		FrameFixture problems = new FrameFixture(robot, FestWindows.showing(JSimProblemsWindow.class));
		assertEquals("Simulation diagnostic", problems.component().getTitle());
		// errors, not warnings: the user cannot go on to the simulation
		problems.button(new TextButtonMatcher("Continue")).requireDisabled();
		assertFalse(model().containsSimulationResults());
	}

	@Test
	public void exportToJmvaNeedsAReferenceStationThenOpensJmvaWithTheModel() {
		Object clazz = closedModel(false);
		window.menuItemWithPath("Action", "Export to JMVA...").click();
		FrameFixture problems = new FrameFixture(robot, FestWindows.showing(JSimProblemsWindow.class));
		assertEquals("Problems while trying to convert to JMVA", problems.component().getTitle());
		problems.button(new TextButtonMatcher("Continue")).requireDisabled();
		problems.button(new TextButtonMatcher("Cancel")).click();
		robot.waitForIdle();

		setReferenceStation(model().getStationKeys().get(0));
		window.menuItemWithPath("Action", "Export to JMVA...").click();
		JMVAWizard jmva = FestWindows.showing(JMVAWizard.class);
		assertEquals(1, jmva.getData().getClasses());
		assertEquals(model().getClassName(clazz), jmva.getData().getClassNames()[0]);
		assertEquals(1, jmva.getData().getStations());
	}

	// ---- files ----

	@Test
	public void savedModelReopensWithItsClassesAndStations() {
		closedModel();
		File file = new File(folder.getRoot(), "wizard.jsimw");
		window.menuItemWithPath("File", "Save as...").click();
		JFileChooserFixture chooser = JFileChooserFinder.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot);
		chooser.fileNameTextBox().setText(file.getAbsolutePath());
		chooser.approve();
		waitFor("the model to be saved", () -> file.isFile());

		window.menuItemWithPath("File", "New").click();
		robot.waitForIdle();
		assertTrue(model().getStationKeys().isEmpty());
		window.menuItemWithPath("File", "Open").click();
		chooser = JFileChooserFinder.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot);
		chooser.fileNameTextBox().setText(file.getAbsolutePath());
		chooser.approve();
		waitFor("the model to be opened", () -> model().getStationKeys().size() == 1);
		assertEquals(1, model().getClassKeys().size());
		assertEquals(Integer.valueOf(4), model().getClassPopulation(model().getClassKeys().get(0)));
		Object station = model().getStationKeys().get(0);
		assertTrue(model().areConnected(station, station));
		assertEquals(station, model().getClassRefStation(model().getClassKeys().get(0)));
	}

	// ---- helpers ----

	private CommonModel model() {
		return main.getModel();
	}

	/** Classes > Add Class; returns the new class. */
	private Object addClass() {
		tab("Classes");
		window.button(new TextButtonMatcher("Add Class")).click();
		robot.waitForIdle();
		return last(model().getClassKeys());
	}

	/** Stations > Add Station; returns the new station. */
	private Object addStation() {
		tab("Stations");
		window.button(new TextButtonMatcher("Add Station")).click();
		robot.waitForIdle();
		Object key = null;
		for (Object k : model().getStationKeys()) {
			if (CommonModel.STATION_TYPE_SERVER.equals(model().getStationType(k)) || CommonModel.STATION_TYPE_DELAY.equals(model().getStationType(k))) {
				key = k;
			}
		}
		return key;
	}

	/** One closed class of 4 customers on one server looping on itself, its reference station; returns the class. */
	private Object closedModel() {
		return closedModel(true);
	}

	private Object closedModel(boolean withReference) {
		Object clazz = addClass();
		JTableFixture classes = table();
		pick(classes, 0, 1, "Closed");
		classes.enterValue(TableCell.row(0).column(3), "4");
		Object station = addStation();
		tab("Connections");
		table().cell(TableCell.row(0).column(0)).click();
		robot.waitForIdle();
		assertTrue(model().areConnected(station, station));
		if (withReference) {
			setReferenceStation(station);
		}
		return clazz;
	}

	/** Reference Stations: the station for the first class. */
	private void setReferenceStation(Object station) {
		tab("Reference Stations");
		pick(table(), 0, 1, model().getStationName(station));
		assertEquals(station, model().getClassRefStation(model().getClassKeys().get(0)));
	}

	private static Object last(java.util.List<Object> keys) {
		return keys.get(keys.size() - 1);
	}

	private String selectedTab() {
		return GuiActionRunner.execute(new GuiQuery<String>() {
			@Override
			protected String executeInEDT() {
				return tabs().getSelectedComponent().getName();
			}
		});
	}

	private void waitFor(String what, java.util.function.BooleanSupplier test) {
		Pause.pause(new Condition(what) {
			@Override
			public boolean test() {
				return test.getAsBoolean();
			}
		}, Timeout.timeout(10, TimeUnit.SECONDS));
	}

	/** A showing check box with the given text. */
	private static class TextCheckBoxMatcher extends GenericTypeMatcher<JCheckBox> {
		private final String text;

		TextCheckBoxMatcher(String text) {
			super(JCheckBox.class);
			this.text = text;
		}

		@Override
		protected boolean isMatching(JCheckBox c) {
			return c.isShowing() && text.equals(c.getText());
		}
	}

	private JTabbedPane tabs() {
		return field("tabbedPane").ofType(JTabbedPane.class).in(main).get();
	}

	private int tabCount() {
		return GuiActionRunner.execute(new GuiQuery<Integer>() {
			@Override
			protected Integer executeInEDT() {
				return tabs().getTabCount();
			}
		});
	}

	/** Selects the tab of the panel named title (the wizard's tab headers are labels, not tab titles). */
	private void tab(final String title) {
		int index = GuiActionRunner.execute(new GuiQuery<Integer>() {
			@Override
			protected Integer executeInEDT() {
				for (int i = 0; i < tabs().getTabCount(); i++) {
					if (title.equals(tabs().getComponentAt(i).getName())) {
						return i;
					}
				}
				return -1;
			}
		});
		assertTrue("no tab " + title, index >= 0);
		window.tabbedPane().selectTab(index);
		robot.waitForIdle();
	}

	/** The showing table in the selected tab (not a row header). */
	private JTableFixture table() {
		final java.awt.Component page = tabs().getSelectedComponent();
		return new JTableFixture(robot, robot.finder().find(new GenericTypeMatcher<JTable>(JTable.class) {
			@Override
			protected boolean isMatching(JTable t) {
				return t.isShowing() && !(t instanceof table.RowHeader) && javax.swing.SwingUtilities.isDescendingFrom(t, page);
			}
		}));
	}

	/**
	 * Picks value in a combo cell as a user does: a click opens the cell's combo, then the item is chosen.
	 * (JTableFixture.enterValue asks these tables for their editor twice, and a second request resets the open combo.)
	 */
	private void pick(JTableFixture table, int row, int column, String value) {
		table.cell(TableCell.row(row).column(column)).click();
		robot.waitForIdle();
		final JTable target = table.target;
		JComboBox combo = GuiActionRunner.execute(new GuiQuery<JComboBox>() {
			@Override
			protected JComboBox executeInEDT() {
				return (JComboBox) target.getEditorComponent();
			}
		});
		assertNotNull("no combo in cell " + row + "," + column, combo);
		JComboBoxFixture fixture = new JComboBoxFixture(robot, combo);
		fixture.selectItem(value);
		robot.waitForIdle();
		if (target.isEditing()) {
			// the item was already selected (a single choice), so nothing ended the edit: Enter does, as for a user
			fixture.pressAndReleaseKeys(java.awt.event.KeyEvent.VK_ENTER);
			robot.waitForIdle();
		}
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
