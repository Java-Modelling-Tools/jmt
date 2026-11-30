package jmt.framework.gui.report;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Desktop;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.net.URI;
import java.text.SimpleDateFormat;
import java.util.Date;

import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/** The report window: what will be sent, who will see it, and where to send it. */
class ReportDialog extends JPanel {

	/** Everything that reaches outside the window. */
	interface Actions {
		/** @return where to save, or null if the user gave up */
		File chooseZip(Component parent, String suggestedName);

		void browse(URI link) throws Exception;

		void mail(URI link) throws Exception;

		void tell(Component parent, String message);
	}

	private static final String SAME = "They may contain names you chose for stations and classes, "
			+ "including from other models opened since JMT started.";
	private static final String ONLY = "\n\nWith \"Description only\", just the title and description above are sent";
	private static final String GITHUB_NOTICE = "The model and log will be publicly visible on GitHub. " + SAME
			+ ONLY + ", and they are public too. Check them: an error message can repeat such names.";
	private static final String EMAIL_NOTICE = "The model and log will be sent to the JMT team. " + SAME + ONLY
			+ ". Check them: an error message can repeat such names.";

	private final BugReport report;
	private final Actions actions;
	private final Runnable close;

	private final JTextField title = new JTextField();
	private final JTextArea description = new JTextArea(12, 60);
	private final JTextArea notice = new JTextArea(5, 60);
	private final JRadioButton github = new JRadioButton("GitHub issue (public)", true);
	private final JRadioButton email = new JRadioButton("Email to " + ReportLinks.ADDRESS);

	ReportDialog(Runnable close, BugReport report, Actions actions) {
		super(new BorderLayout(0, 8));
		this.report = report;
		this.actions = actions;
		this.close = close;
		setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

		title.setName("title");
		title.setText(report.subject());
		description.setName("description");
		description.setText(report.description());
		description.setLineWrap(true);
		description.setWrapStyleWord(true);
		description.setCaretPosition(0);
		notice.setName("notice");
		notice.setText(GITHUB_NOTICE);
		notice.setEditable(false);
		notice.setOpaque(false);
		notice.setLineWrap(true);
		notice.setWrapStyleWord(true);

		JPanel top = new JPanel(new BorderLayout(8, 0));
		JLabel titleLabel = new JLabel("Title:");
		titleLabel.setLabelFor(title);
		top.add(titleLabel, BorderLayout.WEST);
		top.add(title, BorderLayout.CENTER);
		add(top, BorderLayout.NORTH);
		add(new JScrollPane(description), BorderLayout.CENTER);

		JPanel bottom = new JPanel(new BorderLayout(0, 6));
		bottom.add(new JLabel("Files in the zip: " + String.join(", ", report.fileNames())), BorderLayout.NORTH);
		bottom.add(notice, BorderLayout.CENTER);
		JPanel choices = new JPanel(new BorderLayout());
		JPanel where = new JPanel(new FlowLayout(FlowLayout.LEADING));
		ButtonGroup group = new ButtonGroup();
		for (JRadioButton button : new JRadioButton[] { github, email }) {
			group.add(button);
			where.add(button);
			button.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {
					notice.setText(github.isSelected() ? GITHUB_NOTICE : EMAIL_NOTICE);
				}
			});
		}
		github.setName("github");
		email.setName("email");
		choices.add(where, BorderLayout.NORTH);
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.TRAILING));
		button(buttons, "accept", "I accept", new Runnable() {
			public void run() {
				accept();
			}
		});
		button(buttons, "descriptionOnly", "Description only", new Runnable() {
			public void run() {
				send(null);
			}
		});
		button(buttons, "cancel", "Cancel", new Runnable() {
			public void run() {
				done();
			}
		});
		choices.add(buttons, BorderLayout.SOUTH);
		bottom.add(choices, BorderLayout.SOUTH);
		add(bottom, BorderLayout.SOUTH);
	}

	private static void button(JPanel panel, String name, String text, final Runnable action) {
		JButton button = new JButton(text);
		button.setName(name);
		button.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				action.run();
			}
		});
		panel.add(button);
	}

	private void accept() {
		File zip = actions.chooseZip(this, "jmt-bug-" + new SimpleDateFormat("yyyyMMdd-HHmm").format(new Date()) + ".zip");
		if (zip == null) {
			return;
		}
		try {
			report.writeZip(zip, description.getText());
		} catch (Exception e) {
			e.printStackTrace();
			actions.tell(this, "The zip could not be saved:\n" + e.getMessage());
			return;
		}
		send(zip);
	}

	/** Opens the filled-in page or draft; @param zip the saved file to attach, or null for none */
	private void send(File zip) {
		boolean toGitHub = github.isSelected();
		String subject = report.clean(title.getText());
		String body = report.clean(description.getText());
		String attach = zip == null ? "" : "Saved " + zip.getAbsolutePath() + "\n"
				+ (toGitHub ? "Drag this file onto the page before you submit." : "Attach this file before you send.")
				+ "\n\n";
		String where = toGitHub ? ReportLinks.ISSUES : ReportLinks.ADDRESS;
		try {
			if (toGitHub) {
				actions.browse(ReportLinks.github(subject, body));
			} else {
				actions.mail(ReportLinks.mail(subject, body));
			}
			actions.tell(this, attach + (toGitHub ? "Your browser should open the new issue page."
					: "Your mail program should open a draft.") + "\nIf nothing opened, go to: " + where);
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

	static void show(Component parent, BugReport report) {
		Window owner = parent == null ? null
				: parent instanceof Window ? (Window) parent : SwingUtilities.getWindowAncestor(parent);
		final JDialog dialog = new JDialog(owner, "Report a bug", Dialog.ModalityType.APPLICATION_MODAL);
		dialog.setContentPane(new ReportDialog(new Runnable() {
			public void run() {
				dialog.dispose();
			}
		}, report, desktop()));
		dialog.pack();
		dialog.setLocationRelativeTo(owner);
		dialog.setVisible(true);
	}

	private static Actions desktop() {
		return new Actions() {
			public File chooseZip(Component parent, String suggestedName) {
				JFileChooser chooser = new JFileChooser();
				chooser.setSelectedFile(new File(System.getProperty("user.home"), suggestedName));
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
				Desktop.getDesktop().browse(link);
			}

			public void mail(URI link) throws Exception {
				Desktop.getDesktop().mail(link);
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
