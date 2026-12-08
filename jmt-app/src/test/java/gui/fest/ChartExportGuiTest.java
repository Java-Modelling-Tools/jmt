package gui.fest;

import static org.junit.Assert.assertTrue;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;

import org.fest.swing.core.BasicRobot;
import org.fest.swing.core.GenericTypeMatcher;
import org.fest.swing.core.MouseButton;
import org.fest.swing.core.Robot;
import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.finder.WindowFinder;
import org.fest.swing.fixture.DialogFixture;
import org.fest.swing.fixture.FrameFixture;
import org.fest.swing.fixture.JComboBoxFixture;
import org.fest.swing.fixture.JPopupMenuFixture;
import org.fest.swing.timing.Condition;
import org.fest.swing.timing.Pause;
import org.fest.swing.timing.Timeout;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import jmt.framework.gui.graph.FastGraph;
import jmt.framework.gui.graph.MeasureValue;
import jmt.framework.gui.graph.WhatIfPlot;

/**
 * GUI path of #100: right-click a chart, "Save as...", the export dialog opens with the formats and writes the file.
 * The charts are fed fixed values: no simulation or solver runs. Needs a display; see the gui-tests profile.
 */
public class ChartExportGuiTest {

	private static final String DIALOG_TITLE = "Export view as ...";

	@Rule
	public org.junit.rules.Timeout timeout = org.junit.rules.Timeout.seconds(90);
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Robot robot;
	private FrameFixture frame;

	@Before
	public void setUp() {
		Assume.assumeFalse("FEST needs a display", GraphicsEnvironment.isHeadless());
		robot = BasicRobot.robotWithNewAwtHierarchy();
	}

	@After
	public void tearDown() {
		if (robot != null) {
			robot.cleanUp();
		}
	}

	/** The simulation results chart, wired to the mouse as ResultsWindow does. */
	@Test
	public void resultsChartSaveAsExportsAPng() throws Exception {
		final FastGraph graph = GuiActionRunner.execute(new GuiQuery<FastGraph>() {
			@Override
			protected FastGraph executeInEDT() {
				List<MeasureValue> values = new ArrayList<MeasureValue>();
				for (int i = 1; i <= 20; i++) {
					values.add(value(1.0 + Math.sin(i / 3.0), i));
				}
				final FastGraph g = new FastGraph(values, 1.0);
				g.addMouseListener(new MouseAdapter() {
					@Override
					public void mouseClicked(MouseEvent e) {
						g.mouseClicked(e);
					}
				});
				return g;
			}
		});
		show(graph);
		robot.click(graph, MouseButton.RIGHT_BUTTON); // FastGraph opens its menu on click, like ResultsWindow wires it
		JPopupMenuFixture menu = activePopup();
		menu.menuItemWithPath("Save as...").click();
		exportAndCheck("chart.png", "png");
	}

	/** The what-if chart of JMVA and the simulator: "Save as with legend..." exports chart and legend. */
	@Test
	public void whatIfChartSaveAsWithLegendExportsAPng() throws Exception {
		final WhatIfPlot plot = GuiActionRunner.execute(new GuiQuery<WhatIfPlot>() {
			@Override
			protected WhatIfPlot executeInEDT() {
				WhatIfPlot p = new WhatIfPlot(new double[] { 1, 2, 3, 4 });
				p.draw(0, new double[] { 0.2, 0.4, 0.5, 0.9 });
				return p;
			}
		});
		final JPanel withLegend = GuiActionRunner.execute(new GuiQuery<JPanel>() {
			@Override
			protected JPanel executeInEDT() {
				JPanel panel = new JPanel(new BorderLayout());
				panel.add(plot, BorderLayout.CENTER);
				panel.add(new JLabel("Class1 throughput"), BorderLayout.SOUTH);
				plot.setLegendPanel(panel);
				return panel;
			}
		});
		show(withLegend);
		robot.click(plot, MouseButton.RIGHT_BUTTON);
		JPopupMenuFixture menu = activePopup();
		menu.menuItemWithPath("Save as with legend...").click();
		exportAndCheck("whatif.png", "png");
	}

	// ---- helpers ----

	private JPopupMenuFixture activePopup() {
		Pause.pause(new Condition("popup menu shown") {
			@Override
			public boolean test() {
				return robot.findActivePopupMenu() != null;
			}
		}, Timeout.timeout(5, TimeUnit.SECONDS));
		return new JPopupMenuFixture(robot, robot.findActivePopupMenu());
	}

	private void show(final Component content) {
		JFrame f = GuiActionRunner.execute(new GuiQuery<JFrame>() {
			@Override
			protected JFrame executeInEDT() {
				JFrame jf = new JFrame("chart");
				jf.getContentPane().add(content);
				return jf;
			}
		});
		frame = new FrameFixture(robot, f);
		frame.show(new java.awt.Dimension(640, 480)); // show() alone packs, and the charts declare no preferred size
	}

	/** In the export dialog: checks the offered formats, picks one, names the file, exports, checks the file. */
	private void exportAndCheck(String name, String format) throws Exception {
		DialogFixture dialog = WindowFinder.findDialog(new GenericTypeMatcher<java.awt.Dialog>(java.awt.Dialog.class) {
			@Override
			protected boolean isMatching(java.awt.Dialog d) {
				return DIALOG_TITLE.equals(d.getTitle()) && d.isShowing();
			}
		}).withTimeout(10, TimeUnit.SECONDS).using(robot);

		JComboBoxFixture types = dialog.comboBox();
		List<String> offered = extensions(types.component());
		for (String needed : new String[] { "PNG", "JPG", "GIF", "BMP", "SVG", "PDF", "EPS", "PS", "EMF" }) {
			assertTrue(needed + " not offered: " + offered, contains(offered, needed));
		}
		types.selectItem(offered.indexOf(format.toUpperCase()));

		final File target = new File(folder.getRoot(), name);
		dialog.textBox().deleteText().enterText(target.getAbsolutePath());
		dialog.button(new GenericTypeMatcher<JButton>(JButton.class) {
			@Override
			protected boolean isMatching(JButton b) {
				return "OK".equals(b.getText()) && b.isShowing();
			}
		}).click();

		Pause.pause(new Condition(target + " written") {
			@Override
			public boolean test() {
				return target.length() > 0;
			}
		}, Timeout.timeout(10, TimeUnit.SECONDS));
		byte[] head = Arrays.copyOf(Files.readAllBytes(target.toPath()), 4);
		assertTrue("not a PNG: " + Arrays.toString(head), head[1] == 'P' && head[2] == 'N' && head[3] == 'G');
	}

	private static boolean contains(List<String> offered, String format) {
		return offered.contains(format);
	}

	/** The main file extension of each format offered, upper case, in list order. */
	private static List<String> extensions(final javax.swing.JComboBox<?> types) {
		return GuiActionRunner.execute(new GuiQuery<List<String>>() {
			@Override
			protected List<String> executeInEDT() {
				List<String> list = new ArrayList<String>();
				for (int i = 0; i < types.getItemCount(); i++) {
					list.add(((org.freehep.graphicsbase.util.export.ExportFileType) types.getItemAt(i)).getExtensions()[0].toUpperCase());
				}
				return list;
			}
		});
	}

	private static MeasureValue value(final double mean, final double time) {
		return new MeasureValue() {
			public double getMeanValue() {
				return mean;
			}

			public double getUpperBound() {
				return mean * 1.1;
			}

			public double getLowerBound() {
				return mean * 0.9;
			}

			public double getLastIntervalAvgValue() {
				return mean;
			}

			public double getSimTime() {
				return time;
			}
		};
	}
}
