package gui.fest;

import static org.fest.reflect.core.Reflection.field;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import javax.swing.JTable;

import org.fest.swing.core.BasicRobot;
import org.fest.swing.core.GenericTypeMatcher;
import org.fest.swing.core.KeyPressInfo;
import org.fest.swing.core.Robot;
import org.fest.swing.data.TableCell;
import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.finder.JFileChooserFinder;
import org.fest.swing.finder.JOptionPaneFinder;
import org.fest.swing.finder.WindowFinder;
import org.fest.swing.fixture.DialogFixture;
import org.fest.swing.fixture.FrameFixture;
import org.fest.swing.fixture.JFileChooserFixture;
import org.fest.swing.fixture.JOptionPaneFixture;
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

import jmt.framework.gui.components.JMTDialog;
import jmt.manual.ChapterIdentifier;
import jmt.manual.HelpOpener;
import jmva.JMVAWizard;
import jmva.link.SolverClient;
import util.TextButtonMatcher;
import util.TextLabelMatcher;
import util.TextMenuItemMatcher;

/**
 * JMVA driven as a user does: menus, the file chooser, the tables, Solve and the save prompt on exit.
 * The solver is a {@link CannedSolverClient}: no analytical solver runs. Needs a display; see the
 * gui-tests profile.
 */
public class JmvaWizardGuiTest {

	private static final File EXAMPLES = new File("../examples/jmva");

	@Rule
	public org.junit.rules.Timeout timeout = org.junit.rules.Timeout.seconds(60);
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Robot robot;
	private JMVAWizard wizard;
	private FrameFixture jmva;

	@Before
	public void setUp() {
		Assume.assumeFalse("FEST needs a display", GraphicsEnvironment.isHeadless());
		Assume.assumeTrue("examples not found: " + EXAMPLES.getAbsolutePath(), EXAMPLES.isDirectory());
		robot = BasicRobot.robotWithNewAwtHierarchy();
		wizard = GuiActionRunner.execute(new GuiQuery<JMVAWizard>() {
			@Override
			protected JMVAWizard executeInEDT() {
				return new JMVAWizard();
			}
		});
		jmva = new FrameFixture(robot, FestWindows.showing(JMVAWizard.class)); // JMVA shows itself
	}

	@After
	public void tearDown() {
		HelpOpener.setLauncher(null);
		if (robot != null) {
			robot.cleanUp(); // disposes the windows and releases the FEST screen lock, also after a failure
		}
	}

	// ---- menus ----

	@Test
	public void helpOpensTheJmvaChapter() {
		final List<String> opened = new CopyOnWriteArrayList<String>();
		HelpOpener.setLauncher(url -> opened.add(url));
		jmva.menuItem(new TextMenuItemMatcher("JMVA Help")).click();
		Pause.pause(new Condition("the help to open") {
			@Override
			public boolean test() {
				return !opened.isEmpty();
			}
		}, Timeout.timeout(5, TimeUnit.SECONDS));
		assertEquals(Collections.singletonList(HelpOpener.url(ChapterIdentifier.JMVA)), opened);
	}

	@Test
	public void aboutOpensTheAboutDialog() {
		jmva.menuItem(new TextMenuItemMatcher("About JMVA")).click();
		DialogFixture about = WindowFinder.findDialog(JMTDialog.class).using(robot);
		about.requireVisible();
		about.close();
	}

	@Test
	public void newOnAnUnchangedModelReplacesTheWindowWithoutAsking() {
		jmva.menuItem(new TextMenuItemMatcher("New...")).click();
		FrameFixture fresh = WindowFinder.findFrame(new GenericTypeMatcher<JMVAWizard>(JMVAWizard.class) {
			@Override
			protected boolean isMatching(JMVAWizard frame) {
				return frame != wizard && frame.isShowing();
			}
		}).using(robot);
		fresh.requireVisible();
		assertFalse("the old window is still open", wizard.isDisplayable());
	}

	// ---- tables ----

	@Test
	public void deletingSelectedClassesAndStationsLeavesTheRest() {
		jmva.label(new TextLabelMatcher("Classes")).click();
		for (int i = 0; i < 3; i++) {
			jmva.button(new TextButtonMatcher("New Class")).click();
		}
		JTableFixture classes = jmva.table("ClassTable");
		assertEquals(4, classes.rowCount());
		classes.selectRows(1, 2, 3);
		classes.pressAndReleaseKey(KeyPressInfo.keyCode(java.awt.event.KeyEvent.VK_DELETE));
		assertEquals(1, classes.rowCount());

		jmva.label(new TextLabelMatcher("Stations")).click();
		for (int i = 0; i < 3; i++) {
			jmva.button(new TextButtonMatcher("New Station")).click();
		}
		JTableFixture stations = jmva.table("StationTable");
		assertEquals(4, stations.rowCount());
		stations.selectRows(0, 1, 2);
		stations.pressAndReleaseKey(KeyPressInfo.keyCode(java.awt.event.KeyEvent.VK_DELETE));
		assertEquals(1, stations.rowCount());
	}

