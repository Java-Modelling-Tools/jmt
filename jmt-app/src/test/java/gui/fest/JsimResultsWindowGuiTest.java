package gui.fest;

import static org.fest.reflect.core.Reflection.field;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;

import org.fest.swing.core.BasicRobot;
import org.fest.swing.core.GenericTypeMatcher;
import org.fest.swing.core.Robot;
import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.fixture.FrameFixture;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import common.Defaults;
import common.JMTImageLoader;
import common.controller.DispatcherThread;
import common.definitions.CommonModel;
import common.definitions.GuiInterface;
import common.definitions.ResultsConstants;
import common.definitions.ResultsModel;
import common.definitions.SimulationDefinition;
import common.panels.ResultsWindow;
import dataAnalysis.Measure;
import dataAnalysis.TempMeasure;
import jsimwiz.JSIMWizMain;

/**
 * JSIMwiz's simulation results window, fed by a scripted run: the measures and their values come
 * from the test and the dispatcher only records the calls, so no simulation engine runs.
 * Needs a display; see the gui-tests profile.
 */
public class JsimResultsWindowGuiTest {

	/** JMT's work folder for the whole test JVM, never the user's. */
	private static final File WORK_DIR = createWorkDir();

	@Rule
	public org.junit.rules.Timeout timeout = org.junit.rules.Timeout.seconds(60);

	private Robot robot;
	private FrameFixture window;
	private JSIMWizMain main;
	private RecordingDispatcher dispatcher;
	private ResultsModel results;
	private FrameFixture resultsWindow;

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

	// ---- what the window shows ----

	@Test
	public void measuresAreListedByTypeWithTheirStationClassAndValues() {
		ScriptedMeasure ql = new ScriptedMeasure("Station1_Class1_QL", "Station1", "Class1", SimulationDefinition.MEASURE_QL);
		ql.set(2.5, 2.25, 2.75, 500);
		ScriptedMeasure x = new ScriptedMeasure("Class1_X", "", "Class1", SimulationDefinition.MEASURE_S_X);
		x.set(1.25, 0, 0, 300); // no confidence interval yet
		run(ql, x);

		JTabbedPane tabs = resultsWindow.tabbedPane().component();
		assertEquals(2, tabs.getTabCount());
		assertEquals(SimulationDefinition.MEASURE_QL, tabs.getTitleAt(0));
		assertEquals(SimulationDefinition.MEASURE_S_X, tabs.getTitleAt(1));

		Container panel = measurePanel(0);
		assertEquals("Station1", fieldText(panel, "Name of the station: "));
		assertEquals("Class1", fieldText(panel, "Name of the class: "));
		assertEquals(2.5, number(fieldText(panel, "Current mean value of this measure: ")), 1e-9);
		assertEquals(2.25, number(fieldText(panel, "Minimum value of current confidence interval: ")), 1e-9);
		assertEquals(2.75, number(fieldText(panel, "Maximum value of current confidence interval: ")), 1e-9);
		assertEquals("500", fieldText(panel, "Number of samples (observations) currently analyzed: "));

		resultsWindow.tabbedPane().selectTab(SimulationDefinition.MEASURE_S_X);
		robot.waitForIdle();
		panel = measurePanel(1);
		assertEquals(ResultsConstants.ALL_STATIONS, fieldText(panel, "This measure is referred to the entire network"));
		assertEquals(1.25, number(fieldText(panel, "Current mean value of this measure: ")), 1e-9);
		assertEquals("-", fieldText(panel, "Minimum value of current confidence interval: "));
	}

	@Test
	public void refreshShowsNewValuesAndTheProgress() {
		ScriptedMeasure ql = new ScriptedMeasure("Station1_Class1_QL", "Station1", "Class1", SimulationDefinition.MEASURE_QL);
		ql.set(2.5, 2.25, 2.75, 500);
		run(ql);
		ql.set(3.0, 2.9, 3.1, 1500);
		refresh(0.5);
		Container panel = measurePanel(0);
		assertEquals(3.0, number(fieldText(panel, "Current mean value of this measure: ")), 1e-9);
		assertEquals(2.9, number(fieldText(panel, "Minimum value of current confidence interval: ")), 1e-9);
		assertEquals("1500", fieldText(panel, "Number of samples (observations) currently analyzed: "));
		assertEquals("50% of simulation performed...", resultsWindow.progressBar().component().getString());

		ql.finish(true);
		refresh(1.0);
		assertTrue(resultsWindow.progressBar().component().getString().startsWith("Simulation Complete"));
	}

