/**
 * Copyright (C) 2016, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano

 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.

 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.

 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA
 */

package jsimgraph.panels;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.BasicFileAttributeView;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import javax.swing.event.TableModelEvent;
import javax.swing.table.AbstractTableModel;

import jmt.framework.gui.wizard.WizardPanel;
import common.CommonConstants;
import common.Defaults;
import common.panels.CustomizableDialogFactory;
import common.xml.TemplateFileOperation;
import jsimgraph.controller.Mediator;
import jsimgraph.jsimgt.JsimgtException;
import jsimgraph.jsimgt.JsimgtParser;
import jsimgraph.jsimgt.JsimgtWizardPanel;
import jsimgraph.jsimgt.SaveTemplateDialog;
import jsimgraph.jsimgt.TemplateSpec;
import jsimgraph.jsimgt.share.CommunityClient;
import jsimgraph.jsimgt.share.CommunityDialog;
import jsimgraph.jsimgt.share.Http;
import jsimgraph.jsimgt.share.ShareConfig;
import jsimgraph.jsimgt.share.ShareDialog;
import jsimgraph.jsimgt.share.ShareException;
import javax.swing.SwingWorker;
import jsimgraph.template.TemplateConstants;
import jsimgraph.template.TemplateData;

/**
 * @author S Jiang
 * 
 */
public class TemplatePanel extends WizardPanel implements TemplateConstants {

	private static final long serialVersionUID = 1L;

	private Mediator mediator;
	private CustomizableDialogFactory customizableDialogFactory;
	private TemplateData[] templates;
	private TemplateTable templateTable;
	private JScrollPane tempPane;
	private TemplatePanel parent;
	private JButton remove;
	private JButton update;

	public TemplatePanel(Mediator mediator) {
		this.mediator = mediator;
		customizableDialogFactory = new CustomizableDialogFactory(mediator.getMainWindow());
		parent = this;
		initComponents();
	}

	private static CommunityClient newClient() {
		return new CommunityClient(new Http(false), ShareConfig.INDEX_URL, ShareConfig.TEMPLATES_URL);
	}

	public void updateTemplates() {
		TemplateFileOperation.installBundledTemplates(TEMPLATE_FOLDER);
		templates = TemplateFileOperation.readTemplates(TEMPLATE_FOLDER);
		templateTable.tableChanged(new TableModelEvent(templateTable.getModel()));
	}

