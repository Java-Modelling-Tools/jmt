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

package jsimgraph.controller;

import org.jgraph.graph.DefaultGraphModel;
import org.jgraph.graph.EdgeView;

import jsimgraph.JGraphMod.JmtDefaultCellViewFactory;
import jsimgraph.JGraphMod.JmtEdgeView;
import jsimgraph.JGraphMod.JmtJGraph;

/** Builds and tears down the JGraph canvas of a JSIMgraph model: grid, cell views, mouse and undo wiring. */
final class CanvasSetup {

	static final int GRID_SIZE = 20;

	private CanvasSetup() {
	}

	/** A fresh empty canvas, with mouse input going to {@code mouse} and edits recorded by {@code undo}. */
	static JmtJGraph create(Mediator mediator, GraphMouseListener mouse, UndoManagerProxy undo) {
		JmtJGraph graph = new JmtJGraph(mediator);
		graph.setModel(new DefaultGraphModel());

		graph.getGraphLayoutCache().setFactory(new JmtDefaultCellViewFactory(mediator) {
			private static final long serialVersionUID = 1L;

			protected EdgeView createEdgeView(Object cell) {
				return new JmtEdgeView(cell, mediator);
			}
		});

		// Sets the cloneable flag to 'false'
		graph.setCloneable(false);
		graph.setGridSize(GRID_SIZE);
		graph.setGridVisible(true);

		graph.addMouseListener(mouse);
		graph.addMouseMotionListener(mouse);

		undo.discardAllEdits();
		graph.getModel().addUndoableEditListener(undo);
		return graph;
	}

	/** Stops recording the canvas's edits and forgets the undo history. */
	static void detach(JmtJGraph graph, UndoManagerProxy undo) {
		graph.getModel().removeUndoableEditListener(undo);
		undo.discardAllEdits();
	}
}