	@Test
	public void finishedMeasuresShowTheirStateAndCanNoLongerBeAborted() {
		ScriptedMeasure ok = new ScriptedMeasure("Station1_Class1_QL", "Station1", "Class1", SimulationDefinition.MEASURE_QL);
		ScriptedMeasure failing = new ScriptedMeasure("Station2_Class1_QL", "Station2", "Class1", SimulationDefinition.MEASURE_QL);
		ScriptedMeasure running = new ScriptedMeasure("Station3_Class1_QL", "Station3", "Class1", SimulationDefinition.MEASURE_QL);
		ok.set(1, 0.9, 1.1, 100);
		failing.set(2, 1.9, 2.1, 100);
		running.set(3, 2.9, 3.1, 100);
		run(ok, failing, running);
		for (int i = 0; i < 3; i++) {
			assertSame(JMTImageLoader.loadImage(ResultsConstants.IN_PROGRESS_IMAGE), stateIcon(measurePanel(i)));
			assertTrue(abortButton(measurePanel(i)).isEnabled());
		}

		ok.finish(true);
		failing.finish(false);
		refresh(0.7);
		assertSame(JMTImageLoader.loadImage(ResultsConstants.SUCCESS_IMAGE), stateIcon(measurePanel(0)));
		assertFalse(abortButton(measurePanel(0)).isEnabled());
		assertSame(JMTImageLoader.loadImage(ResultsConstants.FAILED_IMAGE), stateIcon(measurePanel(1)));
		assertFalse(abortButton(measurePanel(1)).isEnabled());
		assertSame(JMTImageLoader.loadImage(ResultsConstants.IN_PROGRESS_IMAGE), stateIcon(measurePanel(2)));
		assertTrue(abortButton(measurePanel(2)).isEnabled());
	}

	// ---- what the window sends to the dispatcher ----

	@Test
	public void abortMeasureAbortsThatMeasureOnly() {
		ScriptedMeasure first = new ScriptedMeasure("Station1_Class1_QL", "Station1", "Class1", SimulationDefinition.MEASURE_QL);
		ScriptedMeasure second = new ScriptedMeasure("Station2_Class1_QL", "Station2", "Class1", SimulationDefinition.MEASURE_QL);
		first.set(1, 0.9, 1.1, 100);
		second.set(2, 1.9, 2.1, 100);
		run(first, second);
		JButton abort = abortButton(measurePanel(1));
		robot.click(abort);
		robot.waitForIdle();
		assertEquals(java.util.Collections.singletonList(1), dispatcher.aborted);
		assertFalse(abort.isEnabled());
		assertTrue(abortButton(measurePanel(0)).isEnabled());
	}

	@Test
	public void pauseRestartAndStopButtonsReachTheDispatcher() {
		ScriptedMeasure ql = new ScriptedMeasure("Station1_Class1_QL", "Station1", "Class1", SimulationDefinition.MEASURE_QL);
		ql.set(1, 0.9, 1.1, 100);
		run(ql);
		AbstractButton start = toolbarButton("Start simulation");
		AbstractButton pause = toolbarButton("Pause simulation");
		AbstractButton stop = toolbarButton("Stop simulation");
		assertFalse(start.isEnabled());

		robot.click(pause);
		robot.waitForIdle();
		assertEquals(1, dispatcher.paused);
		assertTrue(start.isEnabled());
		assertFalse(pause.isEnabled());

		robot.click(start);
		robot.waitForIdle();
		assertEquals(1, dispatcher.restarted);
		assertTrue(pause.isEnabled());

		robot.click(stop);
		robot.waitForIdle();
		assertEquals(1, dispatcher.stopped);
		assertEquals(1, dispatcher.paused);
		assertEquals(1, dispatcher.restarted);
	}

	@Test
	public void showResultsTogglesTheWindowAndClosingItUnselectsTheButton() {
		ScriptedMeasure ql = new ScriptedMeasure("Station1_Class1_QL", "Station1", "Class1", SimulationDefinition.MEASURE_QL);
		ql.set(1, 0.9, 1.1, 100);
		run(ql);
		assertTrue(main.SHOW_RESULTS.isSelected());
		window.menuItemWithPath("Simulation", "Show Results").click();
		robot.waitForIdle();
		assertFalse(resultsWindow.component().isShowing());
		window.menuItemWithPath("Simulation", "Show Results").click();
		robot.waitForIdle();
		assertTrue(resultsWindow.component().isShowing());

		resultsWindow.close();
		robot.waitForIdle();
		assertFalse(main.SHOW_RESULTS.isSelected());
	}

	// ---- the scripted run ----

	/**
	 * Does what JSIMwiz and the dispatcher's poller do when a simulation starts, with the test's
	 * measures and a dispatcher that only records calls: results model, simulation actions,
	 * results window shown.
	 */
	private void run(final ScriptedMeasure... measures) {
		GuiActionRunner.execute(new GuiQuery<Void>() {
			@Override
			protected Void executeInEDT() {
				CommonModel model = main.getModel();
				results = new ResultsModel(1.0, ",", ".");
				model.setSimulationResults(results);
				results.setTempMeasures(measures, 0.0, 0);
				dispatcher = new RecordingDispatcher(main, model);
				field("dispatcher").ofType(DispatcherThread.class).in(main).set(dispatcher);
				main.SHOW_RESULTS.setEnabled(true);
				main.changeSimActionsState(false, true, true);
				ResultsWindow rw = new ResultsWindow(model, dispatcher, main.getFileName());
				main.setResultsWindow(rw);
				main.showResultsWindow();
				return null;
			}
		});
		resultsWindow = new FrameFixture(robot, FestWindows.showing(ResultsWindow.class));
	}

