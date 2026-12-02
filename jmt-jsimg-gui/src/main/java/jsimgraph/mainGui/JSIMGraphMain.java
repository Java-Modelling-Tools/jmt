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

package jsimgraph.mainGui;

import common.xml.XMLArchiver;
import jmt.framework.gui.report.BugReportSource;
import jsimgraph.JGraphMod.JmtJGraph;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.io.File;

import javax.swing.*;

import log.JSimLogger;
import jmt.framework.gui.components.JMTFrame;
import jmt.framework.gui.components.JMTMenuBar;
import jmt.framework.gui.components.JMTToolBar;
import jmt.framework.gui.layouts.MultiBorderLayout;
import common.Defaults;
import common.JMTImageLoader;
import common.panels.BezierConnectionHelperBar;
import jsimgraph.controller.GraphMouseListener;
import jsimgraph.controller.Mediator;

import jsimgraph.controller.actions.DebugSolver;
import org.jgraph.JGraph;

/**
 * JSIMGraphMain contains the main window of the jmodel project, it implements the
 * Singleton pattern. no need to create more then 1 main window!
 *

 * @author Federico Granata, Bertoli Marco
 * Date: 3-giu-2003
 * Time: 14.09.14

 */
public class JSIMGraphMain extends JMTFrame implements BugReportSource {

	@Override
	public String toolName() {
		return "JSIMgraph";
	}

	@Override
	public String modelExtension() {
		return "jsimg";
	}

	@Override
	public void writeModel(File file) throws Exception {
		mediator.updateStationPositions();
		XMLArchiver.saveModel(file, mediator.getModel());
	}

	private static final long serialVersionUID = 1L;

	private static final String TITLE = "JSIMgraph - Graphical Queueing Network and Petri Net Simulator";

	protected Mediator mediator;// mediator between components of the application
	protected JMTToolBar toolbar;//main toolbar
	protected JMTMenuBar menu;//main menu
	protected GraphMouseListener ml;//mouse listener of the JGraph
	protected JScrollPane scroll;
	/** What fills the centre: the scroll pane, or the scroll pane with the minimap over it. */
	private JComponent canvas;
	private Minimap minimap;//panel that contains the JGraph component
	private ClassLegend legend;

	protected JPanel mainPane;//panel that contains the "scroll"



	/** Creates the new Main window of the application.
	 *
	 */
	public JSIMGraphMain() {
		super(true);
		setIconImage(JMTImageLoader.loadImage("JMODELIcon").getImage());
		setTitle(TITLE);
		mediator = new Mediator(null, this);

		//menu = new Menu(mediator);
		menu = mediator.createMenu();
		setJMenuBar(menu);

		toolbar = mediator.createToolbar();
		mediator.bindZoomKeys(getRootPane());
		getContentPane().setLayout(new MultiBorderLayout());
		getContentPane().add(toolbar, BorderLayout.NORTH);
		// Uncomment to set vertical orientation for the component bar in JSIMGraph
		// getContentPane().add(mediator.getComponentBar(), BorderLayout.WEST);
		getContentPane().add(mediator.getComponentBar(), BorderLayout.NORTH);


		mainPane = new JPanel(new BorderLayout());
		getContentPane().add(mainPane, BorderLayout.CENTER);

		BezierConnectionHelperBar bezierConnectionHelperBar = mediator.getBezierConnectionHelperBar();
		mainPane.add(bezierConnectionHelperBar, BorderLayout.SOUTH);

		ml = new GraphMouseListener(mediator);
		mediator.setMouseListener(ml);

		scroll = new JScrollPane();
		canvas = scroll;
		mainPane.add(canvas, BorderLayout.CENTER);
		centerWindow(Defaults.getAsInteger("JSIMWindowWidth").intValue(), Defaults.getAsInteger("JSIMWindowHeight").intValue());
		setVisible(true);
		// measured once shown, when the toolbar has its final width; never wider than the screen
		int needed = Math.min(toolbar.getPreferredSize().width + getInsets().left + getInsets().right,
				java.awt.Toolkit.getDefaultToolkit().getScreenSize().width);
		if (getWidth() < needed) {
			setSize(needed, getHeight());
			setLocationRelativeTo(null);
		}
	}

	/** Sets the new Graph inside the scroll panel.
	 *
	 * @param newGraph
	 */
	public void setGraph(JGraph newGraph) {
		removeCanvas();
		scroll = new JScrollPane(newGraph);
		minimap = new Minimap(newGraph, scroll.getViewport());
		minimap.setVisible(Defaults.getAsBoolean("JSIMShowMinimap"));
		legend = new ClassLegend(mediator::getClassDefinition, mediator.getClassHighlight(), newGraph::repaint);
		legend.setWanted(Defaults.getAsBoolean("JSIMShowClassLegend"));
		newGraph.getModel().addGraphModelListener(e -> {
			if (!mediator.getClassHighlight().paths().isEmpty()) {
				mediator.getClassHighlight().recompute();
				newGraph.repaint();
			}
		});
		canvas = overlay(scroll, minimap, legend);
		mainPane.add(canvas, BorderLayout.CENTER);
		updateScrollPadding();
		getContentPane().validate();
	}

