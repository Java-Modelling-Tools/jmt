package jwat.workloadAnalysis.utils;

import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;

import javax.swing.JFrame;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.Assume;
import org.junit.Test;

public class SteppedComboBoxTest {

	@Test
	public void popupOpensUnderBothThemes() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		final LookAndFeel previous = UIManager.getLookAndFeel();
		try {
			for (final String theme : new String[] { "com.formdev.flatlaf.FlatLightLaf", "com.formdev.flatlaf.FlatDarkLaf" }) {
				UIManager.setLookAndFeel(theme);
				SwingUtilities.invokeAndWait(new Runnable() {
					public void run() {
						JFrame frame = new JFrame();
						SteppedComboBox box = new SteppedComboBox(new String[] { "a", "b" });
						frame.add(box);
						frame.pack();
						frame.setVisible(true);
						box.setPopupVisible(true);
						assertTrue(theme, box.isPopupVisible());
						box.setPopupVisible(false);
						frame.dispose();
					}
				});
			}
		} finally {
			UIManager.setLookAndFeel(previous);
		}
	}
}
