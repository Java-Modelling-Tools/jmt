package common.panels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;

import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.Test;

import jsimwiz.definitions.JSIMModel;

public class MeasurePanelLayoutTest {

	@Test
	public void longCsvPathStopsBeforeTheLogSettings() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			JSIMModel model = new JSIMModel();
			String path = "/home/someone/a-rather-long-folder-name/another-one/and-another/results/of/the/simulation/runs";
			model.setLoggingGlbParameter("path", path);
			MeasurePanel panel = new MeasurePanel(model, model, model);
			panel.setSize(700, 500);
			layout(panel);

			JLabel shown = label(panel, "CSV files path:");
			JLabel overwrite = label(panel, "Overwrite:");
			int pathEnd = SwingUtilities.convertPoint(shown, shown.getWidth(), 0, panel).x;
			int settingsStart = SwingUtilities.convertPoint(overwrite, 0, 0, panel).x;
			assertTrue("path ends at " + pathEnd + ", settings start at " + settingsStart, pathEnd <= settingsStart);
			assertEquals("the whole path stays available", path, shown.getToolTipText());
		});
	}

	private static void layout(Container container) {
		container.doLayout();
		for (Component child : container.getComponents()) {
			if (child instanceof Container) {
				layout((Container) child);
			}
		}
	}

	private static JLabel label(Container container, String start) {
		for (Component child : container.getComponents()) {
			if (child instanceof JLabel && String.valueOf(((JLabel) child).getText()).startsWith(start)) {
				return (JLabel) child;
			}
			if (child instanceof Container) {
				JLabel found = label((Container) child, start);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