	// ---- opening models: the inputs reach the tables and the stored solutions are shown ----

	@Test
	public void openingAnMm1kModelShowsItsInputsAndSolutions() {
		openAndCloseSolutions("1cl_2stat_mm1k.jmva");
		assertEquals("11", jmva.table("ClassTable").cell(TableCell.row(0).column(3)).value());
		assertStationTypes("Load Independent", "Load Independent");
		assertServiceTimes(new String[][] { { "0.1000" }, { "0.1111" } });
	}

	@Test
	public void openingAMixedModelShowsItsInputsAndSolutions() {
		openAndCloseSolutions("3c_3stat_mixed.jmva");
		JTableFixture classes = jmva.table("ClassTable");
		assertEquals("5", classes.cell(TableCell.row(0).column(3)).value());
		assertTrue(classes.cell(TableCell.row(1).column(4)).value().startsWith("0.0500"));
		assertTrue(classes.cell(TableCell.row(2).column(4)).value().startsWith("0.0200"));
		assertStationTypes("Delay (Infinite Server)", "Load Independent", "Load Independent");
		assertServiceTimes(new String[][] { { "5.000", "0.000", "0.000" }, { "1.000", "1.100", "1.100" }, { "1.600", "2.100", "0.500" } });
	}

	@Test
	public void openingALoadDependentModelShowsItsInputsAndSolutions() {
		openAndCloseSolutions("1cl_2stat_loaddep.jmva");
		assertEquals("5", jmva.table("ClassTable").cell(TableCell.row(0).column(3)).value());
		assertStationTypes("Load Independent", "Load Dependent");
		assertServiceTimes(new String[][] { { "1.500" } });
	}

	@Test
	public void openingAWhatIfModelShowsItsInputsAndSolutions() {
		openAndCloseSolutions("2cl_3stat_whatif_servtime.jmva");
		JTableFixture classes = jmva.table("ClassTable");
		assertEquals("20", classes.cell(TableCell.row(0).column(3)).value());
		assertEquals("16", classes.cell(TableCell.row(1).column(3)).value());
		assertStationTypes("Delay (Infinite Server)", "Load Independent", "Load Independent");
		assertServiceTimes(new String[][] { { "4.2500", "2.7000" }, { "1.4337", "0.0286" }, { "0.8882", "5.2500" } });
	}

	// ---- Solve ----

	@Test
	public void solveHandsTheModelWithoutResultsToTheSolverAndShowsTheSolutions() {
		File model = new File(EXAMPLES, "1cl_1stat_mm1.jmva");
		openAndCloseSolutions(model.getName());
		CannedSolverClient solver = useSolver(model);
		jmva.menuItem(new TextMenuItemMatcher("Solve")).click();
		solutionsWindow().close();
		assertEquals(1, solver.calls);
		assertFalse("the old results were handed to the solver", solver.receivedResults);
	}

	@Test
	public void solveRefusesASaturatedModelWithoutCallingTheSolver() {
		File model = new File(EXAMPLES, "1cl_1stat_mm1.jmva");
		openAndCloseSolutions(model.getName());
		CannedSolverClient solver = useSolver(model);
		// arrival rate 20 with service time 0.1: utilization 2
		jmva.table("ClassTable").enterValue(TableCell.row(0).column(4), "20");
		jmva.menuItem(new TextMenuItemMatcher("Solve")).click();
		JOptionPaneFixture pane = JOptionPaneFinder.findOptionPane().withTimeout(10, TimeUnit.SECONDS).using(robot);
		pane.requireTitle("Input data error").requireErrorMessage();
		assertTrue(pane.component().getMessage().toString().contains("saturation"));
		pane.okButton().click();
		assertEquals(0, solver.calls);
	}

	// ---- service times or service demands ----

	@Test
	public void switchingToServiceDemandsAsksAndReplacesTheTabs() {
		jmva.label(new TextLabelMatcher("Service Times")).click();
		jmva.button(new TextButtonMatcher("Service Demands")).click();
		JOptionPaneFixture pane = JOptionPaneFinder.findOptionPane().withTimeout(10, TimeUnit.SECONDS).using(robot);
		pane.requireTitle("JMVA - Warning");
		pane.yesButton().click();
		jmva.label(new TextLabelMatcher("Service Demands")).requireVisible();
		assertEquals(0, jmva.robot.finder().findAll(wizard, new TextLabelMatcher("Visits")).size());

		jmva.button(new TextButtonMatcher("Service Times and Visits")).click();
		jmva.label(new TextLabelMatcher("Service Times")).requireVisible();
		jmva.label(new TextLabelMatcher("Visits")).requireVisible();
	}

	// ---- exit with unsaved changes ----

