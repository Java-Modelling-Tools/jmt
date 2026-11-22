package jmt.fx.editor;

import java.util.List;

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
	private Object selectedStation;
	private Connection selectedEdge;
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

	public Object selectedStation() {
		return selectedStation;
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
		Station hit = stationAt(x, y);
		switch (tool) {
			case SELECT:
				selectedStation = hit == null ? null : hit.key();
				selectedEdge = hit == null ? edgeAt(x, y) : null;
				if (hit != null) {
					dragging = hit.key();
					grabDx = x - hit.x();
					grabDy = y - hit.y();
				}
				break;
			case CONNECT:
				if (hit == null) {
					connectFrom = null;
					message = "Click the source station, then the target station";
				} else if (connectFrom == null) {
					connectFrom = hit.key();
					selectedStation = hit.key();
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
					selectedStation = doc.addStation(addType, Math.max(0, x - w / 2), Math.max(0, y - h / 2));
					selectedEdge = null;
					useSelect();
				}
				break;
			default:
				break;
		}
	}

	public void drag(double x, double y) {
		if (tool == Tool.SELECT && dragging != null) {
			doc.moveStation(dragging, Math.max(0, x - grabDx), Math.max(0, y - grabDy));
		}
	}

	public void release() {
		dragging = null;
		doc.endGesture();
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
		selectedStation = null;
		selectedEdge = null;
		connectFrom = null;
		dragging = null;
	}

	/** Deletes the selected station (with its connections) or connection. */
	/** Copies the selected station, with its parameters, next to it; the copy becomes the selection. */
	public void duplicateSelection() {
		Station s = selectedStation == null ? null : find(selectedStation);
		if (s != null) {
			Object copy = doc.addStation(s.type(), s.x() + 30, s.y() + 30);
			doc.setStationParams(copy, doc.stationParams(s.key()));
			selectedStation = copy;
			selectedEdge = null;
		}
	}

	public void deleteSelection() {
		if (selectedStation != null) {
			doc.deleteStation(selectedStation);
			selectedStation = null;
			connectFrom = null;
		} else if (selectedEdge != null) {
			doc.disconnect(selectedEdge.from(), selectedEdge.to());
			selectedEdge = null;
		}
	}
}
