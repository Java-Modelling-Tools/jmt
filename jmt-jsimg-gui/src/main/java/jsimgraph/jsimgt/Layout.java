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
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import jsimgraph.jsimgt.ExpandedGraph.GEdge;
import jsimgraph.jsimgt.ExpandedGraph.GNode;

/**
 * Layered left-to-right layout. A node's column is its longest distance from a start node (back edges of cycles are
 * ignored); nodes of a column are stacked in index order and each column is centred vertically on the tallest one.
 * Coordinates start at (0,0); the caller adds its own offset.
 */
public final class Layout {

	public static final double COL_SPACING = 150;
	public static final double ROW_SPACING = 100;

	private Layout() {
	}

	public static Map<GNode, double[]> compute(ExpandedGraph g) {
		final List<GNode> nodes = g.nodes();
		Map<GNode, List<GNode>> out = new HashMap<GNode, List<GNode>>();
		Set<GNode> hasIn = new HashSet<GNode>();
		for (GNode n : nodes) {
			out.put(n, new ArrayList<GNode>());
		}
		for (GEdge e : g.edges()) {
			out.get(e.from).add(e.to);
			hasIn.add(e.to);
		}

		// DFS to find back edges; roots first, then any node still unvisited (pure cycles)
		Map<GNode, Set<GNode>> fwd = new HashMap<GNode, Set<GNode>>();
		Set<GNode> done = new HashSet<GNode>(), stack = new HashSet<GNode>();
		List<GNode> order = new ArrayList<GNode>();
		List<GNode> starts = new ArrayList<GNode>();
		for (GNode n : nodes) {
			if (!hasIn.contains(n)) {
				starts.add(n);
			}
		}
		starts.addAll(nodes);
		for (GNode s : starts) {
			dfs(s, out, fwd, done, stack, order);
		}
		Collections.reverse(order); // topological order of the forward-edge DAG

		Map<GNode, Integer> col = new HashMap<GNode, Integer>();
		for (GNode n : order) {
			if (!col.containsKey(n)) {
				col.put(n, 0);
			}
			for (GNode t : fwd.get(n)) {
				Integer c = col.get(t);
				col.put(t, Math.max(c == null ? 0 : c, col.get(n) + 1));
			}
		}

		Map<Integer, List<GNode>> columns = new HashMap<Integer, List<GNode>>();
		int maxRows = 0;
		for (GNode n : nodes) {
			List<GNode> l = columns.get(col.get(n));
			if (l == null) {
				l = new ArrayList<GNode>();
				columns.put(col.get(n), l);
			}
			l.add(n);
		}
		for (List<GNode> l : columns.values()) {
			Collections.sort(l, new Comparator<GNode>() {
				public int compare(GNode a, GNode b) {
					int n = Math.min(a.indices.length, b.indices.length);
					for (int i = 0; i < n; i++) {
						if (a.indices[i] != b.indices[i]) {
							return a.indices[i] - b.indices[i];
						}
					}
					return nodes.indexOf(a) - nodes.indexOf(b);
				}
			});
			maxRows = Math.max(maxRows, l.size());
		}

		Map<GNode, double[]> pos = new LinkedHashMap<GNode, double[]>();
		for (Map.Entry<Integer, List<GNode>> e : columns.entrySet()) {
			List<GNode> l = e.getValue();
			double offset = (maxRows - l.size()) * ROW_SPACING / 2;
			for (int r = 0; r < l.size(); r++) {
				pos.put(l.get(r), new double[] { e.getKey() * COL_SPACING, offset + r * ROW_SPACING });
			}
		}
		return pos;
	}

	private static void dfs(GNode n, Map<GNode, List<GNode>> out, Map<GNode, Set<GNode>> fwd, Set<GNode> done, Set<GNode> stack, List<GNode> order) {
		if (done.contains(n)) {
			return;
		}
		done.add(n);
		stack.add(n);
		Set<GNode> f = new HashSet<GNode>();
		fwd.put(n, f);
		for (GNode t : out.get(n)) {
			if (stack.contains(t)) {
				continue; // back edge
			}
			f.add(t);
			dfs(t, out, fwd, done, stack, order);
		}
		stack.remove(n);
		order.add(n);
	}
}
