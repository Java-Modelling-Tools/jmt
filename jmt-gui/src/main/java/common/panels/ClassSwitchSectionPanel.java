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

package common.panels;

import jmt.framework.gui.components.Theme;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.util.Vector;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.UIManager;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.border.EtchedBorder;
import javax.swing.border.TitledBorder;
import javax.swing.table.TableCellEditor;

import jmt.framework.gui.wizard.WizardPanel;
import common.CommonConstants;
import common.definitions.ClassDefinition;
import common.definitions.StationDefinition;
import table.DisabledCellRenderer;
import table.ExactTable;
import table.ExactTableModel;

/**
 * Swing panel of the JMT wizard providing the class switch section view.
 */
/**
 * Swing panel of the JMT wizard providing the class switch section view.
 */
/**
 * Swing panel of the JMT wizard providing the class switch section view.
 */
/**
 * Swing panel of the JMT wizard providing the class switch section view.
 */
public class ClassSwitchSectionPanel extends WizardPanel implements CommonConstants {

	private static final long serialVersionUID = 1L;

	private static final String DESCRIPTION = HTML_START
			+ "The value (i, j) is the probability that a job of class i switches to "
			+ "class j. The values may be either probabilities or number of visits. "
			+ "If the sum of a row is not equal to one, the values will be normalized "
			+ "in order to sum to one."
			+ HTML_END;
	private static final String NORMALIZATION_WARNING = HTML_START
			+ "<font color=" + Theme.hex(Theme.blue()) + "> Warning: some rows do not sum to one. The values "
			+ "will be normalized.</font>"
			+ HTML_END;

	/** Used to display classes with icon */
	private JTable csTable;
	private StationDefinition stationData;
	private ClassDefinition classData;
	private Object stationKey;
	private JLabel descriptionLabel;
	private JLabel normalizationWarningLabel;
	private boolean warningRows[];

	public ClassSwitchSectionPanel(StationDefinition sd, ClassDefinition cd,
			Object stationKey) {
		setData(sd, cd, stationKey);
	}

	public void setData(StationDefinition sd, ClassDefinition cd,
			Object stationKey) {
		this.stationData = sd;
		this.classData = cd;
		this.stationKey = stationKey;
		if (descriptionLabel != null) {
			descriptionLabel.setVisible(classData.getClassKeys().size() != 0);
		}
		if (classData.getClassKeys().size() > 0) {
			csTable = new ClassSwitchTable();
			this.warningRows = new boolean[classData.getClassKeys().size()];
		} else {
			csTable = new JTable();
		}
		initComponents();
	}

	protected void initComponents() {
		removeAll();
		setLayout(new BorderLayout());

		WarningScrollTable wST = new WarningScrollTable(csTable, WARNING_CLASS);
		setBorder(new TitledBorder(new EtchedBorder(), "CS Strategies"));
		setMinimumSize(new Dimension((int)(180 * CommonConstants.widthScaling), (int)(100 * CommonConstants.heightScaling)));
		descriptionLabel = new JLabel(DESCRIPTION);
		normalizationWarningLabel = new JLabel(NORMALIZATION_WARNING);
		checkRowNotEqualToOne();
		add(wST, BorderLayout.CENTER);
		add(descriptionLabel, BorderLayout.SOUTH);
		JPanel msgPanel = new JPanel(new BorderLayout());
		msgPanel.add(normalizationWarningLabel, BorderLayout.SOUTH);
		add(msgPanel, BorderLayout.NORTH);
		if (descriptionLabel != null) {
			descriptionLabel.setVisible(classData.getClassKeys().size() != 0);
		}
	}

	/**
	 * called by the Wizard before when switching to another panel
	 */
	@Override
	public void lostFocus() {
		TableCellEditor editor = csTable.getCellEditor();
		if (editor != null) {
			editor.stopCellEditing();
		}
	}

	/**
	 * called by the Wizard when the panel becomes active
	 */
	@Override
	public void gotFocus() {
		if (descriptionLabel != null) {
			descriptionLabel.setVisible(classData.getClassKeys().size() != 0);
		}
	}

	/**
	 * @return the panel's name
	 */
	@Override
	public String getName() {
		return "Class Switch Matrix";
	}

	private void checkRowNotEqualToOne() {
		boolean noWarning = true;
		Vector<Object> classes = classData.getClassKeys();
		for (int i = 0; i < classes.size(); i++) {
			Object classInKey = classes.get(i);
			float row = 0;
			for (int j = 0; j < classes.size(); j++) {
				Object classOutKey = classes.get(j);
				row += stationData.getClassSwitchMatrix(stationKey, classInKey, classOutKey);
			}
			if (row != 1) {
				noWarning  = false;
				warningRows[i] = true;
				normalizationWarningLabel.setVisible(true);				
			} else {
				warningRows[i] = false;
			}
		}
		if (noWarning) {
			normalizationWarningLabel.setVisible(false);				
		}
	}

