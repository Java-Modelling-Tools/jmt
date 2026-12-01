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

package jsimgraph.JGraphMod;

import jmt.framework.gui.components.ExportDialogs;
import java.awt.Font;
import java.awt.Dimension;
import java.awt.AlphaComposite;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import jsimgraph.controller.ClassHighlight;
import java.awt.geom.Point2D;

import jmt.common.GlobalSettings;
import common.Defaults;
import jsimgraph.controller.JmtGraphUI;
import jsimgraph.controller.Mediator;

import org.freehep.graphics2d.VectorGraphics;
import org.freehep.graphicsbase.util.export.ExportDialog;
import org.jgraph.JGraph;
import org.jgraph.graph.GraphConstants;
import org.jgraph.graph.BasicMarqueeHandler;
import org.jgraph.graph.CellView;
import org.jgraph.graph.DefaultCellViewFactory;
import org.jgraph.graph.DefaultGraphModel;
import org.jgraph.graph.DefaultGraphSelectionModel;
import org.jgraph.graph.GraphLayoutCache;
import org.jgraph.graph.GraphModel;

/** Jmt version of JGraph.

 * @author Federico Granata
 * Date: 11-lug-2003
 * Time: 10.38.27

 * Modified by Bertoli Marco to support JGraph 5.8 - 21/mar/2006
 * Added Blocking Region Support 24-mar-2006

 * @author Bertoli Marco (16-jun-2006) Added support for screenshots in vectorial format.

 */
public class JmtJGraph extends JGraph {

	private static final long serialVersionUID = 1L;

	static DefaultCellViewFactory cellViewFactory = new DefaultCellViewFactory();

	protected Mediator mediator;

	/**
	 * Returns a <code>JGraph</code> with a sample model.
	 */
	public JmtJGraph(Mediator m) {
		this(null, m);
	}

	/**
	 * Returns an instance of <code>JGraph</code> which displays the
	 * the specified data model.
	 *
	 * @param model  the <code>GraphModel</code> to use as the data model
	 */
	public JmtJGraph(GraphModel model, Mediator m) {
		this(model, (GraphLayoutCache) null, m);
	}

	/**
	 * Returns an instance of <code>JGraph</code> which displays
	 * the specified data model using the specified view.
	 *
	 * @param model  the <code>GraphModel</code> to use as the data model
	 * @param mh  the <code>MarqueeHandler</code>
	 */
	public JmtJGraph(GraphModel model, BasicMarqueeHandler mh, Mediator m) {
		this(model, null, mh, m);
	}

	/**
	 * Returns an instance of <code>JGraph</code> which displays
	 * the specified data model using the specified view.
	 *
	 * @param model  the <code>GraphModel</code> to use as the data model
	 * @param view  the <code>GraphLayoutCache</code> to use as the view
	 */
	public JmtJGraph(GraphModel model, GraphLayoutCache view, Mediator m) {
		this(model, view, new BasicMarqueeHandler(), m);
	}

	/**
	 * Returns an instance of <code>JGraph</code> which displays
	 * the specified data model using the specified view.
	 *
	 * @param model  the <code>GraphModel</code> to use as the data model
	 * @param view  the <code>GraphLayoutCache</code> to use as the view
	 */
	public JmtJGraph(GraphModel model, GraphLayoutCache view, BasicMarqueeHandler mh, Mediator m) {
		setMediator(m);
		selectionModel = new DefaultGraphSelectionModel(this);
		setLayout(null);
		marquee = mh;
		if (view == null) {
			view = createDefaultGraphView(this);
		}
		setGraphLayoutCache(view);
		updateUI();
		// names on the canvas follow the zoom, not the interface's font size
		setFont(new Font(Font.DIALOG, Font.PLAIN, 12));
		GraphConstants.DEFAULTFONT = getFont();
		if (model == null) {
			model = new DefaultGraphModel();
			setModel(model);
			addSampleData(model);
		} else {
			setModel(model);
		}
		// No buffer of its own: JGraph's is a bitmap at 100% screen scale (blurred on HiDPI, and
		// exported as such). Swing still buffers the window, so repaints do not flicker.
		setDoubleBuffered(false);
		// Properties for Blocking Region
		setMoveIntoGroups(true);
		setMoveOutOfGroups(true);
	}

	/**
	 * Turns JGraph's own buffer on for the length of a mouse drag: the drag previews are drawn with XOR
	 * on top of it and leave ghosts without it. It is off otherwise, see the constructor.
	 */
	public void setDragBuffer(boolean on) {
		if (on != isDoubleBuffered()) {
			// start every drag from a fresh buffer, never from the picture of an earlier one
			offscreen = null;
			offgraphics = null;
			setDoubleBuffered(on);
			if (!on) {
				repaint();
			}
		}
	}