	@Test
	public void exitAfterAChangeAsksAndNoClosesWithoutSaving() {
		changeAndExit().noButton().click();
		waitUntilClosed();
		assertEquals(0, folder.getRoot().list().length);
	}

	@Test
	public void exitAfterAChangeAsksAndCancelKeepsTheWindow() {
		changeAndExit().cancelButton().click();
		robot.waitForIdle();
		assertTrue(wizard.isShowing());
		assertTrue("the change was lost", wizard.getData().isChanged());
	}

	@Test
	public void exitAfterAChangeAsksAndYesSavesWhereTheUserChooses() throws Exception {
		File chosen = new File(folder.getRoot(), "saved.jmva");
		changeAndExit().yesButton().click();
		JFileChooserFixture chooser = JFileChooserFinder.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot);
		chooser.fileNameTextBox().setText(chosen.getAbsolutePath());
		chooser.approve();
		Pause.pause(new Condition("the model to be saved") {
			@Override
			public boolean test() {
				return chosen.isFile();
			}
		}, Timeout.timeout(10, TimeUnit.SECONDS));
		String xml = new String(Files.readAllBytes(chosen.toPath()), StandardCharsets.UTF_8);
		assertTrue(xml, xml.contains("<model"));
		assertTrue(xml, xml.contains("Station"));
		// the window then stays open: #149
	}

	// ---- helpers ----

	/** Opens an example through File > Open... and closes the solutions window it shows. */
	private void openAndCloseSolutions(String example) {
		jmva.menuItem(new TextMenuItemMatcher("Open...")).click();
		JFileChooserFixture chooser = JFileChooserFinder.findFileChooser().withTimeout(10, TimeUnit.SECONDS).using(robot);
		chooser.fileNameTextBox().setText(new File(EXAMPLES, example).getAbsolutePath());
		chooser.approve();
		solutionsWindow().close();
		robot.waitForIdle();
		assertTrue(wizard.getTitle(), wizard.getTitle().contains(example));
	}

	private FrameFixture solutionsWindow() {
		return WindowFinder.findFrame(new GenericTypeMatcher<Frame>(Frame.class) {
			@Override
			protected boolean isMatching(Frame frame) {
				return frame.getTitle().startsWith("JMVA Solutions") && frame.isShowing();
			}
		}).withTimeout(10, TimeUnit.SECONDS).using(robot);
	}

	private CannedSolverClient useSolver(File solved) {
		CannedSolverClient solver = new CannedSolverClient(wizard, solved);
		field("solver").ofType(SolverClient.class).in(wizard).set(solver);
		return solver;
	}

	private void assertStationTypes(String... types) {
		jmva.label(new TextLabelMatcher("Stations")).click();
		JTableFixture stations = jmva.table("StationTable");
		assertEquals(types.length, stations.rowCount());
		for (int i = 0; i < types.length; i++) {
			assertEquals(types[i], stations.cell(TableCell.row(i).column(1)).value());
		}
	}

	private void assertServiceTimes(String[][] prefixes) {
		jmva.label(new TextLabelMatcher("Service Times")).click();
		JTableFixture times = new JTableFixture(robot, robot.finder().find(wizard, new GenericTypeMatcher<JTable>(JTable.class) {
			@Override
			protected boolean isMatching(JTable table) {
				return table.getClass().getName().equals("jmva.panels.ServiceTimesPanel$STTable") && table.isShowing();
			}
		}));
		for (int r = 0; r < prefixes.length; r++) {
			for (int c = 0; c < prefixes[r].length; c++) {
				String value = times.cell(TableCell.row(r).column(c)).value();
				assertTrue("service time [" + r + "," + c + "] is " + value, value.startsWith(prefixes[r][c]));
			}
		}
	}

	/** Changes the model with Randomize, then chooses Exit: returns the save prompt. */
	private JOptionPaneFixture changeAndExit() {
		String before = serviceTime();
		jmva.menuItem(new TextMenuItemMatcher("Randomize")).click();
		assertTrue("Randomize did not change the model", wizard.getData().isChanged());
		assertNotEquals("Randomize did not change the service times", before, serviceTime());
		jmva.menuItem(new TextMenuItemMatcher("Exit")).click();
		JOptionPaneFixture pane = JOptionPaneFinder.findOptionPane().withTimeout(10, TimeUnit.SECONDS).using(robot);
		pane.requireTitle("JMVA - Warning").requireWarningMessage();
		return pane;
	}

	private String serviceTime() {
		return GuiActionRunner.execute(new GuiQuery<String>() {
			@Override
			protected String executeInEDT() {
				return String.valueOf(wizard.getData().getServiceTimes()[0][0][0]);
			}
		});
	}

	private void waitUntilClosed() {
		Pause.pause(new Condition("JMVA to close") {
			@Override
			public boolean test() {
				return !wizard.isDisplayable();
			}
		}, Timeout.timeout(10, TimeUnit.SECONDS));
	}
}
