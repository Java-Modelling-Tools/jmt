/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt.share;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.net.URI;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingWorker;

import jsimgraph.jsimgt.JsimgtException;
import jsimgraph.jsimgt.JsimgtParser;
import jsimgraph.jsimgt.TemplateSpec;

/** Shares a local .jsimgt template as a pull request, after logging in to GitHub with the device flow. */
public class ShareDialog extends JPanel {
	private static final long serialVersionUID = 1L;

	private final File dir;
	private final Http http;
	private final JTextField path = new JTextField();
	private final JTextArea info = new JTextArea(6, 40);
	private final JLabel status = new JLabel(" ");
	private final JButton submit = new JButton("Log in to GitHub and submit");
	private final JButton cancel = new JButton("Cancel");
	private final AtomicBoolean cancelled = new AtomicBoolean();
	private TemplateSpec.Meta meta;
	private File chosen;

	public ShareDialog(File dir, Http http) {
		this.dir = dir;
		this.http = http;
		setLayout(new BorderLayout(6, 6));
		JPanel top = new JPanel(new BorderLayout());
		top.add(new JLabel("Template file: "), BorderLayout.WEST);
		top.add(path, BorderLayout.CENTER);
		JButton browse = new JButton("Browse...");
		top.add(browse, BorderLayout.EAST);
		path.setEditable(false);
		info.setEditable(false);
		info.setLineWrap(true);
		info.setWrapStyleWord(true);
		info.setText("Choose a template to share. Its name, author, version and description come from the file itself.\n\n"
				+ "Sharing logs you in to GitHub in your browser (JMT never sees your password). GitHub grants JMT the "
				+ "\"public_repo\" permission, which JMT uses only to fork " + ShareConfig.OWNER + "/" + ShareConfig.REPO
				+ " and open one pull request. The login is forgotten when JMT exits. Maintainers review every submission.");
		JPanel south = new JPanel(new BorderLayout());
		JPanel buttons = new JPanel();
		buttons.add(submit);
		buttons.add(cancel);
		south.add(status, BorderLayout.NORTH);
		south.add(buttons, BorderLayout.SOUTH);
		add(top, BorderLayout.NORTH);
		add(new JScrollPane(info), BorderLayout.CENTER);
		add(south, BorderLayout.SOUTH);
		setPreferredSize(new Dimension(620, 340));
		submit.setEnabled(false);
		// closing the window (any way) abandons a running login/submission
		addHierarchyListener(new java.awt.event.HierarchyListener() {
			public void hierarchyChanged(java.awt.event.HierarchyEvent e) {
				if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED) != 0 && !isShowing()) {
					cancelled.set(true);
				}
			}
		});

		browse.addActionListener(new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				JFileChooser fc = new JFileChooser(ShareDialog.this.dir);
				if (fc.showOpenDialog(ShareDialog.this) == JFileChooser.APPROVE_OPTION) {
					choose(fc.getSelectedFile());
				}
			}
		});
		submit.addActionListener(new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				run();
			}
		});
		cancel.addActionListener(new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				cancelled.set(true);
				java.awt.Window w = javax.swing.SwingUtilities.getWindowAncestor(ShareDialog.this);
				if (w != null) {
					w.setVisible(false);
				}
			}
		});
	}

	/** Parses the file and checks what sharing needs; returns its metadata. */
	static TemplateSpec.Meta validate(File f) throws ShareException {
		Slug.fromFileName(f.getName());
		TemplateSpec.Meta m;
		try (InputStream in = new FileInputStream(f)) {
			m = JsimgtParser.parse(in).meta();
		} catch (JsimgtException e) {
			throw new ShareException(ShareException.Kind.INVALID, "Not a valid template: " + e.getMessage());
		} catch (java.io.IOException e) {
			throw new ShareException(ShareException.Kind.INVALID, "Cannot read the file");
		}
		if (m.name == null || m.name.isEmpty() || m.author == null || m.author.isEmpty() || m.version == null || m.version.isEmpty()) {
			throw new ShareException(ShareException.Kind.INVALID, "The template needs a name, an author and a version in its <meta>");
		}
		return m;
	}

	private void choose(File f) {
		try {
			meta = validate(f);
			chosen = f;
			path.setText(f.getAbsolutePath());
			info.setText("Name: " + meta.name + "\nAuthor: " + meta.author + "\nVersion: " + meta.version + "\nDate: " + meta.date
					+ "\n\n" + meta.description + "\n\nTo change these, edit the <meta> element of the file and choose it again.");
			submit.setEnabled(true);
			status.setText(" ");
		} catch (ShareException e) {
			meta = null;
			chosen = null;
			submit.setEnabled(false);
			status.setText(e.getMessage());
		}
	}

	private void run() {
		submit.setEnabled(false);
		cancelled.set(false);
		final File file = chosen;
		final TemplateSpec.Meta m = meta;
		new SwingWorker<String, String>() {
			protected String doInBackground() {
				String token = null;
				try {
					GitHubDeviceFlow flow = new GitHubDeviceFlow(http, ShareConfig.GITHUB_BASE, ShareConfig.CLIENT_ID, new GitHubDeviceFlow.Sleeper() {
						public void sleep(long ms) throws InterruptedException {
							Thread.sleep(ms);
						}
					});
					GitHubDeviceFlow.Code c = flow.start();
					publish("Enter code " + c.userCode + " at " + c.verificationUri + " (opening your browser)...");
					browse(c.verificationUri);
					token = flow.awaitToken(c, new java.util.function.BooleanSupplier() {
						public boolean getAsBoolean() {
							return cancelled.get();
						}
					});
					publish("Submitting...");
					GitHubApi api = new GitHubApi(http, ShareConfig.API_BASE, ShareConfig.OWNER, ShareConfig.REPO, token,
							new GitHubDeviceFlow.Sleeper() {
								public void sleep(long ms) throws InterruptedException {
									Thread.sleep(ms);
								}
							});
					String url = api.submit(file, Slug.fromFileName(file.getName()), m, new SimpleDateFormat("yyyyMMddHHmm").format(new Date()),
							new java.util.function.BooleanSupplier() {
								public boolean getAsBoolean() {
									return cancelled.get();
								}
							});
					return "Pull request opened: " + url;
				} catch (ShareException e) {
					return e.getMessage();
				} finally {
					token = null;
				}
			}

			protected void process(List<String> chunks) {
				status.setText(chunks.get(chunks.size() - 1));
			}

			protected void done() {
				try {
					status.setText(get());
				} catch (Exception e) {
					status.setText("Sharing failed");
				}
				submit.setEnabled(chosen != null);
			}
		}.execute();
	}

	private static void browse(String uri) {
		try {
			if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
				Desktop.getDesktop().browse(new URI(uri));
			}
		} catch (Exception e) {
			// the code and address are shown in the dialog anyway
		}
	}
}
