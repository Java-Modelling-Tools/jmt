package common.update;

import java.awt.Frame;
import java.io.File;
import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.prefs.Preferences;

import javax.swing.JOptionPane;
import javax.swing.SwingWorker;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jmt.common.GlobalSettings;

/**
 * Entry points of the update check: silently in the background at startup, or on request from the
 * Upgrade button, which also reports "up to date" and failures.
 */
public final class UpdateFlow {

	private static final Logger logger = LoggerFactory.getLogger(UpdateFlow.class);

	private UpdateFlow() {
	}

	/** Checks in the background; shows the notice only for a newer release the user has not skipped. */
	public static void checkAtStartup(Frame owner) {
		check(owner, false);
	}

	/** Checks in the background and always tells the user the outcome; ignores a skipped version. */
	public static void checkOnRequest(Frame owner) {
		check(owner, true);
	}

	private static void check(final Frame owner, final boolean onRequest) {
		String setting = GlobalSettings.getSetting(GlobalSettings.VERSION);
		final String running = setting == null ? "" : setting.trim();
		check(owner, onRequest, running, new UpdateChecker(Preferences.userNodeForPackage(UpdateChecker.class)), new UpdateDownloader(running));
	}

	/** The check with its collaborators given, so that tests can replace the network and the stored preferences. */
	public static void check(final Frame owner, final boolean onRequest, final String running, final UpdateChecker checker,
			final UpdateDownloader downloader) {
		new SwingWorker<String[], Void>() {
			/** @return {latest, notes as HTML}, {latest} when there is nothing to show */
			@Override
			protected String[] doInBackground() throws Exception {
				Optional<String> latest = downloader.latestVersion();
				if (!latest.isPresent()) {
					throw new IllegalStateException("No release found in the feed");
				}
				String v = latest.get();
				boolean show = onRequest ? UpdateChecker.isNewer(v, running) : checker.shouldNotifyAtStartup(v, running);
				if (!show) {
					return new String[] { v };
				}
				return new String[] { v, ReleaseNotesFormatter.toHtml(downloader.releaseNotes(v)) };
			}

			@Override
			protected void done() {
				String[] result;
				try {
					result = get();
				} catch (InterruptedException | ExecutionException e) {
					logger.debug("Update check failed", e);
					if (onRequest) {
						JOptionPane.showMessageDialog(owner, "Could not check for updates. Please try again later.",
								"Update Check Failed", JOptionPane.WARNING_MESSAGE);
					}
					return;
				}
				if (result.length == 2) {
					File location = UpdateChecker.runningLocation();
					new UpdateDialog(owner, result[0], running, result[1], checker, downloader,
							UpdateChecker.detectInstallKind(), location == null ? null : location.toPath()).setVisible(true);
				} else if (onRequest) {
					JOptionPane.showMessageDialog(owner, "Your software is up to date.", "No Update Available",
							JOptionPane.INFORMATION_MESSAGE);
				}
			}
		}.execute();
	}
}
