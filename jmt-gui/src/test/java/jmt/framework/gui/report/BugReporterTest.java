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
		boolean cannotAttach;
		final List<File> attached = new ArrayList<File>();
		int chosen;
		final List<URI> browsed = new ArrayList<URI>();
		final List<URI> mailed = new ArrayList<URI>();
		final List<String> told = new ArrayList<String>();
		boolean confirm = true;
		final List<String> confirmed = new ArrayList<String>();

		public boolean confirm(java.awt.Component parent, String message) {
			confirmed.add(message);
			return confirm;
		}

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

		public void mailWithFile(String to, String subject, String body, File file) throws IOException {
			if (cannotAttach) {
				throw new IOException("no xdg-email");
			}
			assertEquals("jmt@univaq.it", to);
			assertTrue(subject.length() > 0 && body.contains("boom"));
			attached.add(file);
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

	private final ReportConfig config = ReportConfig.load();
	private final Scrubber scrubber = new Scrubber("/home/jane", "jane", "pc");

	private ReportDialog dialog() {
		ReportDialog dialog = new ReportDialog(null, config, fake);
		dialog.collected(new DiagnosticCollector(scrubber, config)
				.failure("it broke", new IllegalStateException("boom")).collect(), scrubber);
		return dialog;
	}

	private static JTextArea area(ReportDialog dialog, String name) {
		return find(dialog, JTextArea.class, name);
	}

	/** Fills in the one required field and goes to the preview. */
	private static void preview(ReportDialog dialog) {
		area(dialog, "description").setText("my own words, from /home/jane/m");
		click(dialog, "preview");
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
	public void theDescriptionIsRequired() {
		ReportDialog dialog = dialog();
		click(dialog, "preview");
		assertTrue(fake.told.get(0), fake.told.get(0).contains("describe"));
		assertEquals("", area(dialog, "report").getText());
	}

	@Test
	public void nothingCanBeSentBeforeTheDiagnosticsAreCollected() {
		ReportDialog dialog = new ReportDialog(null, config, fake);
		assertFalse(find(dialog, AbstractButton.class, "preview").isEnabled());
		assertTrue(area(dialog, "diagnostics").getText().startsWith("Collecting"));
	}

	@Test
	public void theCollectedInformationCanBeInspected() {
		String shown = area(dialog(), "diagnostics").getText();
		for (String part : new String[] { "**Architecture**", "it broke", "IllegalStateException: boom" }) {
			assertTrue(part, shown.contains(part));
		}
	}

	@Test
	public void withoutTheTickOnlyTheUsersTextAndTheVersionsLeave() throws Exception {
		ReportDialog dialog = dialog();
		assertFalse("off by default", find(dialog, AbstractButton.class, "details").isSelected());
		find(dialog, JTextField.class, "title").setText("my title");
		preview(dialog);
		assertTrue(fake.browsed.isEmpty());
		click(dialog, "send");
		assertEquals(0, fake.chosen);
		assertEquals(0, folder.getRoot().list().length);
		String link = URLDecoder.decode(fake.browsed.get(0).toString(), "UTF-8");
		assertTrue(link, link.contains("title=my title&labels=bug&template=bug_report.md&body=## Description"));
		assertTrue(link, link.contains("my own words, from ~/m") && link.contains("## Environment"));
		assertFalse(link, link.contains("boom"));
	}

	@Test
	public void theEditedPreviewIsWhatGetsSent() throws Exception {
		ReportDialog dialog = dialog();
		preview(dialog);
		area(dialog, "report").setText("changed by me in /home/jane/z");
		click(dialog, "back");
		click(dialog, "preview");
		assertEquals("edits survive going back and forth", "changed by me in /home/jane/z",
				area(dialog, "report").getText());
		click(dialog, "send");
		assertTrue(URLDecoder.decode(fake.browsed.get(0).toString(), "UTF-8").endsWith("body=changed by me in ~/z"));
	}

	@Test
	public void nothingOpensWithoutConfirmation() {
		fake.confirm = false;
		ReportDialog dialog = dialog();
		click(dialog, "details");
		preview(dialog);
		click(dialog, "send");
		assertTrue(fake.confirmed.get(0), fake.confirmed.get(0).contains("publicly visible on GitHub"));
		assertEquals(0, fake.chosen);
		assertTrue(fake.browsed.isEmpty());
	}

	@Test
	public void withTheTickTheZipIsSavedThenTheDraftOpens() {
		ReportDialog dialog = dialog();
		click(dialog, "email");
		click(dialog, "details");
		String notice = area(dialog, "notice").getText();
		assertTrue(notice, notice.startsWith("The model and log will be sent to the JMT team."));
		preview(dialog);
		assertTrue(area(dialog, "report").getText().contains("boom"));
		click(dialog, "send");
		assertTrue(fake.zip.isFile());
		assertEquals(java.util.Collections.singletonList(fake.zip), fake.attached);
		assertTrue("one draft only", fake.mailed.isEmpty() && fake.browsed.isEmpty());
		assertTrue(fake.told.get(0), fake.told.get(0).contains(fake.zip.getAbsolutePath()));
		assertTrue(fake.told.get(0), fake.told.get(0).contains("Check that it is attached"));
	}

	@Test
	public void whenNothingCanAttachTheDraftOpensAndAsksForTheFile() {
		fake.cannotAttach = true;
		ReportDialog dialog = dialog();
		click(dialog, "email");
		click(dialog, "details");
		preview(dialog);
		click(dialog, "send");
		assertEquals(1, fake.mailed.size());
		assertTrue(fake.told.get(0), fake.told.get(0).contains("Attach this file before you send."));
	}

	@Test
	public void theNoticesSayWhatBecomesPublicAndHowToReportVulnerabilities() {
		ReportDialog dialog = dialog();
		String notice = area(dialog, "notice").getText();
		assertTrue(notice, notice.startsWith("Only the title and text of the report are sent, and they are public"));
		assertTrue(notice, notice.contains("security vulnerability") && notice.contains("jmt@univaq.it"));
		click(dialog, "details");
		notice = area(dialog, "notice").getText();
		assertTrue(notice, notice.startsWith("The model and log will be publicly visible on GitHub. They may contain "
				+ "names you chose for stations and classes, including from other models opened since JMT started."));
	}

	@Test
	public void withoutJavaSupportTheSystemOpenerIsUsedAndItsFailureIsReported() throws Exception {
		org.junit.Assume.assumeTrue(new File("/bin/true").exists() || new File("/usr/bin/true").exists());
		URI link = URI.create("https://example.org/?body=a%20b&labels=bug");
		ReportDialog.openWith("true", link);
		for (String opener : new String[] { "false", "jmt-no-such-opener" }) {
			try {
				ReportDialog.openWith(opener, link);
				org.junit.Assert.fail(opener);
			} catch (IOException expected) {
				// the dialog then shows the address and the text
			}
		}
	}

	@Test
	public void cancelledSaveStopsThere() {
		fake.zip = null;
		ReportDialog dialog = dialog();
		click(dialog, "details");
		preview(dialog);
		click(dialog, "send");
		assertTrue(fake.browsed.isEmpty() && fake.mailed.isEmpty());
	}

	@Test
	public void unwritableZipSaysWhyAndOpensNothing() {
		fake.zip = new File(folder.getRoot(), "no/such/folder.zip");
		ReportDialog dialog = dialog();
		click(dialog, "details");
		preview(dialog);
		click(dialog, "send");
		assertTrue(fake.browsed.isEmpty());
		assertTrue(fake.told.get(0), fake.told.get(0).contains("could not be saved"));
	}

	@Test
	public void noBrowserShowsTheAddress() {
		fake.broken = true;
		ReportDialog dialog = dialog();
		preview(dialog);
		click(dialog, "send");
		assertTrue(fake.told.get(0), fake.told.get(0).contains(config.repository + "/issues/new"));
		assertTrue(fake.told.get(0), fake.told.get(0).contains("my own words"));
	}

	@Test
	public void aTextTooLongForTheLinkIsHandedBack() {
		ReportDialog dialog = dialog();
		preview(dialog);
		area(dialog, "report").setText(new String(new char[9000]).replace('\0', 'y') + "THEEND");
		click(dialog, "send");
		assertTrue(fake.told.get(0).contains("too long for the link") && fake.told.get(0).contains("THEEND"));
	}

	@Test
	public void startupInstallsTheCrashHandlerOnce() {
		BugReporter.install();
		Thread.UncaughtExceptionHandler handler = Thread.getDefaultUncaughtExceptionHandler();
		assertTrue(handler != null);
		BugReporter.install();
		assertTrue(handler == Thread.getDefaultUncaughtExceptionHandler());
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
