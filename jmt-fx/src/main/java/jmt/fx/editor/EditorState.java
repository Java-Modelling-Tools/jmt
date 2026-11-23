package jmt.fx.editor;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import jmt.fx.editor.GraphDocument.Connection;
import jmt.fx.editor.GraphDocument.Station;

/**
 * The editing interaction of the graph editor, with no JavaFX: which tool is active, what is selected, and
 * what a press, drag and release do to the document. The canvas only forwards mouse positions and draws.
 */
public final class EditorState {

	public enum Tool { SELECT, CONNECT, ADD }

	private static final double EDGE_HIT_DISTANCE = 6;

	private final GraphDocument doc;
	private Tool tool = Tool.SELECT;
	private String addType;
	/** The selected stations in selection order; {@link #selectedStation()} is the last one. */
	private final Set<Object> selection = new LinkedHashSet<>();
	private Connection selectedEdge;
	/** Rubber band being dragged as {x1, y1, x2, y2}, or null. */
	private double[] marquee;
	private double lastX, lastY;
	private Object connectFrom;
	private Object dragging;
	private double grabDx, grabDy;
	private String message = "";

	public EditorState(GraphDocument doc) {
		this.doc = doc;
	}

	public Tool tool() {
		return tool;
	}

	/** The most recently selected station, or null. */
	public Object selectedStation() {
		Object last = null;
		for (Object k : selection) {
			last = k;
		}
		return last;
	}

	public Set<Object> selectedStations() {
		return java.util.Collections.unmodifiableSet(selection);
	}

	public double[] marquee() {
		return marquee;
	}

	public Connection selectedEdge() {
		return selectedEdge;
	}

	/** The station a connection is being drawn from, or null. */
	public Object connectFrom() {
		return connectFrom;
	}

	/** A hint or refusal to show in the status line. */
	public String message() {
		return message;
	}

	public void useSelect() {
		tool = Tool.SELECT;
		connectFrom = null;
		message = "";
	}

	public void useConnect() {
		tool = Tool.CONNECT;
		connectFrom = null;
		message = "Click the source station, then the target station";
	}

	public void useAdd(String type) {
		tool = Tool.ADD;
		addType = type;
		connectFrom = null;
		message = "Click on the canvas to place a " + type;
	}

	// ---- geometry

	/** The topmost station containing the point, or null. */
	public Station stationAt(double x, double y) {
		List<Station> all = doc.stations();
		for (int i = all.size() - 1; i >= 0; i--) {
			Station s = all.get(i);
			if (x >= s.x() && x <= s.x() + StationShapes.width(s.type()) && y >= s.y() && y <= s.y() + StationShapes.height(s.type())) {
				return s;
			}
		}
		return null;
	}

	private Station find(Object key) {
		for (Station s : doc.stations()) {
			if (s.key().equals(key)) {
				return s;
			}
		}
		return null;
	}

	/** The line of a connection from one station's border to the other's, as {x1, y1, x2, y2}. */
	public double[] edgeLine(Connection c) {
		Station a = find(c.from()), b = find(c.to());
		double ax = a.x() + StationShapes.width(a.type()) / 2, ay = a.y() + StationShapes.height(a.type()) / 2;
		double bx = b.x() + StationShapes.width(b.type()) / 2, by = b.y() + StationShapes.height(b.type()) / 2;
		double[] p1 = clip(ax, ay, bx, by, a), p2 = clip(bx, by, ax, ay, b);
		// two stations connected both ways: draw the two arrows side by side, not on top of each other
		boolean both = false;
		for (Connection o : doc.connections()) {
			both |= o.from().equals(c.to()) && o.to().equals(c.from());
		}
		if (both) {
			double dx = p2[0] - p1[0], dy = p2[1] - p1[1], len = Math.hypot(dx, dy);
			if (len > 0) {
				double ox = -dy / len * 7, oy = dx / len * 7;
				return new double[] { p1[0] + ox, p1[1] + oy, p2[0] + ox, p2[1] + oy };
			}
		}
		return new double[] { p1[0], p1[1], p2[0], p2[1] };
	}

	/** Where the segment from the station's centre towards (tx, ty) leaves its rectangle. */
	private static double[] clip(double cx, double cy, double tx, double ty, Station s) {
		double hw = StationShapes.width(s.type()) / 2, hh = StationShapes.height(s.type()) / 2;
		double dx = tx - cx, dy = ty - cy;
		if (dx == 0 && dy == 0) {
			return new double[] { cx, cy };
		}
		double t = Math.min(dx == 0 ? Double.MAX_VALUE : hw / Math.abs(dx), dy == 0 ? Double.MAX_VALUE : hh / Math.abs(dy));
		return new double[] { cx + dx * t, cy + dy * t };
	}

