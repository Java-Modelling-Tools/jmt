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
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import jsimgraph.jsimgt.ExpandedGraph.GEdge;
import jsimgraph.jsimgt.ExpandedGraph.GNode;
import jsimgraph.jsimgt.TemplateSpec.ConnectDef;
import jsimgraph.jsimgt.TemplateSpec.Item;
import jsimgraph.jsimgt.TemplateSpec.ParamDef;
import jsimgraph.jsimgt.TemplateSpec.RepeatDef;
import jsimgraph.jsimgt.TemplateSpec.StationDef;
import jsimgraph.jsimgt.TemplateSpec.Type;
import jsimgraph.jsimgt.TemplateSpec.WhenDef;

/**
 * Turns a {@link TemplateSpec} plus user values into an {@link ExpandedGraph}.
 * <p>
 * Values are keyed by parameter name; a parameter declared {@code per="repeatId"} has one value per instance of that
 * repeat, keyed {@code name[i0,i1,..]} (full index tuple of the instance, outermost first).
 * <p>
 * Connections: a selector naming one station links to it; a selector naming a group links to every instance. When both
 * ends sit inside the same leading repeats, instances are paired by equal indices in those repeats; otherwise every
 * pair is linked (fan-out / fan-in / cross product).
 */
public final class Expander {

	/** One input the wizard must show. */
	public static final class Field {
		public final String key, label, def;
		public final Integer min, max;
		public final boolean optional;
		public final List<String> options;

		Field(String key, String label, ParamDef p) {
			this.key = key;
			this.label = label;
			this.def = p.def;
			this.min = p.min;
			this.max = p.max;
			this.optional = p.optional;
			this.options = p.options;
		}
	}

	private static void addField(List<Field> fields, Field f) throws JsimgtException {
		if (fields.size() >= Limits.MAX_FIELDS) {
			throw new JsimgtException("The template asks for too many parameters (limit " + Limits.MAX_FIELDS + ")");
		}
		fields.add(f);
	}

	private Expander() {
	}

	public static List<Field> fields(TemplateSpec spec, Map<String, String> values) throws JsimgtException {
		Walk w = new Walk(spec, values);
		w.run();
		return w.fields;
	}

	public static ExpandedGraph expand(TemplateSpec spec, Map<String, String> values) throws JsimgtException {
		Walk w = new Walk(spec, values);
		w.run();
		return new ExpandedGraph(w.nodes, w.edges());
	}

	private static final class Walk {
		final TemplateSpec spec;
		final Map<String, String> values;
		final Map<String, List<ParamDef>> perRepeat = new HashMap<String, List<ParamDef>>();
		final List<Field> fields = new ArrayList<Field>();
		final List<GNode> nodes = new ArrayList<GNode>();
		int budget;
		Map<String, String> globals;

		Walk(TemplateSpec spec, Map<String, String> values) {
			this.spec = spec;
			this.values = values;
		}

		void run() throws JsimgtException {
			Map<String, String> env = new HashMap<String, String>();
			for (ParamDef p : spec.params()) {
				if (p.per == null) {
					env.put(p.name, resolve(p, p.name));
					addField(fields, new Field(p.name, p.label, p));
				} else {
					List<ParamDef> l = perRepeat.get(p.per);
					if (l == null) {
						l = new ArrayList<ParamDef>();
						perRepeat.put(p.per, l);
					}
					l.add(p);
				}
			}
			globals = env;
			walk(spec.body(), env, "", "", new ArrayList<Integer>());
		}

		void spend() throws JsimgtException {
			if (++budget > Limits.MAX_STATIONS) {
				throw new JsimgtException("The template would create more than the limit of " + Limits.MAX_STATIONS + " stations");
			}
		}