	/** One poll of the running simulation. */
	private void refresh(final double progress) {
		GuiActionRunner.execute(new GuiQuery<Void>() {
			@Override
			protected Void executeInEDT() {
				results.refresh(progress, 1000);
				return null;
			}
		});
		robot.waitForIdle();
	}

	// ---- reading the window ----

	/** The panel of the measure with the given index (ResultsWindow.MeasurePanel). */
	private Container measurePanel(final int index) {
		return robot.finder().find(resultsWindow.component(), new GenericTypeMatcher<JPanel>(JPanel.class, false) {
			@Override
			protected boolean isMatching(JPanel p) {
				return p.getClass().getName().equals(ResultsWindow.class.getName() + "$MeasurePanel")
						&& field("measureIndex").ofType(int.class).in(p).get() == index;
			}
		});
	}

	private String fieldText(Container panel, final String tooltipStart) {
		final List<String> texts = new ArrayList<String>();
		collect(panel, texts, tooltipStart);
		assertEquals("fields with tooltip " + tooltipStart, 1, texts.size());
		return texts.get(0);
	}

	private static void collect(Container c, List<String> texts, String tooltipStart) {
		for (Component child : c.getComponents()) {
			if (child instanceof JTextField) {
				String tip = ((JTextField) child).getToolTipText();
				if (tip != null && tip.startsWith(tooltipStart)) {
					texts.add(((JTextField) child).getText());
				}
			}
			if (child instanceof Container) {
				collect((Container) child, texts, tooltipStart);
			}
		}
	}

	private static Icon stateIcon(Container panel) {
		return field("icon").ofType(JLabel.class).in(panel).get().getIcon();
	}

	private static JButton abortButton(Container panel) {
		return field("abortButton").ofType(JButton.class).in(panel).get();
	}

	private AbstractButton toolbarButton(final String tooltip) {
		return robot.finder().find(resultsWindow.component(), new GenericTypeMatcher<AbstractButton>(AbstractButton.class) {
			@Override
			protected boolean isMatching(AbstractButton b) {
				return tooltip.equals(b.getToolTipText());
			}
		});
	}

	/** Numbers are shown with the default locale's decimal separator. */
	private static double number(String text) {
		return Double.parseDouble(text.replace(',', '.'));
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

	// ---- stubs ----

	/** A measure whose values the test sets; the engine Measure behind it only carries the name. */
	static class ScriptedMeasure extends TempMeasure {
		private final String name;
		private final String node;
		private final String jobClass;
		private final String type;
		private volatile double mean, lower, upper;
		private volatile int samples;
		private volatile boolean finished, success;

		ScriptedMeasure(String name, String node, String jobClass, String type) {
			super(new Measure(name, 0.99, 0.03, 1000000, false, null));
			this.name = name;
			this.node = node;
			this.jobClass = jobClass;
			this.type = type;
		}

		void set(double mean, double lower, double upper, int samples) {
			this.mean = mean;
			this.lower = lower;
			this.upper = upper;
			this.samples = samples;
		}

		void finish(boolean success) {
			this.success = success;
			this.finished = true;
		}

		@Override
		public void refreshMeasure() {
			// values are set by the test
		}

		@Override
		public String getName() {
			return name;
		}

		@Override
		public String getNodeName() {
			return node;
		}

		@Override
		public String getJobClass() {
			return jobClass;
		}

		@Override
		public String getMeasureType() {
			return type;
		}

		@Override
		public String getNodeType() {
			return node.isEmpty() ? "" : "station";
		}

		@Override
		public double getTempMean() {
			return mean;
		}

		@Override
		public double getLowerBound() {
			return lower;
		}

		@Override
		public double getUpperBound() {
			return upper;
		}

		@Override
		public double getLastIntervalAvgValue() {
			return mean;
		}

		@Override
		public int getNsamples() {
			return samples;
		}

		@Override
		public boolean isFinished() {
			return finished;
		}

		@Override
		public boolean isSuccessful() {
			return success;
		}

		@Override
		public boolean receivedNoSamples() {
			return false;
		}
	}

	/** Records what the GUI asks of the dispatcher and updates the actions as the real one does; never simulates. */
	static class RecordingDispatcher extends DispatcherThread {
		private final GuiInterface gui;
		final List<Integer> aborted = new CopyOnWriteArrayList<Integer>();
		volatile int paused, restarted, stopped;

		RecordingDispatcher(GuiInterface gui, SimulationDefinition sd) {
			super(gui, sd);
			this.gui = gui;
		}

		@Override
		public void startSimulation(File simulationFile) {
			throw new AssertionError("the GUI test must not start a simulation");
		}

		@Override
		public void pauseSimulation() {
			paused++;
			gui.changeSimActionsState(true, false, true);
		}

		@Override
		public void restartSimulation() {
			restarted++;
			gui.changeSimActionsState(false, true, true);
		}

		@Override
		public void stopSimulation() {
			stopped++;
			gui.changeSimActionsState(true, false, false);
		}

		@Override
		public void abortMeasure(int index) {
			aborted.add(index);
		}
	}
}