	/**
	 * Sets the <code>Mediator</code> for this object
	 * @param mediator
	 */
	public void setMediator(Mediator mediator) {
		this.mediator = mediator;
	}

	/**
	 * @return the <code>Mediator</code> for this object
	 */
	public Mediator getMediator() {
		return mediator;
	}

	/**
	 * Creates and returns a default <code>GraphLayoutCache</code>.
	 *
	 * @return the default <code>GraphLayoutCache</code>
	 */
	protected static GraphLayoutCache createDefaultGraphView(JGraph graph) {
		return new JmtGraphLayoutCache(graph.getModel(), cellViewFactory);
	}

	/**
	 * Gets the input port for the cell under Point(x,y)
	 *
	 * @param x  horizontal coordinate
	 * @param y  vertical coordinate
	 * @return the input port if available else null
	 */
	public InputPort getInPortAt(int x, int y) {
		JmtCell cell = getVertexAt(x, y);
		for (int i = 0; i < getModel().getChildCount(cell); i++) {
			Object child = getModel().getChild(cell, i);
			if (child instanceof InputPort) {
				return (InputPort) child;
			}
		}
		return null;
	}

	/**
	 * Gets the output port for the cell under Point(x,y)
	 *
	 * @param x  horizontal coordinate
	 * @param y  vertical coordinate
	 * @return the output port if available else null
	 */
	public OutputPort getOutPortAt(int x, int y) {
		Object cell = getVertexAt(x, y);
		if (cell instanceof JmtCell) {
			for (int i = 0; i < getModel().getChildCount(cell); i++) {
				Object child = getModel().getChild(cell, i);
				if (child instanceof OutputPort) {
					return (OutputPort) child;
				}
			}
		}
		return null;
	}

	/**
	 * Gets the first vertex at this position.
	 *
	 * @param x horizontal coordinate
	 * @param y vertical coordinate
	 * @return first vertex
	 */
	public JmtCell getVertexAt(int x, int y) {
		CellView[] cellViews = getGraphLayoutCache().getAllViews();
		for (CellView cellView : cellViews) {
			if (cellView.getCell() instanceof JmtCell) {
				if (cellView.getBounds().contains(x, y)) {
					return (JmtCell) cellView.getCell();
				}
			}
		}
		return null;
	}

	/**
	 * Notification from the <code>UIManager</code> that the L&amp;F has changed.
	 * Replaces the current UI object with the latest version from the
	 * <code>UIManager</code>. Subclasses can override this to support
	 * different GraphUIs.
	 * @see javax.swing.JComponent#updateUI
	 *
	 */
	@Override
	public void updateUI() {
		setUI(new JmtGraphUI(mediator));
		invalidate();
	}

	private final Dimension scrollPadding = new Dimension();

	/** Extra scrollable space right and below, so that content can be moved out from under an overlay. */
	public void setScrollPadding(Dimension padding) {
		scrollPadding.setSize(padding);
		revalidate();
	}

	@Override
	public Dimension getPreferredSize() {
		Dimension size = new Dimension(super.getPreferredSize());
		size.width += scrollPadding.width;
		size.height += scrollPadding.height;
		return size;
	}

	// --- Methods used to catch ScreenShots in vectorial format --------------------------------
	/**
	 * Overrides paintComponent method to add support for screenshots
	 */
	@Override
	protected void paintComponent(Graphics g) {
		if (g == null) {
			return;
		}
		VectorGraphics vg = VectorGraphics.create(g);
		super.paintComponent(vg);
		paintShadows(vg);
	}

	/** Fades the stations where none of the classes ticked in the legend can be served. */
	private void paintShadows(Graphics g) {
		ClassHighlight highlight = mediator == null ? null : mediator.getClassHighlight();
		if (highlight == null || highlight.paths().isEmpty()) {
			return;
		}
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setColor(getBackground());
		g2.setComposite(AlphaComposite.SrcOver.derive(0.6f));
		for (Object key : mediator.getStationDefinition().getStationKeys()) {
			if (highlight.paths().isShadowed(key)) {
				JmtCell cell = mediator.getStationCell(key);
				Rectangle2D bounds = cell == null ? null : getCellBounds(cell);
				if (bounds != null) {
					g2.fill(bounds);
				}
			}
		}
		g2.dispose();
	}

	/**
	 * Shows a screenshot dialog used to select screenshot format
	 */
	public void showScreenShotDialog() {
		ExportDialog export = ExportDialogs.create("Java Modelling Tools - version " + GlobalSettings.getSetting(GlobalSettings.VERSION));
		export.setUserProperties(Defaults.getProperties());
		export.showExportDialog(this, "Export as image...", this, "graph");
		Defaults.save();
	}

	// ------------------------------------------------------------------------------------------

}
