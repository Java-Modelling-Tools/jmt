package gui.fest;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Dialog;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.prefs.AbstractPreferences;

import javax.swing.JEditorPane;
import javax.swing.JFrame;
import javax.swing.JLabel;

import org.fest.swing.core.BasicRobot;
import org.fest.swing.core.GenericTypeMatcher;
import org.fest.swing.core.Robot;
import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.finder.JOptionPaneFinder;
import org.fest.swing.finder.WindowFinder;
import org.fest.swing.fixture.DialogFixture;
import org.fest.swing.fixture.FrameFixture;
import org.fest.swing.fixture.JOptionPaneFixture;
import org.fest.swing.timing.Condition;
import org.fest.swing.timing.Pause;
import org.fest.swing.timing.Timeout;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import common.update.UpdateChecker;
import common.update.UpdateDialog;
import common.update.UpdateFlow;
import util.TextButtonMatcher;

/**
 * GUI paths of #122 (update check and release notes), with FEST. The SourceForge feed and downloads are
 * replaced by {@link StubUpdateDownloader} and the stored preferences by an in-memory store: no network
 * access, nothing written to the user's preferences. Needs a display; see the gui-tests profile.
 */
public class UpdateGuiTest {

	private static final String RUNNING = "1.5.1";
	private static final String LATEST = "1.6.0";
	private static final String NOTES = "h2. Changes in 1.6.0\n\n* Polling servers fixed\n* Faster charts\n";

	@Rule
	public org.junit.rules.Timeout timeout = org.junit.rules.Timeout.seconds(90);
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Robot robot;
	private FrameFixture owner;
	private UpdateChecker checker;

	@Before
	public void setUp() {
		Assume.assumeFalse("FEST needs a display", GraphicsEnvironment.isHeadless());
		robot = BasicRobot.robotWithNewAwtHierarchy();
		JFrame frame = GuiActionRunner.execute(new GuiQuery<JFrame>() {
			@Override
			protected JFrame executeInEDT() {
				JFrame f = new JFrame("JMT");
				f.setSize(300, 200);
				return f;
			}
		});
		owner = new FrameFixture(robot, frame);
		owner.show();
		checker = new UpdateChecker(new MemoryPreferences());
	}

	@After
	public void tearDown() {
		if (robot != null) {
			robot.cleanUp();
		}
	}

	// ---- UpdateFlow: what the user is told after the check ----

	@Test
	public void checkOnRequestShowsTheNewReleaseWithItsNotes() {
		UpdateFlow.check(owner.component(), true, RUNNING, checker, new StubUpdateDownloader(LATEST, null, NOTES));
		DialogFixture dialog = updateDialog();
		dialog.requireVisible();
		assertEquals("JMT 1.6.0 is available", dialog.component().getTitle());
		assertTrue(notesText(dialog).contains("Polling servers fixed"));
		assertTrue(notesText(dialog).contains("Faster charts"));
	}

	@Test
	public void checkOnRequestWithoutANewerReleaseSaysUpToDate() {
		UpdateFlow.check(owner.component(), true, RUNNING, checker, new StubUpdateDownloader(RUNNING, null, NOTES));
		JOptionPaneFixture pane = optionPane();
		pane.requireTitle("No Update Available").requireInformationMessage().requireMessage("Your software is up to date.");
		pane.okButton().click();
	}

	@Test
	public void checkOnRequestThatCannotReachTheFeedSaysSo() {
		UpdateFlow.check(owner.component(), true, RUNNING, checker, new StubUpdateDownloader(null, new IOException("offline"), ""));
		JOptionPaneFixture pane = optionPane();
		pane.requireTitle("Update Check Failed").requireWarningMessage()
				.requireMessage("Could not check for updates. Please try again later.");
		pane.okButton().click();
	}

	@Test
	public void checkAtStartupShowsNothingForASkippedVersion() throws Exception {
		checker.skip(LATEST);
		StubUpdateDownloader feed = new StubUpdateDownloader(LATEST, null, NOTES);
		UpdateFlow.check(owner.component(), false, RUNNING, checker, feed);
		assertNoDialogAfterTheCheck(feed);
	}

