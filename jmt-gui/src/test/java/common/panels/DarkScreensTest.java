package common.panels;

import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.JDialog;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.AfterClass;
import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.Test;

import common.ImageLoaderImpl;
import common.definitions.CommonModel;
import common.definitions.ModelFixtures;
import common.definitions.parametric.NumberOfCustomerParametricAnalysis;
import common.definitions.parametric.ServiceTimesParametricAnalysis;
import common.panels.parametric.NumberOfCustomersPanel;
import common.panels.parametric.ServiceTimesPanel;

/** Screens that set their own colours, built under the dark theme. */
public class DarkScreensTest {

	private static LookAndFeel previous;

	/** ImageLoaderImpl's lookup is protected. */
	private static final class Loader extends ImageLoaderImpl {
		java.net.URL url(String name) {
			return getImageURL(name);
		}
	}

	@BeforeClass
	public static void dark() throws Exception {
		previous = UIManager.getLookAndFeel();
		UIManager.setLookAndFeel("com.formdev.flatlaf.FlatDarkLaf");
	}

	@AfterClass
	public static void restore() throws Exception {
		UIManager.setLookAndFeel(previous);
	}

	private static double luminance(Color c) {
		return 0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue();
	}

	private static <T> List<T> all(Container root, Class<T> type, List<T> into) {
		for (Component child : root.getComponents()) {
			if (type.isInstance(child)) {
				into.add(type.cast(child));
			}
			if (child instanceof Container) {
				all((Container) child, type, into);
			}
		}
		return into;
	}

	private static Object field(Object o, String name) throws Exception {
		Field f = o.getClass().getDeclaredField(name);
		f.setAccessible(true);
		return f.get(o);
	}

	@Test
	public void warningListIsDark() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		WarningWindow window = new WarningWindow(Collections.singletonList("a warning"), null, "JSIM", "JMVA");
		JDialog dialog = (JDialog) field(window, "dialog");
		JScrollPane scroll = all(dialog.getContentPane(), JScrollPane.class, new ArrayList<JScrollPane>()).get(0);
		Color paper = scroll.getViewport().getView().getBackground();
		dialog.dispose();
		assertTrue("warning list " + paper, luminance(paper) < 128);
	}

	@Test
	public void distributionFormulasUseLightInk() throws Exception {
		int checked = 0;
		// the formula pictures loaded by the classes in common.distributions
		for (String name : new String[] { "Batch", "Burst", "Deterministic", "Coxian", "Exponential", "Gamma", "Normal",
				"Poisson", "Hyperexponential", "PhaseType", "Weibull", "Erlang", "Lognormal", "Replayer", "MMPP2", "MAP",
				"Uniform", "Pareto", "StudentT", "Bernoulli", "Binomial", "DiscreteUniform", "ShiftedGeometric", "Zipf" }) {
			String file = name + ".gif";
			if (new Loader().url(file) == null) {
				continue;
			}
			java.net.URL url = new Loader().url(file);
			assertTrue(file + " has no dark version", url.toString().contains("_dark."));
			BufferedImage image = ImageIO.read(url);
			double sum = 0;
			int inked = 0;
			for (int x = 0; x < image.getWidth(); x++) {
				for (int y = 0; y < image.getHeight(); y++) {
					int p = image.getRGB(x, y);
					if ((p >>> 24) > 128) {
						sum += luminance(new Color(p));
						inked++;
					}
				}
			}
			assertTrue(file + " ink luminance " + sum / inked, sum / inked > 140);
			checked++;
		}
		assertTrue("only " + checked + " formulas checked", checked > 10);
	}

	@Test
	public void whatIfFromFieldsAndPopulationNumbersAreReadable() throws Exception {
		org.junit.Assume.assumeFalse(java.awt.GraphicsEnvironment.isHeadless());
		CommonModel m = ModelFixtures.closedTwoStations();
		NumberOfCustomersPanel customers = new NumberOfCustomersPanel(new NumberOfCustomerParametricAnalysis(m, m, m), m, m, m, null);
		ServiceTimesPanel times = new ServiceTimesPanel(new ServiceTimesParametricAnalysis(m, m, m), m, m, m);
		for (Container panel : new Container[] { customers, times }) {
			for (JTextField box : all(panel, JTextField.class, new ArrayList<JTextField>())) {
				if (box.getParent() instanceof JSpinner.DefaultEditor) {
					continue;
				}
				assertTrue(panel.getClass().getSimpleName() + " field " + box.getBackground(), luminance(box.getBackground()) < 128);
			}
		}
		NumberOfCustomerParametricAnalysis single = new NumberOfCustomerParametricAnalysis(m, m, m);
		JTable table = all(new NumberOfCustomersPanel(single, m, m, m, null), JTable.class, new ArrayList<JTable>()).get(0);
		for (int column = 0; column < table.getColumnCount(); column++) {
			Component cell = table.prepareRenderer(table.getCellRenderer(0, column), 0, column);
			assertTrue("population column " + column + " " + cell.getForeground(), luminance(cell.getForeground()) > 70);
		}
	}

	/** The dialog that picks the classes of a group. */
	@Test
	public void regionGroupCheckBoxesAreNotWhite() {
		CommonModel m = ModelFixtures.withBlockingRegion();
		ModelFixtures.addClass(m, "other", common.CommonConstants.CLASS_TYPE_OPEN);
		Object region = m.getRegionKeys().get(0);
		m.addRegionGroup(region, "group");
		BlockingRegionGroupPanel panel = new BlockingRegionGroupPanel(m, m, region, new JSpinner());
		BlockingRegionGroupPanel.GroupEditor editor = panel.new GroupEditor(m, m, region, 0);
		assertTrue("no class rows", editor.table.getRowCount() > 0);
		for (int row = 0; row < editor.table.getRowCount(); row++) {
			Color paper = editor.table.prepareRenderer(editor.table.getCellRenderer(row, 1), row, 1).getBackground();
			assertTrue("group cell " + paper, luminance(paper) < 128);
		}
	}
}
