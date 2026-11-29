package common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;

import javax.swing.JEditorPane;
import javax.swing.JList;
import javax.swing.JTable;
import javax.swing.ListCellRenderer;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import jmt.framework.gui.components.Theme;
import jmva.JMVAWizard;
import jsimwiz.JSIMWizMain;
import ptolemy.plot.Plot;

/** JSIMwiz, JMVA and their result windows in the dark theme. */
public class DarkStage2Test {

	private boolean selected;

	@Before
	public void dark() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		Class.forName("jmt.framework.gui.components.JMTFrame");
		selected = Theme.isDarkSelected();
		Theme.setDarkSelected(true);
		edt(() -> {
			Theme.apply();
			return null;
		});
	}

	@After
	public void restore() throws Exception {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		edt(() -> {
			for (Window window : Window.getWindows()) {
				window.dispose();
			}
			return null;
		});
		Theme.setDarkSelected(selected);
	}

	@Test
	public void jmvaResultsReadInDark() throws Exception {
		JMVAWizard wizard = solve("../examples/jmva/3c_3stat_mixed.jmva");
		assertReadable(others(wizard));
	}

	@Test
	public void jmvaWhatIfReadsInDark() throws Exception {
		JMVAWizard wizard = solve("../examples/jmva/2cl_3stat_whatif_popmix.jmva");
		List<Component> all = new ArrayList<Component>(others(wizard));
		all.add(wizard);
		assertReadable(all);
		List<Plot> plots = find(others(wizard), Plot.class);
		assertFalse("no chart found", plots.isEmpty());
		for (Plot plot : plots) {
			assertTrue("chart labels need a light background", luminance(plot.getBackground()) > 0.8);
		}
	}

	@Test
	public void jmvaSynopsisIsNotWhiteInDark() throws Exception {
		JMVAWizard wizard = solve("../examples/jmva/3c_3stat_mixed.jmva");
		List<JEditorPane> panes = find(others(wizard), JEditorPane.class);
		assertFalse(panes.isEmpty());
		Thread.sleep(2000); // the page loads in the background
		double white = edt(() -> {
			JEditorPane pane = panes.get(0);
			pane.setSize(800, pane.getPreferredSize().height);
			BufferedImage image = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			pane.paint(g);
			g.dispose();
			int count = 0;
			for (int x = 0; x < 800; x++) {
				for (int y = 0; y < 600; y++) {
					if (luminance(new Color(image.getRGB(x, y))) > 0.8) {
						count++;
					}
				}
			}
			return count / (800.0 * 600);
		});
		assertTrue("white share " + white, white < 0.10);
	}

	@Test
	public void jsimwizReadsInDark() throws Exception {
		JSIMWizMain wizard = open("../examples/jsim/qn_models/open_2class_3stat_fcr.jsimg");
		javax.swing.JTabbedPane tabs = find(listOf(wizard), javax.swing.JTabbedPane.class).get(0);
		for (int i = 0; i < tabs.getTabCount(); i++) {
			int tab = i;
			edt(() -> {
				tabs.setSelectedIndex(tab);
				return null;
			});
			assertReadable(listOf(wizard));
		}
	}

	@Test
	public void jsimwizProblemsWindowReadsInDark() throws Exception {
		JSIMWizMain wizard = edt(() -> new JSIMWizMain());
		SwingUtilities.invokeLater(() -> call(wizard, "startSimulation"));
		Thread.sleep(2000);
		List<Component> windows = others(wizard);
		assertFalse("no problems window", windows.isEmpty());
		assertReadable(windows);
	}

	@Test
	public void whatIfSimulationResultsReadInDark() throws Exception {
		JSIMWizMain wizard = open("../examples/jsim/qn_models/open_2class_3stat_fork_whatif.jsimg");
		SwingUtilities.invokeLater(() -> wizard.launchSimulation());
		List<Plot> plots = new ArrayList<Plot>();
		for (int i = 0; i < 120 && plots.isEmpty(); i++) {
			Thread.sleep(500);
			plots = find(others(wizard), Plot.class);
		}
		assertFalse("no results", plots.isEmpty());
		for (Plot plot : plots) {
			assertTrue("chart labels need a light background", luminance(plot.getBackground()) > 0.8);
		}
		for (Plot plot : plots) {
			for (javax.swing.JCheckBox box : find(java.util.Arrays.asList(plot.getComponents()), javax.swing.JCheckBox.class)) {
				assertTrue("checkbox on the chart", contrast(box.getForeground(), plot.getBackground()) >= 3);
			}
		}
		assertReadable(others(wizard));
	}

	private static JMVAWizard solve(String model) throws Exception {
		JMVAWizard wizard = edt(() -> new JMVAWizard(new File(model).getAbsolutePath()));
		SwingUtilities.invokeLater(() -> call(wizard, "finish"));
		for (int i = 0; i < 60 && others(wizard).isEmpty(); i++) {
			Thread.sleep(500);
		}
		Thread.sleep(500);
		assertFalse("no solution window", others(wizard).isEmpty());
		return wizard;
	}

	private static JSIMWizMain open(String model) throws Exception {
		return edt(() -> {
			JSIMWizMain wizard = new JSIMWizMain();
			Method open = JSIMWizMain.class.getDeclaredMethod("openFile", File.class);
			open.setAccessible(true);
			open.invoke(wizard, new File(model).getAbsoluteFile());
			wizard.setVisible(true);
			return wizard;
		});
	}

	private static void call(Object target, String name) {
		try {
			Method method = target.getClass().getDeclaredMethod(name);
			method.setAccessible(true);
			method.invoke(target);
		} catch (Exception e) {
			throw new RuntimeException(e);
		}
	}

	private static List<Component> listOf(Component component) {
		List<Component> list = new ArrayList<Component>();
		list.add(component);
		return list;
	}

	private static List<Component> others(Window main) {
		List<Component> list = new ArrayList<Component>();
		for (Window window : Window.getWindows()) {
			if (window != main && window.isShowing()) {
				list.add(window);
			}
		}
		return list;
	}

	private static <T> List<T> find(List<Component> roots, Class<T> type) {
		List<T> found = new ArrayList<T>();
		for (Component root : roots) {
			if (type.isInstance(root)) {
				found.add(type.cast(root));
			}
			if (root instanceof Container) {
				found.addAll(find(java.util.Arrays.asList(((Container) root).getComponents()), type));
			}
		}
		return found;
	}

	/** Every table cell and list item, hidden tabs included, is dark with text that stands out. */
	private static void assertReadable(List<Component> roots) throws Exception {
		Set<String> faults = edt(() -> {
			Set<String> bad = new LinkedHashSet<String>();
			for (JTable table : find(roots, JTable.class)) {
				for (int row = 0; row < table.getRowCount(); row++) {
					for (int column = 0; column < table.getColumnCount(); column++) {
						if (table.getValueAt(row, column) instanceof Color) {
							continue; // the swatch of a chart series
						}
						Component cell = table.prepareRenderer(table.getCellRenderer(row, column), row, column);
						check(bad, table.getClass().getName(), cell, table.getBackground());
					}
				}
			}
			for (JList<?> list : find(roots, JList.class)) {
				@SuppressWarnings("unchecked")
				JList<Object> items = (JList<Object>) list;
				ListCellRenderer<Object> renderer = (ListCellRenderer<Object>) items.getCellRenderer();
				for (int i = 0; i < items.getModel().getSize(); i++) {
					Component cell = renderer.getListCellRendererComponent(items, items.getModel().getElementAt(i), i, false, false);
					check(bad, "list in " + list.getParent().getClass().getName(), cell, list.getBackground());
				}
			}
			return bad;
		});
		assertEquals("[]", faults.toString());
	}

	private static void check(Set<String> bad, String where, Component cell, Color behind) {
		Color background = cell.isOpaque() ? cell.getBackground() : behind;
		if (luminance(background) > 0.4) {
			bad.add(where + " light background " + hex(background));
			return;
		}
		if (cell instanceof javax.swing.JLabel && cell.isEnabled()) {
			String text = ((javax.swing.JLabel) cell).getText();
			if (text != null && !text.isEmpty() && contrast(cell.getForeground(), background) < 3) {
				bad.add(where + " text " + hex(cell.getForeground()) + " on " + hex(background));
			}
		}
		// a renderer may be a panel holding the labels that carry the text
		if (cell instanceof javax.swing.JPanel) {
			for (Component child : ((javax.swing.JPanel) cell).getComponents()) {
				check(bad, where, child, background);
			}
		}
	}

	private static String hex(Color color) {
		return String.format("#%06X", color.getRGB() & 0xFFFFFF);
	}

	private static double contrast(Color a, Color b) {
		double x = luminance(a), y = luminance(b);
		return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
	}

	private static double luminance(Color c) {
		float[] rgb = c.getRGBColorComponents(null);
		double[] weight = { 0.2126, 0.7152, 0.0722 };
		double sum = 0;
		for (int i = 0; i < 3; i++) {
			sum += weight[i] * (rgb[i] <= 0.03928 ? rgb[i] / 12.92 : Math.pow((rgb[i] + 0.055) / 1.055, 2.4));
		}
		return sum;
	}

	private static <T> T edt(Callable<T> job) throws Exception {
		Object[] result = new Object[2];
		SwingUtilities.invokeAndWait(() -> {
			try {
				result[0] = job.call();
			} catch (Exception e) {
				result[1] = e;
			}
		});
		if (result[1] != null) {
			throw (Exception) result[1];
		}
		@SuppressWarnings("unchecked")
		T value = (T) result[0];
		return value;
	}
}
