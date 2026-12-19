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
import java.util.List;

/** Flat result of expanding a template: concrete stations and the connections between them. */
public final class ExpandedGraph {

	public static final class GNode {
		/** Unique, e.g. {@code q[2].srv}. */
		public final String key;
		public final String kind;
		public final String name;
		/** Selector path without indices, e.g. {@code q.srv}; equals an EditDef target / ConnectDef selector. */
		public final String group;
		/** Index of each enclosing repeat instance, outermost first. */
		public final int[] indices;

		GNode(String key, String kind, String name, String group, int[] indices) {
			this.key = key;
			this.kind = kind;
			this.name = name;
			this.group = group;
			this.indices = indices;
		}
	}

	public static final class GEdge {
		public final GNode from, to;
		public final String routing;

		GEdge(GNode from, GNode to, String routing) {
			this.from = from;
			this.to = to;
			this.routing = routing;
		}
	}

	private final List<GNode> nodes;
	private final List<GEdge> edges;

	ExpandedGraph(List<GNode> nodes, List<GEdge> edges) {
		this.nodes = Collections.unmodifiableList(new ArrayList<GNode>(nodes));
		this.edges = Collections.unmodifiableList(new ArrayList<GEdge>(edges));
	}

	public List<GNode> nodes() {
		return nodes;
	}

	public List<GEdge> edges() {
		return edges;
	}
}
