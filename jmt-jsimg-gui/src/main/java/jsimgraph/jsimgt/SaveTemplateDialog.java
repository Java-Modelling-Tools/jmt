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
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntSupplier;

import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

import common.CommonConstants;
import common.distributions.Distribution;
import common.distributions.Exponential;
import jsimgraph.controller.Mediator;
import jsimgraph.definitions.JSimGraphModel;
import jsimgraph.jsimgt.TemplateSpec.BindDef;
import jsimgraph.jsimgt.TemplateSpec.GroupDef;
import jsimgraph.jsimgt.TemplateSpec.ParamDef;
import jsimgraph.jsimgt.TemplateSpec.Target;
import jsimgraph.jsimgt.share.Slug;

/** "Save current model as a template": details, which stations repeat, and which numbers are asked for. */
public class SaveTemplateDialog extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final String[] LETTERS = { "A", "B", "C", "D", "E", "F" };

	private final Mediator mediator;
	private final File folder;

	private final JTextField name = new JTextField(30), author = new JTextField(30), version = new JTextField("1.0", 30),
			description = new JTextField(30), file = new JTextField(30);
	private final DefaultTableModel stations = table(new String[] { "Station", "Group" }, 1);
	private final DefaultTableModel groups = table(new String[] { "Group", "Question", "Default", "Min", "Max" }, 1, 2, 3, 4);
	private final DefaultTableModel values = new DefaultTableModel(new Object[] { "Ask", "Value", "Question", "Default", "Min", "Max" }, 0) {
		private static final long serialVersionUID = 1L;

		@Override
		public boolean isCellEditable(int row, int column) {
			return column != 1 && column != 3;
		}

		@Override
		public Class<?> getColumnClass(int column) {
			return column == 0 ? Boolean.class : String.class;
		}
	};
	private final List<JTable> tables = new ArrayList<JTable>();
	/** What each row of the values table would be bound to. */
	private final List<BindDef> candidates = new ArrayList<BindDef>();

	public SaveTemplateDialog(Mediator mediator, File folder) {
		this.mediator = mediator;
		this.folder = folder;
		fillTables();
		initComponents();
	}

	/**
	 * Before the dialog opens: offers to save a model with unsaved changes.
	 * @param ask returns a {@link JOptionPane} YES, NO or CANCEL option
	 * @return false when the user cancelled, or chose to save and the model is still unsaved
	 */
	public static boolean saveModelFirst(Mediator mediator, IntSupplier ask, Runnable save) {
		if (!mediator.getModel().toBeSaved()) {
			return true;
		}
		int answer = ask.getAsInt();
		if (answer == JOptionPane.YES_OPTION) {
			save.run();
			return !mediator.getModel().toBeSaved();
		}
		return answer == JOptionPane.NO_OPTION;
	}

	private static DefaultTableModel table(String[] columns, final int... editable) {
		return new DefaultTableModel(columns, 0) {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isCellEditable(int row, int column) {
				for (int c : editable) {
					if (c == column) {
						return true;
					}
				}
				return false;
			}
		};
	}

	private void fillTables() {
		JSimGraphModel m = mediator.getModel();
		for (Object s : m.getStationKeys()) {
			String type = m.getStationType(s);
			if (!CommonConstants.STATION_TYPE_PLACE.equals(type) && !CommonConstants.STATION_TYPE_TRANSITION.equals(type)) {
				stations.addRow(new Object[] { m.getStationName(s), "" });
			}
		}
		for (String letter : LETTERS) {
			groups.addRow(new Object[] { letter, "Number of copies (group " + letter + ")", "1", "1", "16" });
		}
		for (Object s : m.getStationKeys()) {
			String station = m.getStationName(s), type = m.getStationType(s);
			Integer servers = m.getStationNumberOfServers(s);
			if (CommonConstants.STATION_TYPE_SERVER.equals(type) && servers != null && servers >= 1 && m.getServerTypes(s).size() <= 1) {
				candidate("Servers at " + station, servers, 64, Target.SERVERS, station, null);
			}
			if (CommonConstants.STATION_TYPE_SERVER.equals(type) || CommonConstants.STATION_TYPE_DELAY.equals(type)) {
				for (Object c : m.getClassKeys()) {
					Integer mean = wholeMean(m.getServiceTimeDistribution(s, c));
					if (mean != null) {
						candidate("Mean service time at " + station + " for " + m.getClassName(c), mean, 1000, Target.MEAN, station,
								m.getClassName(c));
					}
				}
			}
		}
		for (Object c : m.getClassKeys()) {
			String clazz = m.getClassName(c);
			if (m.getClassType(c) == CommonConstants.CLASS_TYPE_CLOSED) {
				Integer population = m.getClassPopulation(c);
				if (population != null && population >= 1) {
					candidate("Population of " + clazz, population, 1000, Target.POPULATION, null, clazz);
				}
			} else {
				Integer mean = wholeMean(m.getClassDistribution(c));
				if (mean != null) {
					candidate("Mean interarrival time of " + clazz, mean, 1000, Target.MEAN, null, clazz);
				}
			}
		}
	}

	private void candidate(String what, int current, int max, Target target, String station, String clazz) {
		candidates.add(new BindDef("p" + (candidates.size() + 1), target, station, clazz));
		values.addRow(new Object[] { Boolean.FALSE, what, what, Integer.toString(current), "1", Integer.toString(Math.max(max, current)) });
	}

	/** The mean of an exponential distribution when it is a whole number (parameters are integers), else null. */
	private static Integer wholeMean(Object distribution) {
		if (!(distribution instanceof Exponential)) {
			return null;
		}
		double mean = 1 / (Double) ((Distribution) distribution).getParameter(0).getValue();
		long whole = Math.round(mean);
		return whole >= 1 && whole <= Integer.MAX_VALUE && Math.abs(mean - whole) < 1e-9 ? (int) whole : null;
	}

	private void initComponents() {
		setLayout(new BorderLayout(5, 5));
		JPanel details = new JPanel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(3, 5, 3, 5);
		c.anchor = GridBagConstraints.WEST;
		String[] labels = { "Name:", "Author:", "Version:", "Description:", "File name:" };
		JTextField[] fields = { name, author, version, description, file };
		for (int i = 0; i < fields.length; i++) {
			c.gridy = i;
			c.gridx = 0;
			details.add(new JLabel(labels[i]), c);
			c.gridx = 1;
			details.add(fields[i], c);
		}
		name.addFocusListener(new FocusAdapter() {
			@Override
			public void focusLost(FocusEvent e) {
				if (file.getText().isEmpty()) {
					String slug = name.getText().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
					file.setText(slug.substring(0, Math.min(64, slug.length())));
				}
			}
		});

		JTable stationTable = editTable(stations);
		List<String> choices = new ArrayList<String>();
		choices.add("");
		for (String letter : LETTERS) {
			choices.add(letter);
		}
		stationTable.getColumnModel().getColumn(1).setCellEditor(new DefaultCellEditor(new JComboBox<String>(choices.toArray(new String[0]))));
		JPanel groupPane = new JPanel(new GridLayout(2, 1, 5, 5));
		groupPane.add(new JScrollPane(stationTable));
		groupPane.add(new JScrollPane(editTable(groups)));

		JPanel valuePane = new JPanel(new BorderLayout());
		valuePane.add(new JLabel("Tick what to ask for. Times must currently be whole numbers to be offered."), BorderLayout.NORTH);
		valuePane.add(new JScrollPane(editTable(values)), BorderLayout.CENTER);

		JTabbedPane tabs = new JTabbedPane();
		tabs.addTab("Details", details);
		tabs.addTab("Repeated stations", groupPane);
		tabs.addTab("Parameters", valuePane);
		add(tabs, BorderLayout.CENTER);

		JButton save = new JButton("Save"), cancel = new JButton("Cancel");
		save.addActionListener(e -> saveAndClose());
		cancel.addActionListener(e -> close());
		JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
		buttons.add(save);
		buttons.add(cancel);
		add(buttons, BorderLayout.SOUTH);
	}

	private JTable editTable(DefaultTableModel model) {
		JTable t = new JTable(model);
		t.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
		t.getTableHeader().setReorderingAllowed(false);
		tables.add(t);
		return t;
	}

	private void saveAndClose() {
		File target = target();
		boolean overwrite = false;
		if (Slug.valid(file.getText()) && target.exists()) {
			if (JOptionPane.showConfirmDialog(this, target.getName() + " already exists. Replace it?", "Save template",
					JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) {
				return;
			}
			overwrite = true;
		}
		try {
			JOptionPane.showMessageDialog(this, "Saved " + save(overwrite).getName());
			close();
		} catch (JsimgtException e) {
			JOptionPane.showMessageDialog(this, e.getMessage(), "Cannot save the template", JOptionPane.ERROR_MESSAGE);
		}
	}

	private void close() {
		java.awt.Window w = SwingUtilities.getWindowAncestor(this);
		if (w != null) {
			w.setVisible(false);
		}
	}

	private File target() {
		return new File(folder, file.getText() + ".jsimgt");
	}

	void setDetails(String templateName, String templateAuthor, String fileName) {
		name.setText(templateName);
		author.setText(templateAuthor);
		file.setText(fileName);
	}

	void setGroup(String station, String letter) {
		for (int i = 0; i < stations.getRowCount(); i++) {
			if (stations.getValueAt(i, 0).equals(station)) {
				stations.setValueAt(letter, i, 1);
				return;
			}
		}
		throw new IllegalArgumentException(station);
	}

	void askFor(String what) {
		for (int i = 0; i < values.getRowCount(); i++) {
			if (values.getValueAt(i, 1).equals(what)) {
				values.setValueAt(Boolean.TRUE, i, 0);
				return;
			}
		}
		throw new IllegalArgumentException(what);
	}

	byte[] buildBytes() throws JsimgtException {
		for (JTable t : tables) {
			if (t.isEditing()) {
				t.getCellEditor().stopCellEditing();
			}
		}
		if (mediator.getModel().getStationKeys().isEmpty()) {
			throw new JsimgtException("The model is empty");
		}
		require(name, "name");
		require(author, "author");
		require(version, "version");
		mediator.updateStationPositions(); // JMT only copies them from the canvas when the model is saved

		Map<String, List<String>> members = new LinkedHashMap<String, List<String>>();
		for (int i = 0; i < stations.getRowCount(); i++) {
			String letter = (String) stations.getValueAt(i, 1);
			if (!letter.isEmpty()) {
				if (!members.containsKey(letter)) {
					members.put(letter, new ArrayList<String>());
				}
				members.get(letter).add((String) stations.getValueAt(i, 0));
			}
		}
		List<ParamDef> params = new ArrayList<ParamDef>();
		List<GroupDef> groupDefs = new ArrayList<GroupDef>();
		for (int i = 0; i < groups.getRowCount(); i++) {
			String letter = (String) groups.getValueAt(i, 0);
			if (members.containsKey(letter)) {
				params.add(param("n_" + letter, (String) groups.getValueAt(i, 1), (String) groups.getValueAt(i, 2),
						(String) groups.getValueAt(i, 3), (String) groups.getValueAt(i, 4)));
				groupDefs.add(new GroupDef(letter, "${n_" + letter + "}", members.get(letter)));
			}
		}
		List<BindDef> binds = new ArrayList<BindDef>();
		for (int i = 0; i < values.getRowCount(); i++) {
			if (Boolean.TRUE.equals(values.getValueAt(i, 0))) {
				BindDef b = candidates.get(i);
				params.add(param(b.param, (String) values.getValueAt(i, 2), (String) values.getValueAt(i, 3),
						(String) values.getValueAt(i, 4), (String) values.getValueAt(i, 5)));
				binds.add(b);
			}
		}
		TemplateSpec.Meta meta = new TemplateSpec.Meta(name.getText().trim(), author.getText().trim(), version.getText().trim(),
				new SimpleDateFormat("yyyy-MM-dd").format(new Date()), description.getText().trim(), "");
		return TemplateWriter.write(meta, params, groupDefs, binds, mediator.getModel());
	}

	private static void require(JTextField field, String what) throws JsimgtException {
		if (field.getText().trim().isEmpty()) {
			throw new JsimgtException("Please fill in the " + what);
		}
	}

	private static ParamDef param(String id, String label, String def, String min, String max) throws JsimgtException {
		try {
			int d = Integer.parseInt(def.trim()), lo = Integer.parseInt(min.trim()), hi = Integer.parseInt(max.trim());
			if (lo < 1 || d < lo || d > hi) {
				throw new JsimgtException("'" + label + "': needs 1 <= min <= default <= max");
			}
			return new ParamDef(id, label.trim(), TemplateSpec.Type.INT, Integer.toString(d), lo, hi, false, null, null);
		} catch (NumberFormatException e) {
			throw new JsimgtException("'" + label + "': default, min and max must be whole numbers");
		}
	}

	/** Writes the template; nothing is written when it cannot be instantiated again. */
	File save(boolean overwrite) throws JsimgtException {
		if (!Slug.valid(file.getText())) {
			throw new JsimgtException("The file name must be lower-case letters, digits and '-'");
		}
		File target = target();
		if (target.exists() && !overwrite) {
			throw new JsimgtException(target.getName() + " already exists");
		}
		byte[] bytes = buildBytes();
		try {
			Files.createDirectories(folder.toPath());
			File temp = File.createTempFile("save", ".tmp", folder);
			try {
				Files.write(temp.toPath(), bytes);
				Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
			} finally {
				temp.delete();
			}
		} catch (IOException e) {
			throw new JsimgtException("Cannot write " + target.getName() + ": " + e.getMessage(), e);
		}
		return target;
	}
}