	@Test
	public void checkAtStartupShowsNothingWhenTheFeedFails() throws Exception {
		StubUpdateDownloader feed = new StubUpdateDownloader(null, new IOException("offline"), "");
		UpdateFlow.check(owner.component(), false, RUNNING, checker, feed);
		assertNoDialogAfterTheCheck(feed);
	}

	@Test
	public void checkAtStartupShowsANewVersionThatWasNotSkipped() {
		checker.skip("1.5.9");
		UpdateFlow.check(owner.component(), false, RUNNING, checker, new StubUpdateDownloader(LATEST, null, NOTES));
		updateDialog().requireVisible();
	}

	// ---- UpdateDialog: the user's choices ----

	@Test
	public void skipThisVersionRemembersItAndCloses() throws Exception {
		DialogFixture dialog = openDialog(new StubUpdateDownloader(LATEST, null, NOTES));
		assertEquals("You are running JMT 1.5.1.", labelStartingWith(dialog, "You are running").getText());
		dialog.button(new TextButtonMatcher("Skip this version")).click();
		dialog.requireNotVisible();
		assertEquals(LATEST, checker.skippedVersion());
	}

	@Test
	public void remindMeLaterClosesWithoutSkipping() throws Exception {
		DialogFixture dialog = openDialog(new StubUpdateDownloader(LATEST, null, NOTES));
		dialog.button(new TextButtonMatcher("Remind me later")).click();
		dialog.requireNotVisible();
		assertNull(checker.skippedVersion());
	}

	@Test
	public void successfulDownloadOffersRestart() throws Exception {
		DialogFixture dialog = openDialog(new StubUpdateDownloader(LATEST, null, NOTES));
		dialog.button(new TextButtonMatcher("Download")).click();
		JLabel status = waitForStatus(dialog, "Saved as ");
		assertTrue(status.getText(), status.getText().endsWith("Restart JMT to use the new version."));
		dialog.button(new TextButtonMatcher("Restart now")).requireVisible();
		dialog.button(new TextButtonMatcher("Later")).click();
		dialog.requireNotVisible();
	}

	@Test
	public void failedDownloadExplainsAndOffersTheDownloadPage() throws Exception {
		StubUpdateDownloader stub = new StubUpdateDownloader(LATEST, null, NOTES);
		stub.download = StubUpdateDownloader.Download.FAIL;
		DialogFixture dialog = openDialog(stub);
		dialog.button(new TextButtonMatcher("Download")).click();
		waitForStatus(dialog, "The download failed: server sent an HTML page");
		dialog.button(new TextButtonMatcher("Open download page")).requireVisible();
		dialog.button(new TextButtonMatcher("Close")).click();
		dialog.requireNotVisible();
	}

	@Test
	public void cancelledDownloadReturnsToTheChoices() throws Exception {
		StubUpdateDownloader stub = new StubUpdateDownloader(LATEST, null, NOTES);
		stub.download = StubUpdateDownloader.Download.WAIT_FOR_CANCEL;
		DialogFixture dialog = openDialog(stub);
		dialog.button(new TextButtonMatcher("Download")).click();
		dialog.button(new TextButtonMatcher("Cancel")).click();
		waitForStatus(dialog, "Download cancelled.");
		dialog.button(new TextButtonMatcher("Download")).requireVisible();
		dialog.button(new TextButtonMatcher("Skip this version")).requireVisible();
	}

	@Test
	public void restartWithAnotherToolOpenAsksToCloseItFirst() throws Exception {
		// another visible tool window: restarting now would skip its save prompt, so JMT must not exit
		GuiActionRunner.execute(new GuiQuery<Void>() {
			@Override
			protected Void executeInEDT() {
				JFrame tool = new JFrame("JMVA");
				tool.setBounds(1300, 1000, 200, 100); // away from the dialog, so clicks reach it
				tool.setVisible(true);
				return null;
			}
		});
		DialogFixture dialog = openDialog(new StubUpdateDownloader(LATEST, null, NOTES));
		dialog.button(new TextButtonMatcher("Download")).click();
		waitForStatus(dialog, "Saved as ");
		dialog.button(new TextButtonMatcher("Restart now")).click();
		JOptionPaneFixture pane = optionPane();
		pane.requireTitle("Open models").requireMessage("Please save and close your open models first, then press Restart now.");
		pane.okButton().click();
	}

