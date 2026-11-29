/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.io.File;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.border.EtchedBorder;
import javax.swing.border.TitledBorder;

import jmt.framework.gui.components.Theme;
import jmt.framework.gui.wizard.WizardPanel;
import jsimgraph.controller.Mediator;
import jsimgraph.definitions.JSimGraphModel;
import jsimgraph.jsimgt.ExpandedGraph.GNode;
import jsimgraph.jsimgt.TemplateSpec.EditDef;

/**
 * Dialog shown for a .jsimgt template: parameter form (rebuilt when a count changes), one Edit button per group and
 * Insert. Errors in the file or in the values are shown in a label and never thrown to the event thread.
 */
public class JsimgtWizardPanel extends WizardPanel {

	private static final long serialVersionUID = 1L;

	private final Mediator mediator;
	private final TemplateSpec spec;
	private final ModelBuilder builder;
	private final Map<String, String> values = new HashMap<String, String>();
	private final Map<String, JComponent> inputs = new LinkedHashMap<String, JComponent>();
	private final JPanel form = new JPanel(new GridBagLayout());
	private final JPanel editPane = new JPanel(new FlowLayout(FlowLayout.LEFT));
	private final JLabel message = new JLabel(" ");
	private final Map<String, JButton> editButtons = new LinkedHashMap<String, JButton>();

	public JsimgtWizardPanel(Mediator mediator, TemplateSpec spec) {
		this.mediator = mediator;
		this.spec = spec;
		this.builder = new ModelBuilder(mediator, spec);
		initComponents();
	}

	ModelBuilder builder() {
		return builder;
	}

	@Override
	public void addNotify() {
		super.addNotify();
		java.awt.Window w = SwingUtilities.getWindowAncestor(this);
		if (w != null && !hooked) {
			hooked = true;
			// the window's X button closes without going through our Close button
			w.addWindowListener(new java.awt.event.WindowAdapter() {
				public void windowClosed(java.awt.event.WindowEvent e) {
					builder.discardUnused();
				}

				public void windowClosing(java.awt.event.WindowEvent e) {
					builder.discardUnused();
				}
			});
		}
	}

	private boolean hooked;