	private Connection edgeAt(double x, double y) {
		for (Connection c : doc.connections()) {
			double[] l = edgeLine(c);
			if (distanceToSegment(x, y, l[0], l[1], l[2], l[3]) <= EDGE_HIT_DISTANCE) {
				return c;
			}
		}
		return null;
	}

	static double distanceToSegment(double px, double py, double x1, double y1, double x2, double y2) {
		double dx = x2 - x1, dy = y2 - y1;
		double len2 = dx * dx + dy * dy;
		double t = len2 == 0 ? 0 : Math.max(0, Math.min(1, ((px - x1) * dx + (py - y1) * dy) / len2));
		return Math.hypot(px - (x1 + t * dx), py - (y1 + t * dy));
	}

	// ---- mouse

	public void press(double x, double y) {
		press(x, y, false);
	}

	/** @param additive shift/ctrl held: toggle the station under the pointer in the selection instead of replacing it */
	public void press(double x, double y, boolean additive) {
		Station hit = stationAt(x, y);
		switch (tool) {
			case SELECT:
				lastX = x;
				lastY = y;
				if (hit != null) {
					if (additive) {
						if (!selection.remove(hit.key())) {
							selection.add(hit.key());
						}
					} else if (!selection.contains(hit.key())) {
						selection.clear();
						selection.add(hit.key());
					}
					selectedEdge = null;
					dragging = selection.contains(hit.key()) ? hit.key() : null;
				} else {
					if (!additive) {
						selection.clear();
					}
					selectedEdge = additive ? null : edgeAt(x, y);
					if (selectedEdge == null) {
						marquee = new double[] { x, y, x, y };
					}
				}
				break;
			case CONNECT:
				if (hit == null) {
					connectFrom = null;
					message = "Click the source station, then the target station";
				} else if (connectFrom == null) {
					connectFrom = hit.key();
					selection.clear();
					selection.add(hit.key());
					message = "Now click the target station";
				} else if (hit.key().equals(connectFrom)) {
					message = "A station cannot be connected to itself";
				} else if (doc.connect(connectFrom, hit.key())) {
					message = "";
					connectFrom = null;
				} else {
					message = "These stations cannot be connected";
					connectFrom = null;
				}
				break;
			case ADD:
				if (hit == null) {
					double w = StationShapes.width(addType), h = StationShapes.height(addType);
					selection.clear();
						selection.add(doc.addStation(addType, Math.max(0, x - w / 2), Math.max(0, y - h / 2)));
					selectedEdge = null;
					useSelect();
				}
				break;
			default:
				break;
		}
	}

	public void drag(double x, double y) {
		if (tool != Tool.SELECT) {
			return;
		}
		if (marquee != null) {
			marquee[2] = x;
			marquee[3] = y;
		} else if (dragging != null) {
			// every selected station moves by the same amount, and none leaves the canvas
			double dx = x - lastX, dy = y - lastY;
			for (Station s : doc.stations()) {
				if (selection.contains(s.key())) {
					dx = Math.max(dx, -s.x());
					dy = Math.max(dy, -s.y());
				}
			}
			for (Station s : new ArrayList<>(doc.stations())) {
				if (selection.contains(s.key())) {
					doc.moveStation(s.key(), s.x() + dx, s.y() + dy);
				}
			}
			lastX += dx;
			lastY += dy;
		}
	}

	public void release() {
		if (marquee != null) {
			double x1 = Math.min(marquee[0], marquee[2]), x2 = Math.max(marquee[0], marquee[2]);
			double y1 = Math.min(marquee[1], marquee[3]), y2 = Math.max(marquee[1], marquee[3]);
			for (Station s : doc.stations()) {
				if (s.x() <= x2 && s.x() + StationShapes.width(s.type()) >= x1 && s.y() <= y2 && s.y() + StationShapes.height(s.type()) >= y1) {
					selection.add(s.key());
				}
			}
			marquee = null;
		}
		dragging = null;
		doc.endGesture();
	}

	private static final double REGION_PAD = 18;

	/** The rectangle of a blocking region, {x, y, w, h}: the box around its stations plus some margin; null when it has no station. */
	public double[] regionBounds(GraphDocument.Region r) {
		double x1 = Double.MAX_VALUE, y1 = Double.MAX_VALUE, x2 = -Double.MAX_VALUE, y2 = -Double.MAX_VALUE;
		for (Station s : doc.stations()) {
			if (r.stations().contains(s.key())) {
				x1 = Math.min(x1, s.x());
				y1 = Math.min(y1, s.y());
				x2 = Math.max(x2, s.x() + StationShapes.width(s.type()));
				y2 = Math.max(y2, s.y() + StationShapes.height(s.type()) + 16); // room for the station name
			}
		}
		return x1 > x2 ? null : new double[] { x1 - REGION_PAD, y1 - REGION_PAD, x2 - x1 + 2 * REGION_PAD, y2 - y1 + 2 * REGION_PAD };
	}

