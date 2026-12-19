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
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.AbstractTableModel;

/** Lists the community templates and installs/updates the selected one. */
public class CommunityDialog extends JPanel {
	private static final long serialVersionUID = 1L;
	private static final String[] COLS = { "Name", "Author", "Version", "Description", "Status" };

	public static final class Row {
		public final TemplateIndex.Entry entry;
		public final CommunityClient.Status status;

		Row(TemplateIndex.Entry entry, CommunityClient.Status status) {
			this.entry = entry;
			this.status = status;
		}
	}

	private final File dir;
	private final CommunityClient client;
	private List<Row> rows = new ArrayList<Row>();
	private String lastError;
	private final JLabel message = new JLabel(" ");
	private final JButton install = new JButton("Install / Update");
	private final JButton refresh = new JButton("Refresh");
	private final AbstractTableModel model = new AbstractTableModel() {
		private static final long serialVersionUID = 1L;

		public int getRowCount() {
			return rows.size();
		}

		public int getColumnCount() {
			return COLS.length;
		}

		public String getColumnName(int c) {
			return COLS[c];
		}

		public Object getValueAt(int r, int c) {
			Row x = rows.get(r);
			switch (c) {
				case 0: return x.entry.name;
				case 1: return x.entry.author;
				case 2: return x.entry.version;
				case 3: return x.entry.description;
				default: return x.status == CommunityClient.Status.NEW ? "New"
						: x.status == CommunityClient.Status.UPDATE ? "Update available" : "Installed";
			}
		}
	};
	private final JTable table = new JTable(model);

	public CommunityDialog(File dir, CommunityClient client) {
		this.dir = dir;
		this.client = client;
		setLayout(new BorderLayout());
		add(new JScrollPane(table), BorderLayout.CENTER);
		JPanel south = new JPanel(new BorderLayout());
		JPanel buttons = new JPanel();
		buttons.add(refresh);
		buttons.add(install);
		south.add(message, BorderLayout.NORTH);
		south.add(buttons, BorderLayout.SOUTH);
		add(south, BorderLayout.SOUTH);
		setPreferredSize(new Dimension(800, 400));
		refresh.addActionListener(new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				refresh();
			}
		});
		install.addActionListener(new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				int i = table.getSelectedRow();
				if (i >= 0) {
					installAsync(rows.get(i));
				}
			}
		});
	}

	public String lastError() {
		return lastError;
	}

	/** Synchronous load, for tests; the UI uses {@link #refresh()}. */
	List<Row> loadForTest() {
		load();
		return rows;
	}

	void installForTest(Row r) throws ShareException {
		client.install(r.entry, dir);
	}

	private void load() {
		List<Row> next = new ArrayList<Row>();
		try {
			for (TemplateIndex.Entry e : client.fetchIndex()) {
				next.add(new Row(e, CommunityClient.status(e, dir)));
			}
			lastError = null;
		} catch (ShareException e) {
			lastError = e.getMessage();
		}
		rows = next;
	}

	public void refresh() {
		message.setText("Loading...");
		new SwingWorker<Void, Void>() {
			protected Void doInBackground() {
				load();
				return null;
			}

			protected void done() {
				model.fireTableDataChanged();
				message.setText(lastError != null ? lastError : rows.size() + " community templates");
			}
		}.execute();
	}

	private void installAsync(final Row r) {
		install.setEnabled(false);
		message.setText("Installing " + r.entry.name + "...");
		new SwingWorker<String, Void>() {
			protected String doInBackground() {
				try {
					client.install(r.entry, dir);
					return null;
				} catch (ShareException e) {
					return e.getMessage();
				}
			}

			protected void done() {
				install.setEnabled(true);
				String err = null;
				try {
					err = get();
				} catch (Exception e) {
					err = "Installation failed";
				}
				if (err == null) {
					refresh();
				} else {
					message.setText(err);
				}
			}
		}.execute();
	}
}
