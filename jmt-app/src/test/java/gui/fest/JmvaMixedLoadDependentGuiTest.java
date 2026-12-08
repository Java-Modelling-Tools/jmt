package gui.fest;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.StringReader;
import java.util.Arrays;

import javax.swing.JComboBox;
import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.xml.parsers.DocumentBuilderFactory;

import org.fest.reflect.core.Reflection;
import org.fest.swing.core.BasicRobot;
import org.fest.swing.core.Robot;
import org.fest.swing.data.TableCell;
import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.finder.JOptionPaneFinder;
import org.fest.swing.fixture.FrameFixture;
import org.fest.swing.fixture.JComboBoxFixture;
import org.fest.swing.fixture.JOptionPaneFixture;
import org.fest.swing.fixture.JTableCellFixture;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.Timeout;
import org.xml.sax.InputSource;

import analytical.ExactModel;
import jmt.common.exception.InputDataException;
import jmt.common.exception.SolverException;
import jmt.common.exception.UnsupportedModelException;
import jmva.JMVAWizard;
import jmva.link.SolverClient;
import util.TextLabelMatcher;
import util.TextMenuItemMatcher;

/**
 * GUI paths of #95 (load-dependent stations in mixed JMVA models), driven with FEST on a JMVA window
 * built from an in-memory model. The solver is replaced by {@link StubSolverClient}: no analytical
 * solver or simulation engine runs. Needs a display (run under xvfb-run); see the gui-tests profile.
 */
public class JmvaMixedLoadDependentGuiTest {

	/** SourceForge bugs #106: closed Class1, open Class2, Station2 load dependent. */
	private static final String MIXED_LD = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"no\"?>"
			+ "<model xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" xsi:noNamespaceSchemaLocation=\"JMTmodel.xsd\"><parameters>"
			+ "<classes number=\"2\"><closedclass name=\"Class1\" population=\"2\"/><openclass name=\"Class2\" rate=\"0.5\"/></classes>"
			+ "<stations number=\"2\"><listation name=\"Station1\" servers=\"1\"><servicetimes>"
			+ "<servicetime customerclass=\"Class1\">0.1</servicetime><servicetime customerclass=\"Class2\">0.2</servicetime></servicetimes>"
			+ "<visits><visit customerclass=\"Class1\">1.0</visit><visit customerclass=\"Class2\">1.0</visit></visits></listation>"
			+ "<ldstation name=\"Station2\" servers=\"1\"><servicetimes><servicetimes customerclass=\"Class1\">0.3;0.99</servicetimes>"
			+ "<servicetimes customerclass=\"Class2\">0.4;0.8</servicetimes></servicetimes>"
			+ "<visits><visit customerclass=\"Class1\">1.0</visit><visit customerclass=\"Class2\">1.0</visit></visits></ldstation></stations>"
			+ "<ReferenceStation number=\"2\"><Class name=\"Class1\" refStation=\"Station1\"/><Class name=\"Class2\" refStation=\"Station1\"/></ReferenceStation>"
			+ "</parameters><algParams><algType maxSamples=\"10000\" name=\"MVA\" tolerance=\"1.0E-7\"/><compareAlgs value=\"false\"/></algParams></model>";

	/** The same network with both classes closed and both stations load independent. */
	private static final String CLOSED_LI = MIXED_LD
			.replace("<openclass name=\"Class2\" rate=\"0.5\"/>", "<closedclass name=\"Class2\" population=\"1\"/>")
			.replace("<ldstation name=\"Station2\" servers=\"1\"><servicetimes><servicetimes customerclass=\"Class1\">0.3;0.99</servicetimes>"
					+ "<servicetimes customerclass=\"Class2\">0.4;0.8</servicetimes></servicetimes>",
					"<listation name=\"Station2\" servers=\"1\"><servicetimes><servicetime customerclass=\"Class1\">0.3</servicetime>"
							+ "<servicetime customerclass=\"Class2\">0.4</servicetime></servicetimes>")
			.replace("</visits></ldstation>", "</visits></listation>");

	private static final String LI = "Load Independent";
	private static final String LD = "Load Dependent";

	@Rule
	public Timeout timeout = Timeout.seconds(60);

	private Robot robot;
	private FrameFixture jmva;

	@Before
	public void needsDisplay() {
		Assume.assumeFalse("FEST needs a display", GraphicsEnvironment.isHeadless());
	}

	@After
	public void tearDown() {
		if (robot != null) {
			robot.cleanUp(); // disposes the windows and releases the FEST screen lock, also after a failure
		}
	}

	// ---- Solve: the solver's verdict reaches the right dialog ----

	@Test
	public void unsupportedModelFromTheSolverShowsTheUnsupportedModelWarning() throws Exception {
		String message = "Load-dependent stations are not supported in mixed models (open and closed classes together).";
		StubSolverClient solver = open(MIXED_LD, new UnsupportedModelException(message));
		JOptionPaneFixture dialog = solveAndFindDialog();
		dialog.requireTitle("Unsupported model").requireWarningMessage().requireMessage(message);
		dialog.okButton().click();
		assertEquals(1, solver.calls);
	}

