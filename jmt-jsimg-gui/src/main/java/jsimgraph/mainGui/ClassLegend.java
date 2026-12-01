package jsimgraph.mainGui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import jsimgraph.definitions.JmodelClassDefinition;
import jmt.framework.gui.components.Theme;
import jsimgraph.controller.ClassHighlight;

/**
 * The job classes of the model, top-right of the canvas. Ticking classes highlights the paths
 * they can follow and fades the stations where they cannot be served.
 */
public class ClassLegend extends JPanel {

	private static final long serialVersionUID = 1L;
	static final int MAX_HEIGHT = 180;

	private final Supplier<? extends JmodelClassDefinition> classes;
	private final ClassHighlight highlight;
	private final Runnable repaint;
	private final JPanel rows = new JPanel();
	private final List<JCheckBox> boxes = new ArrayList<JCheckBox>();
	private final List<Object> keys = new ArrayList<Object>();
	private List<Object> shown = new ArrayList<Object>();

	public ClassLegend(Supplier<? extends JmodelClassDefinition> classes, ClassHighlight highlight, Runnable repaint) {
		super(new BorderLayout());
		this.classes = classes;
		this.highlight = highlight;
		this.repaint = repaint;
		boolean dark = Theme.isDark();
		setOpaque(true);
		setBackground(new Color(dark ? 0x2B2D30 : 0xF5F5F5));
		setBorder(BorderFactory.createLineBorder(new Color(dark ? 0x6E6E6E : 0x969696)));
		rows.setLayout(new BoxLayout(rows, BoxLayout.Y_AXIS));
		rows.setOpaque(false);
		JScrollPane scroll = new JScrollPane(rows);
		scroll.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
		scroll.setOpaque(false);
		scroll.getViewport().setOpaque(false);
		add(scroll, BorderLayout.CENTER);
		refresh();
	}

	List<JCheckBox> boxes() {
		return boxes;
	}

	@Override
	public Dimension getPreferredSize() {
		Dimension size = super.getPreferredSize();
		return new Dimension(size.width + 20, Math.min(size.height, MAX_HEIGHT));
	}

	/** Rebuilds the rows when the classes changed; ticks of classes that still exist are kept. */
	public void refresh() {
		highlight.recompute();
		List<Object> now = new ArrayList<Object>(classes.get().getClassKeys());
		List<Object> signature = new ArrayList<Object>();
		for (Object key : now) {
			signature.add(Arrays.asList(key, classes.get().getClassName(key), classes.get().getClassColor(key)));
		}
		if (!Objects.equals(signature, shown)) {
			shown = signature;
			rebuild(now);
		}
		for (int i = 0; i < boxes.size(); i++) {
			boxes.get(i).setSelected(highlight.getSelected().contains(keys.get(i)));
		}
		setVisible(!now.isEmpty());
		revalidate();
		repaint();
	}

	private void rebuild(List<Object> now) {
		rows.removeAll();
		boxes.clear();
		keys.clear();
		for (final Object key : now) {
			JCheckBox box = new JCheckBox(classes.get().getClassName(key));
			box.setOpaque(false);
			box.setToolTipText(classes.get().getClassName(key));
			box.addActionListener(e -> {
				List<Object> ticked = new ArrayList<Object>();
				for (int i = 0; i < boxes.size(); i++) {
					if (boxes.get(i).isSelected()) {
						ticked.add(keys.get(i));
					}
				}
				highlight.setSelected(ticked);
				repaint.run();
			});
			JPanel row = new JPanel();
			row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
			row.setOpaque(false);
			row.setAlignmentX(Component.LEFT_ALIGNMENT);
			row.add(new JLabel(swatch(classes.get().getClassColor(key))));
			row.add(Box.createHorizontalStrut(4));
			row.add(box);
			rows.add(row);
			boxes.add(box);
			keys.add(key);
		}
	}

	private static Icon swatch(final Color color) {
		return new Icon() {
			@Override
			public void paintIcon(Component c, Graphics g, int x, int y) {
				g.setColor(color == null ? Color.GRAY : color);
				g.fillRect(x, y, getIconWidth(), getIconHeight());
				g.setColor(Color.DARK_GRAY);
				g.drawRect(x, y, getIconWidth() - 1, getIconHeight() - 1);
			}

			@Override
			public int getIconWidth() {
				return 12;
			}

			@Override
			public int getIconHeight() {
				return 12;
			}
		};
	}
}