	/** Reads the classes again, after they or the routing were edited. */
	public void refreshClassLegend() {
		if (legend != null) {
			legend.refresh();
			updateScrollPadding();
			scroll.getViewport().getView().repaint();
		}
	}

	public void setClassLegendVisible(boolean visible) {
		if (legend != null) {
			legend.setWanted(visible);
			updateScrollPadding();
		}
	}

	public void setMinimapVisible(boolean visible) {
		if (minimap != null) {
			minimap.setVisible(visible);
			updateScrollPadding();
		}
	}

	/** The corner of the canvas the minimap takes, with its inset, and the band the class legend takes beside it; empty when both are hidden. */
	public Dimension getMinimapSpace() {
		Dimension space = new Dimension();
		if (minimap != null && minimap.isVisible()) {
			Dimension size = minimap.getPreferredSize();
			space.setSize(size.width + 10, size.height + 10);
		}
		if (legend != null && legend.isVisible()) {
			space.height = Math.max(space.height, legend.getPreferredSize().height + 10);
		}
		return space;
	}

	private void updateScrollPadding() {
		Object view = scroll.getViewport().getView();
		if (view instanceof JmtJGraph) {
			((JmtJGraph) view).setScrollPadding(getMinimapSpace());
		}
	}

	private void removeCanvas() {
		mainPane.remove(canvas);
		if (minimap != null) {
			minimap.dispose();
			minimap = null;
		}
	}

	/** The scroll pane with the minimap over its bottom-right corner and the class legend beside it along the bottom edge, clear of the scrollbars. */
	private static JLayeredPane overlay(final JScrollPane scroll, final Minimap minimap, final ClassLegend legend) {
		JLayeredPane pane = new JLayeredPane() {
			private static final long serialVersionUID = 1L;

			@Override
			public void doLayout() {
				scroll.setBounds(0, 0, getWidth(), getHeight());
				Dimension size = minimap.getPreferredSize();
				int right = 10 + scroll.getVerticalScrollBar().getPreferredSize().width;
				int bottom = 10 + scroll.getHorizontalScrollBar().getPreferredSize().height;
				minimap.setBounds(getWidth() - size.width - right, getHeight() - size.height - bottom,
						size.width, size.height);
				// the legend runs along the bottom edge, to the left of the minimap
				int legendRight = minimap.isVisible() ? minimap.getX() - 10 : getWidth() - right;
				legend.fit(new Dimension(legendRight - 10, Math.min(getHeight() / 2, 220)));
				Dimension legendSize = legend.getPreferredSize();
				legend.setBounds(legendRight - legendSize.width, getHeight() - legendSize.height - bottom, legendSize.width, legendSize.height);
			}

			@Override
			public Dimension getPreferredSize() {
				return scroll.getPreferredSize();
			}
		};
		pane.add(scroll, JLayeredPane.DEFAULT_LAYER);
		pane.add(minimap, JLayeredPane.PALETTE_LAYER);
		pane.add(legend, JLayeredPane.PALETTE_LAYER);
		return pane;
	}

	/* (non-Javadoc)
	 * @see jmt.framework.gui.components.JMTFrame#canBeClosed()
	 */
	@Override
	public boolean canBeClosed() {
		return !mediator.checkForSave("<html>Save changes before closing?</html>");
	}

	/* (non-Javadoc)
	 * @see jmt.framework.gui.components.JMTFrame#doClose()
	 */
	@Override
	protected void doClose() {
		// Ends simulation process if active
		mediator.stopSimulation();
		// Disposes resultsWindow (if present) and mainwindow
		if (mediator.getResultsWindow() != null) {
			mediator.getResultsWindow().dispose();
		}
		if (mediator.getPAProgressWindow() != null) {
			mediator.getPAProgressWindow().stopAnimation();
			mediator.getPAProgressWindow().dispose();
		}
		Dimension d = getSize();
		Defaults.set("JSIMWindowWidth", String.valueOf(d.width));
		Defaults.set("JSIMWindowHeight", String.valueOf(d.height));
		Defaults.save();
	}

	/** Removes the current graph from the main window.
	 *
	 */
	public void removeGraph() {
		removeCanvas();
		getContentPane().repaint();
	}

	public JScrollPane getScroll() {
		return scroll;
	}

	/** main function it activates the application .
	 *
	 * @param args
	 */
	public static void main(String[] args) {
		jmt.common.ErrorReporters.set(new jmt.framework.gui.SwingErrorReporter());
		JSIMGraphMain mw = new JSIMGraphMain();
		if (args != null && args.length > 0) {
			File file = new File(args[0]);
			if (!file.isFile()) {
				System.err.print("Invalid model file: " + file.getAbsolutePath());
				System.exit(1);
			}
			mw.mediator.openModel(file);
			mw.mediator.graphRepaint();
			mw.getContentPane().repaint();
			mw.mediator.forceAdjustGraph();
		}
	}

	/**
	 * Updates this window title adding the file name
	 * @param filename the file name or null to remove it.
	 */
	public void updateTitle(String filename) {
		if (filename != null) {
			setTitle(TITLE + " - " + filename);
		} else {
			setTitle(TITLE);
		}
	}

}
