package jsimgraph.mainGui;

import java.awt.AlphaComposite;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;

import jmt.framework.gui.components.Theme;
import jsimgraph.controller.ClassHighlight;
import jsimgraph.definitions.JmodelClassDefinition;

/**
 * The job classes of the model, as a floating strip along the bottom of the canvas with one chip per class.
 * The chips flow left to right and wrap onto more lines when there are many classes or the canvas is narrow.
 * Ticking classes highlights the paths they can follow and fades the stations where they cannot be served.
 */
public class ClassLegend extends JPanel {

	private static final long serialVersionUID = 1L;
	/** The height the legend may take until it is told how big the canvas is. */
	static final int MAX_HEIGHT = 200;
	private static final int DEFAULT_MAX_WIDTH = 700;
	/** More lines than this scroll. */
	private static final int MAX_LINES = 3;
	private static final int GAP = 6;
	private static final int LINE_GAP = 4;
	private static final int SHADOW = 5;
	private static final int ARC = 14;

	private final Supplier<? extends JmodelClassDefinition> classes;
	private final ClassHighlight highlight;
	private final Runnable repaint;
	private final boolean dark = Theme.isDark();
	private final Color card = new Color(dark ? 0x2B2D30 : 0xFFFFFF);
	private final Color edge = new Color(dark ? 0x4B4F55 : 0xD7DCE3);
	private final Color text = new Color(dark ? 0xE6E8EB : 0x1F2937);
	private final Color muted = new Color(dark ? 0x9AA0A6 : 0x6B7280);
	private final JPanel rows = new JPanel();
	private final JLabel clear = new JLabel("Clear");
	private final List<Chip> chips = new ArrayList<Chip>();
	private final List<Object> keys = new ArrayList<Object>();
	private final JLabel title = new JLabel("JOB CLASSES");
	private final JScrollPane scroll;
	private final float fontSize = Math.max(14f, Theme.fontSize() + 2f);
	private List<Object> shown = new ArrayList<Object>();
	private int wrapWidth = DEFAULT_MAX_WIDTH;
	private int maxWidth = DEFAULT_MAX_WIDTH;
	private int maxHeight = MAX_HEIGHT;
	private boolean wanted = true;

	public ClassLegend(Supplier<? extends JmodelClassDefinition> classes, ClassHighlight highlight, Runnable repaint) {
		super(new BorderLayout());
		this.classes = classes;
		this.highlight = highlight;
		this.repaint = repaint;
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder(SHADOW + 6, SHADOW + 10, SHADOW + 6, SHADOW + 10));

