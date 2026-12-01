package jmt.framework.gui.report;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

/**
 * The report window. First the user describes the problem and can look at what was collected, then
 * edits the report as it will be sent, and confirms before anything opens.
 */
class ReportDialog extends JPanel {

	/** Everything that reaches outside the window. */
	interface Actions {
		boolean confirm(Component parent, String message);

		/** @return where to save, or null if the user gave up */
		File chooseZip(Component parent, String suggestedName);

		void browse(URI link) throws Exception;

		/** Opens a draft with the file attached, where the system can do that. */
		void mailWithFile(String to, String subject, String body, File file) throws Exception;

		void mail(URI link) throws Exception;

		void tell(Component parent, String message);
	}

	private static final String NAMES = " They may contain names you chose for stations and classes, "
			+ "including from other models opened since JMT started.";

	private final ReportConfig config;
	private final Actions actions;
	private final Runnable close;
	private Diagnostics diagnostics;
	private Scrubber scrubber;
	private String generated = "";

	private final CardLayout cards = new CardLayout();
	private final JTextField title = new JTextField();
	private final JTextArea description = area("description", 5);
	private final JTextArea steps = area("steps", 3);
	private final JTextArea expected = area("expected", 2);
	private final JTextArea collected = area("diagnostics", 12);
	private final JCheckBox details = new JCheckBox("Include the model, log and error details");
	private final JRadioButton github = new JRadioButton("GitHub issue (public)", true);
	private final JRadioButton email;
	private final JTextArea notice = note("notice");
	private final JButton preview;
	private final JTextArea report = area("report", 18);
	private final JTextArea reportNotice = note("reportNotice");
	private final JButton send;