	private String getPercValueCell(int row, int col) {
		float sum = 0;
		Vector<Object> classes = classData.getClassKeys();
		for (int j = 0; j < classes.size(); j++) {
			sum += stationData.getClassSwitchMatrix(stationKey,
					classes.get(row), classes.get(j));
		}
		if (sum <= 0.0000001) {
			return "0%";
		}
		float res= stationData.getClassSwitchMatrix(stationKey,
				classes.get(row), classes.get(col)) / sum * 100;
		return Math.round(res) + "%";
	}

	protected class ClassSwitchTable extends ExactTable {

		private static final long serialVersionUID = 1L;

		private static final int DEFAULT_COLUMN_WIDTH = 110;

		public ClassSwitchTable() {
			super(new ClassSwitchTableModel());
			setRowSelectionAllowed(true);
			setColumnSelectionAllowed(true);
			setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
			setRowHeight(CommonConstants.ROW_HEIGHT);
			setDefaultRenderer(Object.class, new ClassSwitchTableRenderer());
			// the cell borders below already draw the lines, in the style of the headers
			setShowGrid(false);
			for (int i = 0; i < getColumnCount(); i++) {
				// width too: with auto-resize off only the width counts, and the columns came out uneven
				getColumnModel().getColumn(i).setWidth(DEFAULT_COLUMN_WIDTH);
				getColumnModel().getColumn(i).setPreferredWidth(DEFAULT_COLUMN_WIDTH);
			}
		}

	}

	protected class ClassSwitchTableRenderer extends DisabledCellRenderer {

		private static final long serialVersionUID = 1L;

		@Override
		public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected, boolean hasFocus, int row, int col) {
			if (table.isRowSelected(row)) {
				// centred like the other rows, so the values do not jump sideways when a row is selected
				setHorizontalAlignment(SwingConstants.CENTER);
				Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, col);
				((JLabel) c).setBorder(headerBorder(table, col));
				return c;
			} else {
				JLabel label = new JLabel((String) value, SwingConstants.CENTER);
				label.setBorder(headerBorder(table, col));
				if (warningRows[row]) {
					label.setForeground(Theme.blue());
				}
				return label;
			}
		}

	}

	/** @return a border of FlatLaf's header grey, on the right and at the bottom of the cell */
	private static javax.swing.border.Border headerBorder(JTable table, int col) {
		Color grey = UIManager.getColor("TableHeader.separatorColor");
		return BorderFactory.createMatteBorder(0, 0, 1, 1, grey != null ? grey : table.getGridColor());
	}

	protected class ClassSwitchTableModel extends ExactTableModel {

		private static final long serialVersionUID = 1L;

		public int[] columnSizes = new int[] { 70, 100 };

		public ClassSwitchTableModel() {
			prototype = "Class10000";
			rowHeaderPrototype = "Class10000";
		}

		public int getRowCount() {
			return classData.getClassKeys().size();
		}

		public int getColumnCount() {
			return classData.getClassKeys().size();
		}

		@Override
		protected Object getRowName(int rowIndex) {
			return classData.getClassName(classData.getClassKeys().get(rowIndex));
		}

		@Override
		public String getColumnName(int columnIndex) {
			return classData.getClassName(classData.getClassKeys().get(columnIndex));
		}

		@SuppressWarnings({ "unchecked", "rawtypes" })
		@Override
		public Class getColumnClass(int columnIndex) {
			if (columnIndex == -1) {
				return String.class;
			} else {
				return String.class;
			}
		}

		@Override
		public Object getPrototype(int i) {
			if (i == -1) {
				return rowHeaderPrototype;
			} else {
				return prototype;
			}
		}

		@Override
		public boolean isCellEditable(int rowIndex, int columnIndex) {
			Vector<Object> classes = classData.getClassKeys();
			Object rowClassKey = classes.get(rowIndex);
			Object columnClassKey = classes.get(columnIndex);
			int rowClassType = classData.getClassType(rowClassKey);
			int columnClassType = classData.getClassType(columnClassKey);
			return rowClassType == columnClassType;
		}

		@Override
		protected Object getValueAtImpl(int rowIndex, int columnIndex) {
			if (!isCellEditable(rowIndex, columnIndex))
				return null;
			Vector<Object> classes = classData.getClassKeys();
			if (csTable.isRowSelected(rowIndex)) {
				return stationData.getClassSwitchMatrix(stationKey,
						classes.get(rowIndex), classes.get(columnIndex));
			} else {
				return stationData.getClassSwitchMatrix(stationKey,
						classes.get(rowIndex), classes.get(columnIndex))
						+ " (" + getPercValueCell(rowIndex, columnIndex) + ")";
			}
		}

		@Override
		public void setValueAt(Object input, int rowIndex, int columnIndex) {
			float value;
			Vector<Object> classes = classData.getClassKeys();
			try {
				value = Float.parseFloat((String) input);
			} catch (Exception e) {
				value = 0;
			}
			stationData.setClassSwitchMatrix(stationKey,
					classes.get(rowIndex), classes.get(columnIndex), value);
			checkRowNotEqualToOne();
		}

	}

}
