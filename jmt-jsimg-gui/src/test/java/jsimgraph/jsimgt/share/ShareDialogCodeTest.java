package jsimgraph.jsimgt.share;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.io.File;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

/** The login code must be easy to read and to copy; skipped without a display (run with xvfb-run). */
public class ShareDialogCodeTest {

	private static String clipboard() throws Exception {
		return (String) Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
	}

	@Test
	public void theCodeIsLargeSelectableAndCopied() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			ShareDialog d = new ShareDialog(new File("."), new Http(false));
			assertFalse(d.codePanel.isVisible());
			d.showCode("ABCD-1234", "https://github.com/login/device");
			assertTrue(d.codePanel.isVisible());
			assertEquals("ABCD-1234", d.code.getText());
			assertEquals("https://github.com/login/device", d.address.getText());
			assertFalse(d.code.isEditable()); // read-only text fields can still be selected and copied
			assertTrue(d.code.getFont().getSize() >= 2 * d.address.getFont().getSize());
			try {
				assertEquals("ABCD-1234", clipboard());
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection("other"), null);
				d.copy.doClick();
				assertEquals("ABCD-1234", clipboard());
			} catch (Exception e) {
				throw new AssertionError(e);
			}
		});
	}

	@Test
	public void theHighlightedTemplateIsAlreadyChosen() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		File file = new File(java.nio.file.Files.createTempDirectory("share").toFile(), "my-par.jsimgt");
		java.nio.file.Files.write(file.toPath(), CommunityClientTest.resource("Parallel"));
		SwingUtilities.invokeAndWait(() -> {
			ShareDialog d = new ShareDialog(file.getParentFile(), new Http(false));
			assertFalse(d.submit.isEnabled());
			d.select(file);
			assertTrue(d.submit.isEnabled());
			assertEquals(file.getAbsolutePath(), d.path.getText());
		});
	}

	@Test
	public void successSaysSoAndClosesTheWindowButAnErrorStays() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		SwingUtilities.invokeAndWait(() -> {
			ShareDialog d = new ShareDialog(new File("."), new Http(false));
			int[] said = { 0 };
			d.announceSent = () -> said[0]++;
			javax.swing.JDialog window = new javax.swing.JDialog();
			window.add(d);
			window.pack();
			window.setVisible(true);
			d.finished("GitHub rejected the login");
			assertTrue(window.isVisible());
			assertEquals("GitHub rejected the login", d.status.getText());
			assertEquals(0, said[0]);
			d.finished(null);
			assertFalse(window.isVisible());
			assertEquals(1, said[0]);
			window.dispose();
		});
	}
}