	// ---- helpers ----

	private DialogFixture openDialog(StubUpdateDownloader downloader) throws IOException {
		final Path jar = Files.createFile(folder.getRoot().toPath().resolve("JMT-singlejar-" + RUNNING + ".jar"));
		final StubUpdateDownloader d = downloader;
		UpdateDialog dialog = GuiActionRunner.execute(new GuiQuery<UpdateDialog>() {
			@Override
			protected UpdateDialog executeInEDT() {
				return new UpdateDialog(owner.component(), LATEST, RUNNING, "<p>notes</p>", checker, d, UpdateChecker.InstallKind.SINGLEJAR, jar);
			}
		});
		DialogFixture fixture = new DialogFixture(robot, dialog);
		fixture.show();
		return fixture;
	}

	private DialogFixture updateDialog() {
		return WindowFinder.findDialog(UpdateDialog.class).withTimeout(10, TimeUnit.SECONDS).using(robot);
	}

	private JOptionPaneFixture optionPane() {
		return JOptionPaneFinder.findOptionPane().withTimeout(10, TimeUnit.SECONDS).using(robot);
	}

	private String notesText(DialogFixture dialog) {
		final JEditorPane notes = robot.finder().findByType(dialog.component(), JEditorPane.class, true);
		return GuiActionRunner.execute(new GuiQuery<String>() {
			@Override
			protected String executeInEDT() {
				return notes.getText();
			}
		});
	}

	private JLabel labelStartingWith(DialogFixture dialog, final String prefix) {
		return robot.finder().find(dialog.component(), new GenericTypeMatcher<JLabel>(JLabel.class) {
			@Override
			protected boolean isMatching(JLabel label) {
				return label.getText() != null && label.getText().startsWith(prefix);
			}
		});
	}

	private JLabel waitForStatus(final DialogFixture dialog, final String prefix) {
		Pause.pause(new Condition("status starting with '" + prefix + "'") {
			@Override
			public boolean test() {
				return !robot.finder().findAll(dialog.component(), new GenericTypeMatcher<JLabel>(JLabel.class) {
					@Override
					protected boolean isMatching(JLabel label) {
						return label.getText() != null && label.getText().startsWith(prefix);
					}
				}).isEmpty();
			}
		}, Timeout.timeout(10, TimeUnit.SECONDS));
		return labelStartingWith(dialog, prefix);
	}

	/** Waits until the stub feed was read and the result handled, then checks that no dialog opened. */
	private void assertNoDialogAfterTheCheck(final StubUpdateDownloader feed) {
		Pause.pause(new Condition("feed read") {
			@Override
			public boolean test() {
				return feed.feedReads.get() > 0;
			}
		}, Timeout.timeout(10, TimeUnit.SECONDS));
		Pause.pause(1000); // let SwingWorker.done() run
		robot.waitForIdle();
		boolean dialogShown = GuiActionRunner.execute(new GuiQuery<Boolean>() {
			@Override
			protected Boolean executeInEDT() {
				for (Window w : Window.getWindows()) {
					if (w instanceof Dialog && w.isShowing()) {
						return true;
					}
				}
				return false;
			}
		});
		assertFalse("no dialog expected at startup", dialogShown);
	}

	/** Preferences kept in memory, so tests never touch the user's stored JMT preferences. */
	private static final class MemoryPreferences extends AbstractPreferences {
		private final Map<String, String> values = new HashMap<String, String>();

		MemoryPreferences() {
			super(null, "");
		}

		@Override
		protected void putSpi(String key, String value) {
			values.put(key, value);
		}

		@Override
		protected String getSpi(String key) {
			return values.get(key);
		}

		@Override
		protected void removeSpi(String key) {
			values.remove(key);
		}

		@Override
		protected void removeNodeSpi() {
		}

		@Override
		protected String[] keysSpi() {
			return values.keySet().toArray(new String[0]);
		}

		@Override
		protected String[] childrenNamesSpi() {
			return new String[0];
		}

		@Override
		protected AbstractPreferences childSpi(String name) {
			throw new UnsupportedOperationException();
		}

		@Override
		protected void syncSpi() {
		}

		@Override
		protected void flushSpi() {
		}
	}
}
