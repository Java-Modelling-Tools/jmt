/**
 * Copyright (C) 2026, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano
 *
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 */

package jsimgraph.jsimgt;

import java.util.List;

/** Immutable parsed form of a .jsimgt file. */
public final class TemplateSpec {

	public enum Type { INT, CHOICE }

	/** Marker for body items. */
	public interface Item {
	}

	public static final class Meta {
		public final String name, author, version, date, description, tooltip;

		public Meta(String name, String author, String version, String date, String description, String tooltip) {
			this.name = name;
			this.author = author;
			this.version = version;
			this.date = date;
			this.description = description;
			this.tooltip = tooltip;
		}
	}

	public static final class ParamDef {
		public final String name, label, def, per;
		public final Type type;
		public final Integer min, max;
		public final boolean optional;
		public final List<String> options;

		public ParamDef(String name, String label, Type type, String def, Integer min, Integer max, boolean optional, String per, List<String> options) {
			this.name = name;
			this.label = label;
			this.type = type;
			this.def = def;
			this.min = min;
			this.max = max;
			this.optional = optional;
			this.per = per;
			this.options = options;
		}
	}

	public static final class StationDef implements Item {
		public final String id, kind, name;

		public StationDef(String id, String kind, String name) {
			this.id = id;
			this.kind = kind;
			this.name = name;
		}
	}

	public static final class RepeatDef implements Item {
		public final String id, countExpr, indexVar;
		public final List<Item> items;

		public RepeatDef(String id, String countExpr, String indexVar, List<Item> items) {
			this.id = id;
			this.countExpr = countExpr;
			this.indexVar = indexVar;
			this.items = items;
		}
	}

	public static final class WhenDef implements Item {
		public final String test;
		public final List<Item> items;

		public WhenDef(String test, List<Item> items) {
			this.test = test;
			this.items = items;
		}
	}

	public static final class ConnectDef {
		public final String from, to, routing;
		/** Condition on global parameters, or null when the connection is unconditional. */
		public final String when;

		public ConnectDef(String from, String to, String routing, String when) {
			this.from = from;
			this.to = to;
			this.routing = routing;
			this.when = when;
		}
	}

	public static final class EditDef {
		public final String target, label;

		public EditDef(String target, String label) {
			this.target = target;
			this.label = label;
		}
	}

	private final Meta meta;
	private final byte[] image;
	private final List<ParamDef> params;
	private final List<Item> body;
	private final List<ConnectDef> connections;
	private final List<EditDef> editors;

	public TemplateSpec(Meta meta, byte[] image, List<ParamDef> params, List<Item> body, List<ConnectDef> connections, List<EditDef> editors) {
		this.meta = meta;
		this.image = image;
		this.params = params;
		this.body = body;
		this.connections = connections;
		this.editors = editors;
	}

	public Meta meta() {
		return meta;
	}

	/** Decoded image bytes, or null. */
	public byte[] image() {
		return image == null ? null : image.clone();
	}

	public List<ParamDef> params() {
		return params;
	}

	public List<Item> body() {
		return body;
	}

	public List<ConnectDef> connections() {
		return connections;
	}

	public List<EditDef> editors() {
		return editors;
	}
}