	ReportDialog(Runnable close, ReportConfig config, Actions actions) {
		this.close = close;
		this.config = config;
		this.actions = actions;
		setLayout(cards);
		email = new JRadioButton("Email to " + config.email);
		title.setName("title");
		details.setName("details");
		github.setName("github");
		email.setName("email");
		collected.setEditable(false);
		collected.setText("Collecting...");

		preview = button("preview", "Preview report", new Runnable() {
			public void run() {
				showPreview();
			}
		});
		preview.setEnabled(false);
		send = button("send", "Open GitHub...", new Runnable() {
			public void run() {
				send();
			}
		});
		add(form(), "form");
		add(previewCard(), "preview");

		ActionListener choice = new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				explain();
			}
		};
		details.addActionListener(choice);
		github.addActionListener(choice);
		email.addActionListener(choice);
		explain();
	}

	private JPanel form() {
		JPanel fields = new JPanel(new GridBagLayout());
		GridBagConstraints at = new GridBagConstraints();
		at.gridx = 0;
		at.fill = GridBagConstraints.BOTH;
		at.weightx = 1;
		at.insets = new Insets(2, 4, 2, 4);
		field(fields, at, "Title:", title, title, 0);
		field(fields, at, "Problem description (required):", description, new JScrollPane(description), 3);
		field(fields, at, "Steps to reproduce:", steps, new JScrollPane(steps), 2);
		field(fields, at, "Expected behavior:", expected, new JScrollPane(expected), 1);

		JTabbedPane tabs = new JTabbedPane();
		tabs.addTab("Your report", fields);
		tabs.addTab("Collected information", new JScrollPane(collected));

		JPanel choices = new JPanel(new BorderLayout(0, 4));
		JPanel where = new JPanel(new FlowLayout(FlowLayout.LEADING));
		ButtonGroup group = new ButtonGroup();
		group.add(github);
		group.add(email);
		where.add(github);
		where.add(email);
		choices.add(where, BorderLayout.NORTH);
		choices.add(details, BorderLayout.CENTER);
		choices.add(notice, BorderLayout.SOUTH);

		JPanel bottom = new JPanel(new BorderLayout(0, 4));
		bottom.add(choices, BorderLayout.CENTER);
		bottom.add(buttons(preview, button("cancel", "Cancel", new Runnable() {
			public void run() {
				done();
			}
		})), BorderLayout.SOUTH);
		return card(tabs, bottom);
	}

	private JPanel previewCard() {
		JPanel middle = new JPanel(new BorderLayout(0, 4));
		middle.add(new JLabel("The report as it will be sent. You can edit it."), BorderLayout.NORTH);
		middle.add(new JScrollPane(report), BorderLayout.CENTER);
		JPanel bottom = new JPanel(new BorderLayout(0, 4));
		bottom.add(reportNotice, BorderLayout.CENTER);
		bottom.add(buttons(button("back", "Back", new Runnable() {
			public void run() {
				cards.show(ReportDialog.this, "form");
			}
		}), send), BorderLayout.SOUTH);
		return card(middle, bottom);
	}

	private static JPanel card(Component middle, Component bottom) {
		JPanel card = new JPanel(new BorderLayout(0, 8));
		card.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
		card.add(middle, BorderLayout.CENTER);
		card.add(bottom, BorderLayout.SOUTH);
		return card;
	}

	private static void field(JPanel panel, GridBagConstraints at, String label, Component input, Component holder,
			int weight) {
		JLabel text = new JLabel(label);
		text.setLabelFor(input);
		at.weighty = 0;
		panel.add(text, at);
		at.weighty = weight;
		panel.add(holder, at);
	}

	private static JPanel buttons(JButton... buttons) {
		JPanel panel = new JPanel(new FlowLayout(FlowLayout.TRAILING));
		for (JButton button : buttons) {
			panel.add(button);
		}
		return panel;
	}

	private static JButton button(String name, String text, final Runnable action) {
		JButton button = new JButton(text);
		button.setName(name);
		button.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				action.run();
			}
		});
		return button;
	}

	private static JTextArea area(String name, int rows) {
		JTextArea area = new JTextArea(rows, 60);
		area.setName(name);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		// Tab moves to the next field, as in a form
		area.setFocusTraversalKeys(java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
		area.setFocusTraversalKeys(java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
		return area;
	}

	private static JTextArea note(String name) {
		JTextArea note = area(name, 3);
		note.setEditable(false);
		note.setFocusable(false);
		note.setOpaque(false);
		return note;
	}

	/** Shows what was collected and allows the report to be written; on the event thread. */
	void collected(Diagnostics found, Scrubber with) {
		diagnostics = found;
		scrubber = with;
		if (title.getText().isEmpty()) {
			title.setText(found.title());
		}
		StringBuilder text = new StringBuilder("Nothing here leaves your computer unless you send it.\n\n")
				.append(found.environment());
		if (found.error != null || !found.stackTrace.isEmpty()) {
			text.append("\nError:\n").append(found.error).append('\n').append(found.stackTrace);
		}
		text.append("\nFiles of the zip, saved only if you tick the box: ")
				.append(String.join(", ", found.fileNames())).append('\n');
		if (found.settings != null) {
			text.append("\nSettings:\n").append(found.settings);
		}
		if (found.log != null) {
			text.append("\nLog since JMT started:\n").append(found.log);
		}
		collected.setText(text.toString());
		collected.setCaretPosition(0);
		preview.setEnabled(true);
	}

	private void explain() {
		boolean toGitHub = github.isSelected();
		String text = details.isSelected()
				? "The model and log will be " + (toGitHub ? "publicly visible on GitHub." : "sent to the JMT team.") + NAMES
				: "Only the title and text of the report are sent" + (toGitHub ? ", and they are public on GitHub."
						+ " You need a GitHub account only to submit." : " to the JMT team.");
		text += "\nDo not report a security vulnerability" + (toGitHub ? " in a public issue" : " like this")
				+ ": write to " + config.email + " (see SECURITY.md).";
		notice.setText(text);
		reportNotice.setText(text);
		send.setText(toGitHub ? "Open GitHub..." : "Open email...");
	}

	private void showPreview() {
		if (description.getText().trim().isEmpty()) {
			actions.tell(this, "Please describe the problem first.");
			return;
		}
		String text = scrubber.text(MarkdownReport.of(diagnostics, description.getText(), steps.getText(),
				expected.getText(), details.isSelected()));
		// what the user changed in the preview stays unless the form changed since
		if (!text.equals(generated)) {
			generated = text;
			report.setText(text);
			report.setCaretPosition(0);
		}
		cards.show(this, "preview");
	}

	private void send() {
		boolean toGitHub = github.isSelected();
		if (!actions.confirm(this, (toGitHub ? "Open GitHub in your browser" : "Open your mail program")
				+ " with this report?\n\n" + reportNotice.getText())) {
			return;
		}
		File zip = null;
		String subject = scrubber.text(title.getText());
		String body = scrubber.text(report.getText());
		if (details.isSelected()) {
			zip = actions.chooseZip(this,
					"jmt-bug-" + new SimpleDateFormat("yyyyMMdd-HHmm").format(new Date()) + ".zip");
			if (zip == null) {
				return;
			}
			try {
				ReportZip.write(zip, diagnostics, body, scrubber);
			} catch (Exception e) {
				e.printStackTrace();
				actions.tell(this, "The zip could not be saved:\n" + e.getMessage());
				return;
			}
		}

		String where = toGitHub ? config.issuesUrl() : config.email;
		String attach = zip == null ? "" : "Saved " + zip.getAbsolutePath() + "\n"
				+ (toGitHub ? "Drag this file onto the page before you submit." : "Attach this file before you send.")
				+ "\n\n";
		if (!toGitHub && zip != null) {
			try {
				actions.mailWithFile(config.email, subject, body, zip);
				actions.tell(this, "Your mail program should open a draft. Check that it is attached, as some programs"
						+ " leave it out:\n" + zip.getAbsolutePath() + "\nIf nothing opened, write to: " + where);
				done();
				return;
			} catch (Exception e) {
				// no xdg-email, as on Windows and macOS: a plain draft, and the user attaches the file
				e.printStackTrace();
			}
		}
		try {
			URI link = toGitHub ? ReportLinks.github(config, subject, body) : ReportLinks.mail(config, subject, body);
			if (toGitHub) {
				actions.browse(link);
			} else {
				actions.mail(link);
			}
			String rest = ReportLinks.fits(link) ? ""
					: "\n\nThe text was too long for the link and was cut. The whole of it:\n\n" + body;
			actions.tell(this, attach + (toGitHub ? "Your browser should open the new issue page."
					: "Your mail program should open a draft.") + "\nIf nothing opened, go to: " + where + rest);
		} catch (Exception e) {
			e.printStackTrace();
			actions.tell(this, attach + "Could not open it. Go to: " + where + "\n\n" + subject + "\n\n" + body);
		}
		done();
	}

	private void done() {
		if (close != null) {
			close.run();
		}
	}

	/** Opens the window at once and collects in the background, so that nothing waits on the screen. */
	static void show(Component parent, final ReportConfig config, final Callable<Scrubber> scrubbing,
			final java.util.function.Function<Scrubber, Diagnostics> collecting) {
		Window owner = parent == null ? null
				: parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent);
		final JDialog dialog = new JDialog(owner, "Report a bug", Dialog.ModalityType.APPLICATION_MODAL);
		final Actions actions = desktop();
		final ReportDialog panel = new ReportDialog(new Runnable() {
			public void run() {
				dialog.dispose();
			}
		}, config, actions);
		new SwingWorker<Diagnostics, Void>() {
			private Scrubber scrubber;

			@Override
			protected Diagnostics doInBackground() throws Exception {
				scrubber = scrubbing.call();
				return collecting.apply(scrubber);
			}

			@Override
			protected void done() {
				try {
					panel.collected(get(), scrubber);
				} catch (Exception e) {
					e.printStackTrace();
					actions.tell(panel, "The diagnostic information could not be collected:\n" + e.getMessage());
				}
			}
		}.execute();
		dialog.setContentPane(panel);
		dialog.pack();
		dialog.setLocationRelativeTo(owner);
		dialog.setVisible(true);
	}

	private static boolean supports(Desktop.Action action) {
		return Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(action);
	}

	/** For Linux desktops where Java cannot open links itself. */
	static void openWith(String command, URI link) throws IOException, InterruptedException {
		run(command, link.toString());
	}

	private static void run(String... command) throws IOException, InterruptedException {
		Process process = new ProcessBuilder(command)
				.redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
		// an opener still running after a few seconds has usually become the browser itself
		if (process.waitFor(5, TimeUnit.SECONDS) && process.exitValue() != 0) {
			throw new IOException(command[0] + " failed with exit code " + process.exitValue());
		}
	}

	private static Actions desktop() {
		return new Actions() {
			public boolean confirm(Component parent, String message) {
				JTextArea text = new JTextArea(message, 6, 60);
				text.setEditable(false);
				text.setOpaque(false);
				text.setLineWrap(true);
				text.setWrapStyleWord(true);
				return JOptionPane.showConfirmDialog(parent, text, "Report a bug", JOptionPane.OK_CANCEL_OPTION,
						JOptionPane.QUESTION_MESSAGE) == JOptionPane.OK_OPTION;
			}

			public File chooseZip(Component parent, String suggestedName) {
				JFileChooser chooser = new JFileChooser();
				chooser.setSelectedFile(new File(System.getProperty("java.io.tmpdir"), suggestedName));
				while (chooser.showSaveDialog(parent) == JFileChooser.APPROVE_OPTION) {
					File file = chooser.getSelectedFile();
					if (!file.exists() || JOptionPane.showConfirmDialog(parent, "Replace " + file.getName() + "?",
							"Report a bug", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
						return file;
					}
				}
				return null;
			}

			public void browse(URI link) throws Exception {
				if (supports(Desktop.Action.BROWSE)) {
					Desktop.getDesktop().browse(link);
				} else {
					openWith("xdg-open", link);
				}
			}

			public void mailWithFile(String to, String subject, String body, File file) throws Exception {
				run("xdg-email", "--utf8", "--subject", subject, "--body", body, "--attach", file.getAbsolutePath(), to);
			}

			public void mail(URI link) throws Exception {
				if (supports(Desktop.Action.MAIL)) {
					Desktop.getDesktop().mail(link);
				} else {
					openWith("xdg-open", link);
				}
			}

			public void tell(Component parent, String message) {
				// a text area, so that the address and the text can be copied
				JTextArea text = new JTextArea(message, Math.min(15, message.split("\n").length + 2), 60);
				text.setEditable(false);
				text.setLineWrap(true);
				text.setWrapStyleWord(true);
				text.setCaretPosition(0);
				JOptionPane.showMessageDialog(parent, new JScrollPane(text), "Report a bug",
						JOptionPane.INFORMATION_MESSAGE);
			}
		};
	}
}
