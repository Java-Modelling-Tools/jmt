package jmt.framework.gui.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JMenu;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import jmt.framework.gui.components.JMTMenuBar;
import jmt.framework.gui.listeners.AbstractJMTAction;
import jmt.framework.gui.listeners.MenuAction;

public class BugReporterTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** Stands in for the file chooser, the browser and the mail program. */
	private final class Fake implements ReportDialog.Actions {
		File zip;
		boolean broken;
		int chosen;
		final List<URI> browsed = new ArrayList<URI>();
		final List<URI> mailed = new ArrayList<URI>();
		final List<String> told = new ArrayList<String>();
		Runnable whileChoosing;

		public File chooseZip(java.awt.Component parent, String suggestedName) {
			chosen++;
			assertTrue(suggestedName, suggestedName.matches("jmt-bug-\\d{8}-\\d{4}\\.zip"));
			return zip;
		}

		public void browse(URI link) throws IOException {
			if (broken) {
				throw new IOException("no browser");
			}
			browsed.add(link);
		}

		public void mail(URI link) {
			mailed.add(link);
		}

		public void tell(java.awt.Component parent, String message) {
			told.add(message);
		}
	}

	private final Fake fake = new Fake();

	@Before
	public void display() {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		fake.zip = new File(folder.getRoot(), "bug.zip");
	}

	private ReportDialog dialog() {
		BugReport report = new BugReport(null, "it broke", null, new Scrubber("/home/jane", "jane", "pc"), null, 0, null);
		return new ReportDialog(null, report, fake);
	}

	private static <T extends Component> T find(Component from, Class<T> type, String name) {
		if (type.isInstance(from) && (name == null || name.equals(from.getName()))) {
			return type.cast(from);
		}
		if (from instanceof Container) {
			for (Component child : ((Container) from).getComponents()) {
				T found = find(child, type, name);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	private static void click(ReportDialog dialog, String name) {
		find(dialog, AbstractButton.class, name).doClick();
	}

	@Test
	public void helpMenusOfferTheReport() {
		JMTMenuBar bar = new JMTMenuBar(common.JMTImageLoader.getImageLoader());
		bar.addMenu(new MenuAction("File", new AbstractJMTAction[0]));
		bar.addMenu(new MenuAction("Help", new AbstractJMTAction[0]));
		JMenu file = bar.getMenu(0);
		JMenu help = bar.getMenu(1);
		assertEquals(0, file.getItemCount());
		assertEquals("Report a bug…", help.getItem(help.getItemCount() - 1).getText());
		// JWAT reads the action of every menu item
		assertTrue(help.getItem(help.getItemCount() - 1).getAction().getValue(javax.swing.Action.SHORT_DESCRIPTION) != null);
	}

	@Test
	public void aRepeatingFaultIsOfferedOnce() {
		Throwable[] same = new Throwable[2];
		for (int i = 0; i < 2; i++) {
			same[i] = new IllegalStateException("x" + i);
		}
		Throwable other = new IllegalStateException("y");
		assertTrue(BugReporter.firstTime(same[0]));
		assertFalse(BugReporter.firstTime(same[1]));
		assertTrue(BugReporter.firstTime(other));
	}

	@Test
	public void descriptionOnlyWritesNoFile() throws Exception {
		ReportDialog dialog = dialog();
		find(dialog, JTextArea.class, "description").setText("my own words, from /home/jane/m");
		find(dialog, JTextField.class, "title").setText("my title");
		click(dialog, "descriptionOnly");
		assertEquals(0, fake.chosen);
		assertEquals(0, folder.getRoot().list().length);
		String link = URLDecoder.decode(fake.browsed.get(0).toString(), "UTF-8");
		assertTrue(link, link.contains("title=my title&body=my own words, from ~/m"));
		assertFalse(link, link.contains("it broke"));
	}

	@Test
	public void acceptSavesTheZipThenOpensTheLink() {
		ReportDialog dialog = dialog();
		click(dialog, "email");
		String notice = find(dialog, JTextArea.class, "notice").getText();
		assertTrue(notice, notice.startsWith("The model and log will be sent to the JMT team."));
		click(dialog, "accept");
		assertTrue(fake.zip.isFile());
		assertEquals(1, fake.mailed.size());
		assertTrue(fake.browsed.isEmpty());
		assertTrue(fake.told.get(0), fake.told.get(0).contains(fake.zip.getAbsolutePath()));
	}

	@Test
	public void githubNoticeSaysPublic() {
		String notice = find(dialog(), JTextArea.class, "notice").getText();
		assertTrue(notice, notice.startsWith("The model and log will be publicly visible on GitHub. They may contain "
				+ "names you chose for stations and classes, including from other models opened since JMT started."));
	}

	@Test
	public void cancelledSaveStopsThere() {
		fake.zip = null;
		click(dialog(), "accept");
		assertTrue(fake.browsed.isEmpty() && fake.mailed.isEmpty());
	}

	@Test
	public void unwritableZipSaysWhyAndOpensNothing() {
		fake.zip = new File(folder.getRoot(), "no/such/folder.zip");
		click(dialog(), "accept");
		assertTrue(fake.browsed.isEmpty());
		assertTrue(fake.told.get(0), fake.told.get(0).contains("could not be saved"));
	}

	@Test
	public void noBrowserShowsTheAddress() {
		fake.broken = true;
		ReportDialog dialog = dialog();
		click(dialog, "descriptionOnly");
		assertTrue(fake.told.get(0), fake.told.get(0).contains(ReportLinks.ISSUES));
		assertTrue(fake.told.get(0), fake.told.get(0).contains("it broke"));
	}

	@Test
	public void aFaultWhileReportingDoesNotOpenAnother() throws Exception {
		javax.swing.SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				final int[] opened = new int[1];
				BugReporter.onlyOne(new Runnable() {
					public void run() {
						opened[0]++;
						BugReporter.onlyOne(this);
					}
				});
				assertEquals(1, opened[0]);
			}
		});
	}

	private static final class Window extends javax.swing.JFrame implements BugReportSource {
		public String toolName() {
			return "T";
		}

		public String modelExtension() {
			return null;
		}

		public void writeModel(File file) {
		}
	}

	@Test
	public void aCrashWithoutFocusTakesTheOnlyOpenModel() {
		Window one = new Window();
		Window two = new Window();
		try {
			one.setVisible(true);
			assertTrue(BugReporter.onlySource(new java.awt.Window[] { one, two }) == one);
			two.setVisible(true);
			// which model failed cannot be told: attaching the wrong one would give it away for nothing
			assertTrue(BugReporter.onlySource(new java.awt.Window[] { one, two }) == null);
		} finally {
			one.dispose();
			two.dispose();
		}
	}

	@Test
	public void aFaultDuringAnotherDialogIsOfferedLater() throws Exception {
		final Throwable fault = new IllegalStateException("while busy");
		javax.swing.SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				BugReporter.onlyOne(new Runnable() {
					public void run() {
						BugReporter.offer(fault);
					}
				});
			}
		});
		assertTrue(BugReporter.firstTime(fault));
	}
}
