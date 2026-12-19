/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import common.definitions.CommonModel;
import common.routingStrategies.RandomRouting;
import common.routingStrategies.RoundRobinRouting;
import jsimgraph.JGraphMod.CellComponent;
import jsimgraph.JGraphMod.CellFactory;
import jsimgraph.JGraphMod.JmtCell;
import jsimgraph.controller.JmtClipboard;
import jsimgraph.controller.Mediator;
import jsimgraph.definitions.JMTPoint;
import jsimgraph.jsimgt.ExpandedGraph.GEdge;
import jsimgraph.jsimgt.ExpandedGraph.GNode;
import jsimgraph.jsimgt.TemplateSpec.Item;
import jsimgraph.jsimgt.TemplateSpec.RepeatDef;
import jsimgraph.jsimgt.TemplateSpec.StationDef;
import jsimgraph.jsimgt.TemplateSpec.WhenDef;

/**
 * Puts an {@link ExpandedGraph} on the JSIMgraph canvas through the same Mediator calls the old Parallel template used.
 * Prototype cells (one per Edit group) are created on demand, edited by the user with the normal station editors, then
 * inserted as the first instance of their group and copied for the others.
 */
public final class ModelBuilder {

	private static final double LEFT = 50, TOP = 50;

	private final Mediator mediator;
	private final CellFactory factory;
	private final Map<String, String> kindByGroup;
	private final Map<String, JmtCell> prototypes = new HashMap<String, JmtCell>();

	public ModelBuilder(Mediator mediator, TemplateSpec spec) {
		this.mediator = mediator;
		this.factory = new CellFactory(mediator);
		this.kindByGroup = new HashMap<String, String>();
		collect(spec.body(), "");
	}

	private void collect(List<Item> items, String prefix) {
		for (Item it : items) {
			if (it instanceof StationDef) {
				kindByGroup.put(prefix + ((StationDef) it).id, ((StationDef) it).kind);
			} else if (it instanceof RepeatDef) {
				collect(((RepeatDef) it).items, prefix + ((RepeatDef) it).id + ".");
			} else {
				collect(((WhenDef) it).items, prefix);
			}
		}
	}

	/** The (not yet inserted) prototype cell of an Edit group, created on first use. */
	public JmtCell prototype(String group) {
		JmtCell c = prototypes.get(group);
		if (c == null) {
			c = factory.createCell(kindByGroup.get(group) + "Cell");
			prototypes.put(group, c);
		}
		return c;
	}

	/** Removes prototypes that were never inserted (wizard closed, or their group has no instances). */
	public void discardUnused() {
		for (JmtCell c : prototypes.values()) {
			if (!inserted.contains(c)) {
				factory.deleteCell(c);
			}
		}
		prototypes.clear();
		inserted.clear();
	}

	private final List<JmtCell> inserted = new ArrayList<JmtCell>();

	public void build(ExpandedGraph g, Map<GNode, double[]> pos) {
		mediator.setSelectState();
		double y0 = mediator.getBound();
		JmtClipboard clipboard = new JmtClipboard(mediator);
		Map<GNode, JmtCell> cells = new HashMap<GNode, JmtCell>();
		for (GNode n : g.nodes()) {
			double[] p = pos.get(n);
			JMTPoint at = new JMTPoint(LEFT + p[0], y0 + TOP + p[1], false);
			JmtCell proto = prototypes.get(n.group);
			JmtCell cell;
			if (proto != null && !inserted.contains(proto)) {
				mediator.InsertCell(at, proto);
				inserted.add(proto);
				cell = proto;
			} else if (proto != null) {
				clipboard.copyCell(proto);
				cell = clipboard.pasteCell(at);
			} else {
				cell = factory.createCell(n.kind + "Cell");
				mediator.InsertCell(at, cell);
			}
			// setStationName treats the station's own current name as a clash and appends "_1"
			if (!n.name.equals(mediator.getModel().getStationName(key(cell)))) {
				mediator.getModel().setStationName(key(cell), n.name);
			}
			cells.put(n, cell);
		}
		Map<GNode, Boolean> routed = new HashMap<GNode, Boolean>();
		for (GEdge e : g.edges()) {
			mediator.connect(cells.get(e.from), cells.get(e.to));
		}
		for (GEdge e : g.edges()) {
			if (routed.put(e.from, true) == null) {
				applyRouting(cells.get(e.from), e.routing);
			}
		}
		discardUnused();
	}

	private void applyRouting(JmtCell source, String routing) {
		// "equal" is what Mediator.connect sets up by default
		CommonModel m = mediator.getModel();
		for (Object cls : m.getClassKeys()) {
			if ("roundrobin".equals(routing)) {
				m.setRoutingStrategy(key(source), cls, new RoundRobinRouting());
			} else if ("random".equals(routing)) {
				m.setRoutingStrategy(key(source), cls, new RandomRouting());
			}
		}
	}

	private static Object key(JmtCell c) {
		return ((CellComponent) c.getUserObject()).getKey();
	}
}