	private void initComponents() {
		setLayout(new BorderLayout(5, 5));
		JLabel desc = new JLabel("<html>" + escape(spec.meta().description) + "</html>");
		form.setBorder(new TitledBorder(new EtchedBorder(), "Structure"));
		editPane.setBorder(new TitledBorder(new EtchedBorder(), "Parameters"));
		if (!spec.editors().isEmpty()) {
			editPane.add(new JLabel("<html>To parameterize this model define first the <b>user CLASSES</b>, then use the <b>\"Edit\" buttons</b>.</html>"));
			for (final EditDef e : spec.editors()) {
				JButton b = new JButton(e.label);
				b.addActionListener(new ActionListener() {
					public void actionPerformed(ActionEvent ev) {
						mediator.startEditingAtAbstractCell(builder.prototype(e.target));
					}
				});
				editButtons.put(e.target, b);
				editPane.add(b);
			}
		}
		JPanel center = new JPanel(new BorderLayout(5, 5));
		center.add(form, BorderLayout.NORTH);
		if (spec.embedded() == null) { // version 2 stations are edited on the canvas afterwards, as usual
			center.add(editPane, BorderLayout.CENTER);
		}

		JButton insert = new JButton("Insert"), close = new JButton("Close");
		insert.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				insert();
			}
		});
		close.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				builder.discardUnused();
				closeDialog();
			}
		});
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		buttons.add(insert);
		buttons.add(close);
		JPanel south = new JPanel(new BorderLayout());
		south.add(message, BorderLayout.NORTH);
		south.add(buttons, BorderLayout.SOUTH);

		add(desc, BorderLayout.NORTH);
		add(center, BorderLayout.CENTER);
		add(south, BorderLayout.SOUTH);
		refresh();
	}

	private static String escape(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;");
	}

	private void readInputs() {
		for (Map.Entry<String, JComponent> e : inputs.entrySet()) {
			JComponent c = e.getValue();
			values.put(e.getKey(), c instanceof JComboBox ? String.valueOf(((JComboBox<?>) c).getSelectedItem()) : ((JTextField) c).getText());
		}
	}

	/** Re-reads the inputs, rebuilds the form from the current counts and updates the Edit buttons. */
	private void refresh() {
		readInputs();
		try {
			List<Expander.Field> fields = Expander.fields(spec, values);
			if (!sameKeys(fields)) {
				rebuild(fields);
			}
			ExpandedGraph g = Expander.expand(spec, values);
			for (Map.Entry<String, JButton> e : editButtons.entrySet()) {
				boolean any = false;
				for (GNode n : g.nodes()) {
					any |= n.group.equals(e.getKey());
				}
				e.getValue().setVisible(any);
			}
			message.setText(" ");
		} catch (JsimgtException ex) {
			message.setText("<html><font color=" + String.format("#%06X", Theme.red().getRGB() & 0xFFFFFF) + ">" + escape(ex.getMessage()) + "</font></html>");
		}
	}

	private boolean sameKeys(List<Expander.Field> fields) {
		if (fields.size() != inputs.size()) {
			return false;
		}
		int i = 0;
		for (String k : inputs.keySet()) {
			if (!k.equals(fields.get(i++).key)) {
				return false;
			}
		}
		return true;
	}

	private void rebuild(List<Expander.Field> fields) {
		form.removeAll();
		inputs.clear();
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(2, 4, 2, 4);
		c.anchor = GridBagConstraints.WEST;
		int row = 0;
		for (final Expander.Field f : fields) {
			c.gridy = row++;
			c.gridx = 0;
			form.add(new JLabel(f.label + ":"), c);
			c.gridx = 1;
			JComponent in;
			String current = values.containsKey(f.key) ? values.get(f.key) : f.def;
			if (f.options != null) {
				JComboBox<String> box = new JComboBox<String>(f.options.toArray(new String[0]));
				box.setSelectedItem(current);
				box.addActionListener(new ActionListener() {
					public void actionPerformed(ActionEvent e) {
						refresh();
					}
				});
				in = box;
			} else {
				final JTextField t = new JTextField(current, 8);
				ActionListener l = new ActionListener() {
					public void actionPerformed(ActionEvent e) {
						refresh();
					}
				};
				t.addActionListener(l);
				t.addFocusListener(new FocusAdapter() {
					public void focusLost(FocusEvent e) {
						refresh();
					}
				});
				in = t;
			}
			inputs.put(f.key, in);
			form.add(in, c);
		}
		form.revalidate();
		form.repaint();
	}

	private void insert() {
		readInputs();
		try {
			if (spec.embedded() != null) {
				if (insertEmbedded(this::chooseLogFolder, this::confirmReplace)) {
					closeDialog();
				}
				return;
			}
			ExpandedGraph g = Expander.expand(spec, values);
			builder.build(g, Layout.compute(g));
			closeDialog();
		} catch (JsimgtException ex) {
			message.setText("<html><font color=" + String.format("#%06X", Theme.red().getRGB() & 0xFFFFFF) + ">" + escape(ex.getMessage()) + "</font></html>");
		}
	}

	void setValue(String key, String value) {
		((JTextField) inputs.get(key)).setText(value);
	}

	/**
	 * Creates the model of a version-2 template on the canvas. Everything that can fail or be cancelled happens before
	 * the current model is touched.
	 * @return false when the user cancelled
	 */
	boolean insertEmbedded(Supplier<File> logFolder, BooleanSupplier replace) throws JsimgtException {
		readInputs();
		ModelTemplate.instantiate(spec, values, new JSimGraphModel(null));
		File logs = null;
		if (ModelTemplate.hasLogger(spec)) {
			logs = logFolder.get();
			if (logs == null) {
				return false;
			}
			if (!logs.isDirectory()) {
				throw new JsimgtException(logs + " is not a folder");
			}
		}
		if (!isEmpty()) {
			if (!replace.getAsBoolean()) {
				return false;
			}
			mediator.newModel(); // asks to save, and may be cancelled
			if (!isEmpty()) {
				return false;
			}
		}
		ModelTemplate.instantiate(spec, values, mediator.getModel());
		if (logs != null) {
			mediator.getModel().setLoggingGlbParameter("path", logs.getAbsolutePath());
		}
		mediator.populateGraph();
		return true;
	}

	private boolean isEmpty() {
		return mediator.getModel().getStationKeys().isEmpty() && mediator.getModel().getClassKeys().isEmpty();
	}

	private File chooseLogFolder() {
		JFileChooser chooser = new JFileChooser(mediator.getModel().getLoggingGlbParameter("path"));
		chooser.setDialogTitle("Choose the folder for this model's log files");
		chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
		return chooser.showDialog(this, "Use folder") == JFileChooser.APPROVE_OPTION ? chooser.getSelectedFile() : null;
	}

	private boolean confirmReplace() {
		return JOptionPane.showConfirmDialog(this, "This template creates a new model, replacing the current one. Continue?",
				spec.meta().name, JOptionPane.OK_CANCEL_OPTION) == JOptionPane.OK_OPTION;
	}

	private void closeDialog() {
		java.awt.Window w = SwingUtilities.getWindowAncestor(this);
		if (w != null) {
			w.setVisible(false);
		}
	}

	@Override
	public String getName() {
		return spec.meta().name;
	}
}