	/** The region whose rectangle contains the point, or null; the smallest one when they overlap. */
	public GraphDocument.Region regionAt(double x, double y) {
		GraphDocument.Region best = null;
		double bestArea = Double.MAX_VALUE;
		for (GraphDocument.Region r : doc.regions()) {
			double[] b = regionBounds(r);
			if (b != null && x >= b[0] && x <= b[0] + b[2] && y >= b[1] && y <= b[1] + b[3] && b[2] * b[3] < bestArea) {
				best = r;
				bestArea = b[2] * b[3];
			}
		}
		return best;
	}

	/** Puts the selected stations in a new blocking region. @return the region key, or null (with a message) when that is not possible */
	public Object regionFromSelection() {
		Object key = doc.addRegion(new ArrayList<>(selection));
		message = key == null ? (selection.isEmpty() ? "Select the stations first" : "These stations cannot be put in a blocking region") : "";
		return key;
	}

	/** Selects every station. */
	public void selectAll() {
		selection.clear();
		doc.stations().forEach(s -> selection.add(s.key()));
		selectedEdge = null;
	}

	// ---- commands

	public void rename(Object key, String name) {
		if (name != null && !name.isBlank()) {
			doc.renameStation(key, name.trim());
		}
	}

	public void undo() {
		if (doc.canUndo()) {
			doc.undo();
			clearSelection();
		}
	}

	public void redo() {
		if (doc.canRedo()) {
			doc.redo();
			clearSelection();
		}
	}

	/** Keys may be reissued by undo, so nothing stays selected. */
	private void clearSelection() {
		selection.clear();
		selectedEdge = null;
		connectFrom = null;
		dragging = null;
		marquee = null;
	}

	/** What copy keeps: the stations with their parameters, and the connections among them. */
	private record Clip(List<ClipStation> stations, List<int[]> links) {
	}

	private record ClipStation(String type, double x, double y, GraphDocument.StationParams params, List<GraphDocument.Dist> service) {
	}

	private Clip clip;

	public boolean hasCopy() {
		return clip != null;
	}

	/** Remembers the selected stations and the connections among them. */
	public void copySelection() {
		List<Station> chosen = new ArrayList<>();
		for (Station s : doc.stations()) {
			if (selection.contains(s.key())) {
				chosen.add(s);
			}
		}
		if (chosen.isEmpty()) {
			return;
		}
		List<ClipStation> stations = new ArrayList<>();
		for (Station s : chosen) {
			List<GraphDocument.Dist> service = new ArrayList<>();
			for (String cn : doc.classNames()) {
				service.add(doc.serviceDistribution(s.key(), cn));
			}
			stations.add(new ClipStation(s.type(), s.x(), s.y(), doc.stationParams(s.key()), service));
		}
		List<int[]> links = new ArrayList<>();
		for (Connection c : doc.connections()) {
			int a = indexOf(chosen, c.from()), b = indexOf(chosen, c.to());
			if (a >= 0 && b >= 0) {
				links.add(new int[] { a, b });
			}
		}
		clip = new Clip(stations, links);
	}

	private static int indexOf(List<Station> list, Object key) {
		for (int i = 0; i < list.size(); i++) {
			if (list.get(i).key().equals(key)) {
				return i;
			}
		}
		return -1;
	}

	/** Adds a copy of the remembered stations 30 px away from where they were, with their connections; the copies become the selection. */
	public void paste() {
		if (clip == null) {
			return;
		}
		List<Object> keys = new ArrayList<>();
		List<String> classes = doc.classNames();
		for (ClipStation c : clip.stations()) {
			Object k = doc.addStation(c.type(), c.x() + 30, c.y() + 30);
			doc.setStationParams(k, c.params());
			for (int i = 0; i < c.service().size() && i < classes.size(); i++) {
				if (c.service().get(i) != null) {
					doc.setServiceDistribution(k, classes.get(i), c.service().get(i));
				}
			}
			keys.add(k);
		}
		for (int[] l : clip.links()) {
			doc.connect(keys.get(l[0]), keys.get(l[1]));
		}
		selection.clear();
		selection.addAll(keys);
		selectedEdge = null;
		// the next paste lands further along instead of on top of this one
		clip = new Clip(clip.stations().stream().map(c -> new ClipStation(c.type(), c.x() + 30, c.y() + 30, c.params(), c.service())).toList(), clip.links());
	}

	/** Copies the selected stations next to themselves; the copies become the selection. */
	public void duplicateSelection() {
		Clip keep = clip;
		copySelection();
		paste();
		clip = keep;
	}

	/** Deletes the selected stations (with their connections) or the selected connection. */
	public void deleteSelection() {
		if (!selection.isEmpty()) {
			for (Object k : new ArrayList<>(selection)) {
				doc.deleteStation(k);
			}
			selection.clear();
			connectFrom = null;
		} else if (selectedEdge != null) {
			doc.disconnect(selectedEdge.from(), selectedEdge.to());
			selectedEdge = null;
		}
	}
}
