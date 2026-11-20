package common.update;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.io.IOException;
import java.io.InterruptedIOException;
import java.net.URI;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.HyperlinkEvent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Notice of a new JMT release: its release notes and the Download / Remind me later / Skip this
 * version actions, then the download progress and Restart now / Later.
 */
public class UpdateDialog extends JDialog {

	private static final long serialVersionUID = 1L;
	private static final Logger logger = LoggerFactory.getLogger(UpdateDialog.class);

	private final Frame owner;
	private final String latest;
	private final UpdateChecker checker;
	private final UpdateDownloader downloader;
	private final UpdateChecker.InstallKind kind;
	private final Path runningJar;

	private final JLabel status = new JLabel(" ");
	private final JProgressBar progress = new JProgressBar();
	private final JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
	private volatile boolean cancelled;
	private Path downloaded;

	public UpdateDialog(Frame owner, String latest, String running, String notesHtml, UpdateChecker checker,
			UpdateDownloader downloader, UpdateChecker.InstallKind kind, Path runningJar) {
		super(owner, "JMT " + latest + " is available", false);
		this.owner = owner;
		this.latest = latest;
		this.checker = checker;
		this.downloader = downloader;
		this.kind = kind;
		this.runningJar = runningJar;

		JLabel header = new JLabel("You are running JMT " + running + ".");
		header.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

		String body = notesHtml.isEmpty()
				? "<p>See the <a href=\"" + downloader.folderUrl(latest) + "\">release page</a> for the list of changes.</p>"
				: notesHtml;
		JEditorPane notes = new JEditorPane("text/html", "<html><body>" + body + "</body></html>");
		notes.setEditable(false);
		notes.addHyperlinkListener(e -> {
			if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED) {
				browse(e.getURL().toString());
			}
		});
		notes.setCaretPosition(0);
		JScrollPane scroll = new JScrollPane(notes);
		scroll.setPreferredSize(new Dimension(620, 400));

		progress.setVisible(false);
		JPanel south = new JPanel(new BorderLayout());
		JPanel statusPanel = new JPanel(new BorderLayout(0, 4));
		statusPanel.setBorder(BorderFactory.createEmptyBorder(4, 8, 0, 8));
		statusPanel.add(status, BorderLayout.NORTH);
		statusPanel.add(progress, BorderLayout.SOUTH);
		south.add(statusPanel, BorderLayout.NORTH);
		south.add(buttons, BorderLayout.SOUTH);

		getContentPane().add(header, BorderLayout.NORTH);
		getContentPane().add(scroll, BorderLayout.CENTER);
		getContentPane().add(south, BorderLayout.SOUTH);
		setDefaultCloseOperation(DISPOSE_ON_CLOSE);

		showChoices();
		pack();
		setLocationRelativeTo(owner);
	}

	private void showChoices() {
		setButtons(button("Download", this::download), button("Remind me later", this::dispose), button("Skip this version", () -> {
			checker.skip(latest);
			dispose();
		}));
	}

	private void download() {
		if (kind == UpdateChecker.InstallKind.OTHER) {
			browse(downloader.folderUrl(latest));
			dispose();
			return;
		}
		cancelled = false;
		final Path dir = UpdateDownloader.targetDir(kind, runningJar);
		status.setText("Downloading " + UpdateDownloader.fileName(latest, kind) + "...");
		progress.setValue(0);
		progress.setIndeterminate(true);
		progress.setVisible(true);
		setButtons(button("Cancel", () -> cancelled = true));

		new SwingWorker<Path, Void>() {
			@Override
			protected Path doInBackground() throws Exception {
				return downloader.download(latest, kind, dir, (done, total) -> {
					SwingUtilities.invokeLater(() -> {
						if (total > 0) {
							progress.setIndeterminate(false);
							progress.setValue((int) (100 * done / total));
						}
					});
					return !cancelled;
				});
			}

			@Override
			protected void done() {
				progress.setVisible(false);
				try {
					downloaded = get();
				} catch (InterruptedException | ExecutionException e) {
					Throwable cause = e.getCause() == null ? e : e.getCause();
					if (cause instanceof InterruptedIOException) {
						status.setText("Download cancelled.");
						showChoices();
					} else {
						logger.debug("Update download failed", cause);
						status.setText("The download failed: " + cause.getMessage());
						setButtons(button("Open download page", () -> browse(downloader.folderUrl(latest))), button("Close", UpdateDialog.this::dispose));
					}
					return;
				}
				status.setText(kind == UpdateChecker.InstallKind.SINGLEJAR
						? "Saved as " + downloaded + ". Restart JMT to use the new version."
						: "Saved as " + downloaded + ". Restart to close JMT and run the installer.");
				setButtons(button("Restart now", UpdateDialog.this::restart), button("Later", UpdateDialog.this::dispose));
			}
		}.execute();
	}

	private void restart() {
		// Tool windows share this JVM: exiting would skip their save prompts.
		for (Frame f : Frame.getFrames()) {
			if (f != owner && f.isDisplayable() && f.isVisible()) {
				JOptionPane.showMessageDialog(this, "Please save and close your open models first, then press Restart now.",
						"Open models", JOptionPane.INFORMATION_MESSAGE);
				return;
			}
		}
		boolean windows = System.getProperty("os.name", "").toLowerCase().startsWith("windows");
		String java = Paths.get(System.getProperty("java.home"), "bin", windows ? "javaw.exe" : "java").toString();
		try {
			new ProcessBuilder(java, "-jar", downloaded.toString()).inheritIO().start();
		} catch (IOException e) {
			logger.debug("Cannot start " + downloaded, e);
			status.setText("Could not start " + downloaded + ": " + e.getMessage());
			return;
		}
		System.exit(0);
	}

	private void setButtons(JButton... bs) {
		buttons.removeAll();
		for (JButton b : bs) {
			buttons.add(b);
		}
		buttons.revalidate();
		buttons.repaint();
	}

	private static JButton button(String text, Runnable action) {
		JButton b = new JButton(text);
		b.addActionListener(e -> action.run());
		return b;
	}

	private void browse(String url) {
		try {
			Desktop.getDesktop().browse(new URI(url));
		} catch (Exception e) {
			logger.debug("Cannot open " + url, e);
			JOptionPane.showMessageDialog(this, "Open this address in your browser:\n" + url, "Download page",
					JOptionPane.INFORMATION_MESSAGE);
		}
	}
}