		title.setFont(title.getFont().deriveFont(Font.BOLD, fontSize - 1f));
		title.setForeground(muted);
		clear.setFont(title.getFont().deriveFont(Font.PLAIN));
		clear.setForeground(new Color(dark ? 0x5A9BFF : 0x286EDC));
		clear.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
		clear.setToolTipText("Show every class again");
		clear.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent e) {
				ClassLegend.this.highlight.setSelected(new ArrayList<Object>());
				ClassLegend.this.repaint.run();
				refresh();
			}
		});
		rows.setLayout(new Wrap());
		rows.setOpaque(false);
		scroll = new JScrollPane(rows, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		scroll.setBorder(BorderFactory.createEmptyBorder());
		scroll.setOpaque(false);
		scroll.getViewport().setOpaque(false);
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		add(scroll, BorderLayout.CENTER);
		rows.add(title);
		rows.add(clear);
		refresh();
	}

	/** The colour each class is shown in: the one of the class definition. */
	List<Color> colors() {
		List<Color> out = new ArrayList<Color>();
		for (Chip chip : chips) {
			out.add(chip.color);
		}
		return out;
	}

	List<JCheckBox> boxes() {
		return new ArrayList<JCheckBox>(chips);
	}

	/** Tells the legend how much room it may take; it is otherwise as small as its class names need. */
	public void fit(Dimension available) {
		maxWidth = Math.max(120, available.width);
		maxHeight = Math.max(40, available.height);
		revalidate();
	}

	/** Shows or hides the legend; it stays hidden anyway when the model has no classes. */
	public void setWanted(boolean wanted) {
		this.wanted = wanted;
		setVisible(wanted && !chips.isEmpty());
	}

	/** One line if the class names fit in the room, else wrapped onto up to three lines, then scrolling. */
	@Override
	public Dimension getPreferredSize() {
		Insets in = getInsets();
		int room = maxWidth - in.left - in.right;
		Wrap wrap = (Wrap) rows.getLayout();
		int width = Math.min(wrap.measure(rows, Integer.MAX_VALUE).width, room);
		wrapWidth = width;
		int height = wrap.measure(rows, width).height;
		int lineHeight = chips.isEmpty() ? 0 : chips.get(0).getPreferredSize().height;
		int cap = Math.min(maxHeight - in.top - in.bottom, MAX_LINES * lineHeight + (MAX_LINES - 1) * LINE_GAP);
		if (height > cap) {
			height = cap;
			width = Math.min(width + scroll.getVerticalScrollBar().getPreferredSize().width, room);
		}
		return new Dimension(width + in.left + in.right, height + in.top + in.bottom);
	}

	/** Lays the chips out left to right, starting a new line when the next one does not fit. */
	private final class Wrap implements LayoutManager {

		Dimension measure(Container parent, int width) {
			return arrange(parent, width, false);
		}

		private Dimension arrange(Container parent, int width, boolean apply) {
			int x = 0;
			int y = 0;
			int lineHeight = 0;
			int used = 0;
			for (java.awt.Component c : parent.getComponents()) {
				if (!c.isVisible()) {
					continue;
				}
				Dimension d = c.getPreferredSize();
				int w = Math.min(d.width, Math.max(width, 1));
				if (x > 0 && x + w > width) {
					x = 0;
					y += lineHeight + LINE_GAP;
					lineHeight = 0;
				}
				if (apply) {
					c.setBounds(x, y, w, d.height);
				}
				x += w + GAP;
				lineHeight = Math.max(lineHeight, d.height);
				used = Math.max(used, x - GAP);
			}
			return new Dimension(used, y + lineHeight);
		}

		@Override
		public void layoutContainer(Container parent) {
			arrange(parent, parent.getWidth(), true);
		}

		@Override
		public Dimension preferredLayoutSize(Container parent) {
			return arrange(parent, wrapWidth, false);
		}

		@Override
		public Dimension minimumLayoutSize(Container parent) {
			return new Dimension(0, 0);
		}

		@Override
		public void addLayoutComponent(String name, java.awt.Component comp) {
		}

		@Override
		public void removeLayoutComponent(java.awt.Component comp) {
		}
	}

	/** The card: a soft shadow, a rounded body and a hairline border. */
	@Override
	protected void paintComponent(Graphics g) {
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		int w = getWidth() - 2 * SHADOW;
		int h = getHeight() - 2 * SHADOW;
		for (int i = SHADOW; i > 0; i--) {
			g2.setColor(new Color(0, 0, 0, (dark ? 16 : 9)));
			g2.fillRoundRect(SHADOW - i, SHADOW - i + 2, w + 2 * i, h + 2 * i, ARC + i, ARC + i);
		}
		g2.setColor(card);
		g2.fillRoundRect(SHADOW, SHADOW, w, h, ARC, ARC);
		g2.setColor(edge);
		g2.drawRoundRect(SHADOW, SHADOW, w - 1, h - 1, ARC, ARC);
		g2.dispose();
		super.paintComponent(g);
	}

	/** Rebuilds the chips when the classes changed; ticks of classes that still exist are kept. */
	public void refresh() {
		highlight.recompute();
		JmodelClassDefinition model = classes.get();
		List<Object> now = new ArrayList<Object>(model.getClassKeys());
		List<Object> signature = new ArrayList<Object>();
		for (Object key : now) {
			signature.add(Arrays.asList(key, model.getClassName(key), model.getClassColor(key)));
		}
		if (!Objects.equals(signature, shown)) {
			shown = signature;
			rebuild(model, now);
		}
		for (int i = 0; i < chips.size(); i++) {
			chips.get(i).setSelected(highlight.getSelected().contains(keys.get(i)));
		}
		clear.setVisible(!highlight.getSelected().isEmpty());
		setVisible(wanted && !now.isEmpty());
		revalidate();
		repaint();
	}

	private void rebuild(JmodelClassDefinition model, List<Object> now) {
		rows.removeAll();
		rows.add(title);
		chips.clear();
		keys.clear();
		for (Object key : now) {
			Chip chip = new Chip(model.getClassName(key), model.getClassColor(key));
			chip.addActionListener(e -> {
				List<Object> ticked = new ArrayList<Object>();
				for (int i = 0; i < chips.size(); i++) {
					if (chips.get(i).isSelected()) {
						ticked.add(keys.get(i));
					}
				}
				highlight.setSelected(ticked);
				clear.setVisible(!ticked.isEmpty());
				revalidate();
				repaint.run();
			});
			rows.add(chip);
			chips.add(chip);
			keys.add(key);
		}
		rows.add(clear);
		// as tall as a chip, so that the label and the link sit level with the chips
		int line = chips.isEmpty() ? 0 : chips.get(0).getPreferredSize().height;
		title.setPreferredSize(new Dimension(title.getPreferredSize().width, line));
		clear.setPreferredSize(new Dimension(clear.getPreferredSize().width, line));
	}

	/** The text cut with an ellipsis if it does not fit; the tooltip of the chip has the full name. */
	private static String fitted(FontMetrics fm, String text, int width) {
		if (fm.stringWidth(text) <= width) {
			return text;
		}
		String cut = text;
		while (cut.length() > 1 && fm.stringWidth(cut + "\u2026") > width) {
			cut = cut.substring(0, cut.length() - 1);
		}
		return cut + "\u2026";
	}

	/** One class: its colour as a dot, and when ticked a tinted pill with a ring in that colour. */
	private final class Chip extends JCheckBox {

		private static final long serialVersionUID = 1L;
		private final Color color;
		private boolean hover;

		Chip(String name, Color color) {
			super(name);
			this.color = color == null ? Color.GRAY : color;
			setOpaque(false);
			setContentAreaFilled(false);
			setBorderPainted(false);
			setFocusPainted(false);
			setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
			setFont(getFont().deriveFont(fontSize));
			setToolTipText(name);
			addMouseListener(new MouseAdapter() {
				@Override
				public void mouseEntered(MouseEvent e) {
					hover = true;
					repaint();
				}

				@Override
				public void mouseExited(MouseEvent e) {
					hover = false;
					repaint();
				}
			});
		}

		@Override
		public Dimension getPreferredSize() {
			FontMetrics fm = getFontMetrics(getFont().deriveFont(Font.BOLD));
			return new Dimension(fm.stringWidth(getText()) + 46, fm.getHeight() + 12);
		}

		@Override
		public Dimension getMaximumSize() {
			return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}

		@Override
		protected void paintComponent(Graphics g) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			int w = getWidth();
			int h = getHeight();
			if (isSelected()) {
				g2.setComposite(AlphaComposite.SrcOver.derive(0.16f));
				g2.setColor(color);
				g2.fillRoundRect(0, 0, w - 1, h - 1, h, h);
				g2.setComposite(AlphaComposite.SrcOver.derive(0.85f));
				g2.drawRoundRect(0, 0, w - 1, h - 1, h, h);
				g2.setComposite(AlphaComposite.SrcOver);
			} else if (hover) {
				g2.setComposite(AlphaComposite.SrcOver.derive(0.08f));
				g2.setColor(text);
				g2.fillRoundRect(0, 0, w - 1, h - 1, h, h);
				g2.setComposite(AlphaComposite.SrcOver);
			}
			int dot = 14;
			int y = (h - dot) / 2;
			g2.setColor(color);
			g2.fillOval(10, y, dot, dot);
			if (!isSelected()) {
				g2.setColor(card);
				g2.fillOval(13, y + 3, dot - 6, dot - 6);
			}
			g2.setFont(getFont().deriveFont(isSelected() ? Font.BOLD : Font.PLAIN));
			g2.setColor(isSelected() ? text : new Color(dark ? 0xC4C8CC : 0x374151));
			FontMetrics fm = g2.getFontMetrics();
			g2.drawString(fitted(fm, getText(), w - (10 + dot + 10) - 8), 10 + dot + 10, (h - fm.getHeight()) / 2 + fm.getAscent());
			g2.dispose();
		}
	}
}