	@Test
	public void inputDataErrorFromTheSolverShowsTheInputDataError() throws Exception {
		StubSolverClient solver = open(MIXED_LD, new InputDataException("bad input"));
		JOptionPaneFixture dialog = solveAndFindDialog();
		dialog.requireTitle("Input data error").requireErrorMessage().requireMessage("bad input");
		dialog.okButton().click();
		assertEquals(1, solver.calls);
	}

	@Test
	public void solverFailureShowsTheSolverError() throws Exception {
		StubSolverClient solver = open(MIXED_LD, new SolverException("solver broke"));
		JOptionPaneFixture dialog = solveAndFindDialog();
		dialog.requireTitle("Solver error").requireErrorMessage().requireMessage("solver broke");
		dialog.okButton().click();
		assertEquals(1, solver.calls);
	}

	// ---- Stations tab: the load-dependent type in mixed models ----

	@Test
	public void closedModelOffersLoadDependentAndAcceptsIt() throws Exception {
		open(CLOSED_LI, new SolverException("not used"));
		showStations();
		String[] items = typeChoices(1);
		assertEquals(LD, items[2]);
		chooseType(1, items[2]);
		assertEquals(LD, stationType(1));
	}

	@Test
	public void mixedModelGreysOutLoadDependentAndIgnoresIt() throws Exception {
		open(MIXED_LD, new SolverException("not used"));
		showStations();
		String[] items = typeChoices(0);
		assertGreyedLoadDependent(items);
		chooseType(0, items[2]);
		assertEquals("choosing the greyed entry must not change the type", LI, stationType(0));
	}

	@Test
	public void makingAClassOpenGreysOutLoadDependent() throws Exception {
		open(CLOSED_LI, new SolverException("not used"));
		showStations();
		assertEquals(LD, typeChoices(1)[2]);

		jmva.label(new TextLabelMatcher("Classes")).click();
		jmva.table("ClassTable").enterValue(TableCell.row(1).column(1), "open");

		showStations();
		String[] items = typeChoices(1);
		assertGreyedLoadDependent(items);
		chooseType(1, items[2]);
		assertEquals(LI, stationType(1));
	}

	// ---- helpers ----

	/** Opens a JMVA window on the model, with a solver stub that fails with the given exception. */
	private StubSolverClient open(String xml, Exception failure) throws Exception {
		final ExactModel model = new ExactModel();
		assertTrue(model.loadDocument(DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(xml)))));
		robot = BasicRobot.robotWithNewAwtHierarchy();
		JMVAWizard wizard = GuiActionRunner.execute(new GuiQuery<JMVAWizard>() {
			@Override
			protected JMVAWizard executeInEDT() {
				return new JMVAWizard(model);
			}
		});
		StubSolverClient solver = new StubSolverClient(wizard, failure);
		Reflection.field("solver").ofType(SolverClient.class).in(wizard).set(solver);
		jmva = new FrameFixture(robot, wizard);
		jmva.show();
		return solver;
	}

	private JOptionPaneFixture solveAndFindDialog() {
		jmva.menuItem(new TextMenuItemMatcher("Solve")).click();
		return JOptionPaneFinder.findOptionPane().using(robot);
	}

	private void showStations() {
		jmva.label(new TextLabelMatcher("Stations")).click();
	}

	/** The entries of the type editor of the given station row, as the user sees them. */
	private String[] typeChoices(int row) {
		String[] items = editor(jmva.table("StationTable").cell(TableCell.row(row).column(1))).contents();
		final JTable table = jmva.table("StationTable").component();
		GuiActionRunner.execute(new GuiQuery<Void>() {
			@Override
			protected Void executeInEDT() {
				if (table.isEditing()) {
					table.getCellEditor().cancelCellEditing();
				}
				return null;
			}
		});
		return items;
	}

	/** Picks an entry in the type editor of the station row, as a user does (FEST opens the editor and selects it). */
	private void chooseType(int row, String entry) {
		jmva.table("StationTable").enterValue(TableCell.row(row).column(1), entry);
	}

	/** Clicks the cell, as a user does, and returns the combo box editor it opens. */
	private JComboBoxFixture editor(JTableCellFixture cell) {
		cell.click();
		return new JComboBoxFixture(robot, (JComboBox<?>) cell.editor());
	}

	private String stationType(final int row) {
		final JTable table = jmva.table("StationTable").component();
		return GuiActionRunner.execute(new GuiQuery<String>() {
			@Override
			protected String executeInEDT() {
				return String.valueOf(table.getModel().getValueAt(row, 1));
			}
		});
	}

	private static void assertGreyedLoadDependent(String[] items) {
		assertEquals(Arrays.toString(items), 5, items.length);
		assertTrue("load dependent should be greyed: " + items[2], items[2].startsWith("<html>") && items[2].contains(LD));
		assertArrayEquals(new String[] { "Delay (Infinite Server)", LI }, Arrays.copyOf(items, 2));
	}
}