		void walk(List<Item> items, Map<String, String> env, String group, String key, List<Integer> idx) throws JsimgtException {
			for (Item it : items) {
				if (it instanceof StationDef) {
					StationDef s = (StationDef) it;
					spend();
					String name = s.name != null ? Expr.interpolate(s.name, env) : idx.isEmpty() ? s.id : s.id + " " + idx.toString().replaceAll("[\\[\\] ]", "");
					nodes.add(new GNode(key + s.id, s.kind, name, group + s.id, toArray(idx)));
				} else if (it instanceof RepeatDef) {
					RepeatDef r = (RepeatDef) it;
					int count = Expr.evalInt(r.countExpr, env);
					if (count < 0) {
						throw new JsimgtException("Repeat '" + r.id + "' has a negative count (" + count + ")");
					}
					if (count > Limits.MAX_STATIONS) {
						throw new JsimgtException("Repeat '" + r.id + "' would create more than the limit of " + Limits.MAX_STATIONS + " stations");
					}
					for (int i = 0; i < count; i++) {
						spend();
						Map<String, String> inner = new HashMap<String, String>(env);
						inner.put(r.indexVar, Integer.toString(i));
						idx.add(i);
						List<ParamDef> per = perRepeat.get(r.id);
						if (per != null) {
							String tuple = idx.toString().replaceAll("[\\[\\] ]", "");
							for (ParamDef p : per) {
								String k = p.name + "[" + tuple + "]";
								inner.put(p.name, resolve(p, k));
								addField(fields, new Field(k, p.label + " " + tuple.replace(',', '.'), p));
							}
						}
						walk(r.items, inner, group + r.id + ".", key + r.id + "[" + i + "].", idx);
						idx.remove(idx.size() - 1);
					}
				} else {
					WhenDef w = (WhenDef) it;
					if (Expr.evalBool(w.test, env)) {
						walk(w.items, env, group, key, idx);
					}
				}
			}
		}

		String resolve(ParamDef p, String key) throws JsimgtException {
			String raw = values.get(key);
			if (raw == null) {
				return p.def;
			}
			raw = raw.trim();
			if (raw.isEmpty()) {
				if (p.optional) {
					return p.def;
				}
				throw new JsimgtException("Parameter '" + key + "' is required");
			}
			if (p.type == Type.CHOICE) {
				if (!p.options.contains(raw)) {
					throw new JsimgtException("Parameter '" + key + "' must be one of " + p.options);
				}
				return raw;
			}
			int v;
			try {
				v = Integer.parseInt(raw);
			} catch (NumberFormatException e) {
				throw new JsimgtException("Parameter '" + key + "' must be a whole number");
			}
			if ((p.min != null && v < p.min) || (p.max != null && v > p.max)) {
				throw new JsimgtException("Parameter '" + key + "' must be between " + (p.min == null ? "-inf" : p.min) + " and " + (p.max == null ? "+inf" : p.max));
			}
			return Integer.toString(v);
		}

		List<GEdge> edges() throws JsimgtException {
			Map<String, List<GNode>> byGroup = new HashMap<String, List<GNode>>();
			for (GNode n : nodes) {
				List<GNode> l = byGroup.get(n.group);
				if (l == null) {
					l = new ArrayList<GNode>();
					byGroup.put(n.group, l);
				}
				l.add(n);
			}
			List<GEdge> edges = new ArrayList<GEdge>();
			for (ConnectDef c : spec.connections()) {
				if (c.when != null && !Expr.evalBool(c.when, globals)) {
					continue;
				}
				List<GNode> from = byGroup.get(c.from), to = byGroup.get(c.to);
				if (from == null || to == null) {
					continue;
				}
				int common = commonRepeats(c.from, c.to);
				// bucket the targets by the indices they must share with the source, so cost is O(from + to + edges)
				Map<String, List<GNode>> buckets = new HashMap<String, List<GNode>>();
				for (GNode t : to) {
					String k = Arrays.toString(Arrays.copyOf(t.indices, common));
					List<GNode> l = buckets.get(k);
					if (l == null) {
						l = new ArrayList<GNode>();
						buckets.put(k, l);
					}
					l.add(t);
				}
				for (GNode f : from) {
					List<GNode> match = buckets.get(Arrays.toString(Arrays.copyOf(f.indices, common)));
					if (match == null) {
						continue;
					}
					for (GNode t : match) {
						if (edges.size() >= Limits.MAX_EDGES) {
							throw new JsimgtException("The template would create more than the limit of " + Limits.MAX_EDGES + " connections");
						}
						edges.add(new GEdge(f, t, c.routing));
					}
				}
			}
			return edges;
		}

		static int commonRepeats(String a, String b) {
			String[] x = a.split("\\."), y = b.split("\\.");
			int n = 0;
			while (n < x.length - 1 && n < y.length - 1 && x[n].equals(y[n])) {
				n++;
			}
			return n;
		}

		static int[] toArray(List<Integer> l) {
			int[] a = new int[l.size()];
			for (int i = 0; i < a.length; i++) {
				a[i] = l.get(i);
			}
			return a;
		}
	}
}