	public void initComponents() {
		TemplateFileOperation.installBundledTemplates(TEMPLATE_FOLDER);
		templates = TemplateFileOperation.readTemplates(TEMPLATE_FOLDER);
		templateTable = new TemplateTable();

		this.setLayout(new BorderLayout());

		JButton add = new JButton("Community...");
		JButton share = new JButton("Share...");
		JButton saveModel = new JButton("Save current model...");
		remove = new JButton("Remove");
		remove.setEnabled(false);
		update = new JButton("Update");
		update.setEnabled(false);
		JButton create = new JButton("Instantiate");
		JButton close = new JButton("Close");

		share.setPreferredSize(new Dimension((int)(160 * CommonConstants.widthScaling), (int)(25 * CommonConstants.heightScaling)));
		add.setPreferredSize(new Dimension((int)(160 * CommonConstants.widthScaling), (int)(25 * CommonConstants.heightScaling)));
		remove.setPreferredSize(new Dimension((int)(160 * CommonConstants.widthScaling), (int)(25 * CommonConstants.heightScaling)));
		update.setPreferredSize(new Dimension((int)(160 * CommonConstants.widthScaling), (int)(25 * CommonConstants.heightScaling)));
		create.setPreferredSize(new Dimension((int)(120 * CommonConstants.widthScaling), (int)(25 * CommonConstants.heightScaling)));
		close.setPreferredSize(new Dimension((int)(120 * CommonConstants.widthScaling), (int)(25 * CommonConstants.heightScaling)));

		// adding a new template from website
		add.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				CommunityDialog d = new CommunityDialog(new File(TEMPLATE_FOLDER), newClient());
				d.refresh();
				customizableDialogFactory.getDialog(850, 480, d, "Community templates");
				updateTemplates();
			}
		});

		share.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				ShareDialog d = new ShareDialog(new File(TEMPLATE_FOLDER), new Http(false));
				int row = templateTable.getSelectedRow();
				if (row >= 0) {
					d.select(templates[row].getFile());
				}
				customizableDialogFactory.getDialog(640, 420, d, "Share a template");
			}
		});

		saveModel.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				if (!SaveTemplateDialog.saveModelFirst(mediator, () -> JOptionPane.showConfirmDialog(parent,
						"The model has unsaved changes. Save it before making a template?", "Save current model",
						JOptionPane.YES_NO_CANCEL_OPTION), mediator::saveModel)) {
					return;
				}
				customizableDialogFactory.getDialog(700, 460, new SaveTemplateDialog(mediator, new File(TEMPLATE_FOLDER)),
						"Save current model as a template");
				updateTemplates();
			}
		});

		// remove an existing template
		remove.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent arg0) {
				for (int i : templateTable.getSelectedRows()) {
					templates[i].getFile().delete();
				}
				updateTemplates();
			}
		});

		update.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent arg0) {
				final List<String> slugs = new ArrayList<String>();
				for (int i : templateTable.getSelectedRows()) {
					String n = templates[i].getFile().getName();
					slugs.add(n.substring(0, n.length() - ".jsimgt".length()));
				}
				if (slugs.isEmpty()) {
					return;
				}
				new SwingWorker<String, Void>() {
					protected String doInBackground() {
						try {
							int n = newClient().updateInstalled(slugs, new File(TEMPLATE_FOLDER));
							return n == 0 ? "The selected templates are up to date." : n + " template(s) updated.";
						} catch (ShareException e) {
							return e.getMessage();
						}
					}

					protected void done() {
						try {
							JOptionPane.showMessageDialog(parent, get());
						} catch (Exception e) {
							JOptionPane.showMessageDialog(parent, "Update failed");
						}
						updateTemplates();
					}
				}.execute();
			}
		});

		// invoke the selected template
		create.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent arg0) {
				openTemplate();
			}
		});

		close.addActionListener(new ActionListener() {
			@Override
			public void actionPerformed(ActionEvent arg0) {
				SwingUtilities.getWindowAncestor(parent).setVisible(false);
			}
		});

		templateTable.addMouseListener(new MouseAdapter() {
			public void mouseClicked(MouseEvent e) {
				if (e.getClickCount() == 2) {
					openTemplate();
				}
			}
		});

		ListSelectionModel selectionModel = templateTable.getSelectionModel();
		selectionModel.addListSelectionListener(new ListSelectionListener() {
			@Override
			public void valueChanged(ListSelectionEvent e) {
				if (e.getValueIsAdjusting()) {
					return;
				}
				if (templateTable.getSelectedRowCount() > 0) {
					remove.setEnabled(true);
					update.setEnabled(true);
				} else {
					remove.setEnabled(false);
					update.setEnabled(false);
				}
			}
		});

		JPanel buttonPanel = new JPanel();
		buttonPanel.add(add);
		buttonPanel.add(share);
		buttonPanel.add(remove);
		buttonPanel.add(update);

		JPanel bottomPanel = new JPanel();
		bottomPanel.add(create);
		bottomPanel.add(saveModel);
		bottomPanel.add(close);

		this.add(buttonPanel, BorderLayout.NORTH);
		tempPane = new JScrollPane();
		tempPane.getViewport().add(templateTable);
		this.add(tempPane, BorderLayout.CENTER);
		this.add(bottomPanel, BorderLayout.SOUTH);
	}

	public void openTemplate() {
		if (Defaults.getAsBoolean("showTemplateDialog")) {
			JOptionPane.showMessageDialog(parent, "Each template has some default values for the parameters. "
						+ "Once instantiated you may change them according to your needs.");
			Defaults.set("showTemplateDialog", "false");
			Defaults.save();
		}

		int selectedRow = templateTable.getSelectedRow();
		if (selectedRow != -1 && templateTable.getRowCount() != 0) {
			// close the template panel dialog
			SwingUtilities.getWindowAncestor(parent).setVisible(false);
			try {
				java.io.InputStream in = new java.io.FileInputStream(templates[selectedRow].getFile());
				TemplateSpec spec;
				try {
					spec = JsimgtParser.parse(in);
				} finally {
					in.close();
				}
				customizableDialogFactory.getDialog((int) (560 * CommonConstants.widthScaling), (int) (420 * CommonConstants.heightScaling),
						new JsimgtWizardPanel(mediator, spec), spec.meta().name);
			} catch (JsimgtException e) {
				JOptionPane.showMessageDialog(mediator.getMainWindow(), e.getMessage(), "Cannot open template", JOptionPane.ERROR_MESSAGE);
			} catch (Exception e) {
				e.printStackTrace();
			}
		}
	}

	public TemplateData[] getTemplates() {
		return this.templates;
	}

	// table shows the local template list
	protected class TemplateTable extends JTable {

		private static final long serialVersionUID = 1L;

		public TemplateTable() {
			setModel(new TemplateTableModel());
			sizeColumns();
			setRowHeight(CELL_HEIGHT);
			getTableHeader().setReorderingAllowed(false);
		}

		private void sizeColumns() {
			for (int i = 0; i < getColumnCount(); i++) {
				getColumnModel().getColumn(i).setPreferredWidth(((TemplateTableModel) getModel()).columnSizes[i]);
			}
		}

		@Override
		public String getToolTipText(MouseEvent e) {
			String tip = null;
			Point p = e.getPoint();
			int rowIndex = rowAtPoint(p);
			if (rowIndex < 0) { // pointer below the rows, or the list is empty
				return null;
			}
			try {
				tip = templates[rowIndex].getToolTip();
			} catch (Exception e1) {
				e1.printStackTrace();
			}
			return tip;
		}

	}

	protected class TemplateTableModel extends AbstractTableModel {

		private static final long serialVersionUID = 1L;

		private String[] columnNames = { "Template", "Version", "Description", "Last Downloaded" };
		public int[] columnSizes = new int[] { 140, 80, 320, 160 };

		@Override
		public String getColumnName(int columnIndex) {
			return columnNames[columnIndex];
		}

		@Override
		public int getColumnCount() {
			return columnNames.length;
		}

		@Override
		public int getRowCount() {
			return templates.length;
		}

		@Override
		public Object getValueAt(int rowIndex, int columnIndex) {
			if (columnIndex == 0) {
				return templates[rowIndex].getName();
			} else if (columnIndex == 1) {
				return templates[rowIndex].getVersion();
			} else if (columnIndex == 2) {
				return templates[rowIndex].getShortDescription();
			} else if (columnIndex == 3) {
				Path temPath = Paths.get(templates[rowIndex].getFile().getAbsolutePath());
				try {
					BasicFileAttributes view = Files.getFileAttributeView(temPath, BasicFileAttributeView.class).readAttributes();
					FileTime modifiedTime = view.lastModifiedTime();
					DateFormat df = new SimpleDateFormat("HH:mm:ss dd/MM/yyyy");
					String cTime = df.format(modifiedTime.toMillis());
					return cTime;
				} catch (IOException e) {
					return "--";
				}
			} else {
				return null;
			}
		}

	}

	@Override
	public String getName() {
		return "Template";
	}

}
