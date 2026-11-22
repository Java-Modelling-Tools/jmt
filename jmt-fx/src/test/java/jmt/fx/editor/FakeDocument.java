package jmt.fx.editor;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** In-memory {@link GraphDocument}: refuses connections into a Source, like the real model. */
class FakeDocument implements GraphDocument {

	final List<Station> stations = new ArrayList<>();
	final List<Connection> connections = new ArrayList<>();
	boolean dirty;
	private int next = 1;

	Object add(String type, double x, double y) {
		Object key = "s" + next;
		stations.add(new Station(key, type + " " + next++, type, x, y));
		return key;
	}

	@Override
	public List<Station> stations() {
		return List.copyOf(stations);
	}

	@Override
	public List<Connection> connections() {
		return List.copyOf(connections);
	}

	@Override
	public List<String> stationTypes() {
		return List.of("Source", "Server", "Sink");
	}

	@Override
	public Object addStation(String type, double x, double y) {
		dirty = true;
		return add(type, x, y);
	}

	@Override
	public void moveStation(Object key, double x, double y) {
		for (int i = 0; i < stations.size(); i++) {
			Station s = stations.get(i);
			if (s.key().equals(key)) {
				stations.set(i, new Station(key, s.name(), s.type(), x, y));
				dirty = true;
			}
		}
	}

	@Override
	public boolean connect(Object from, Object to) {
		boolean toSource = stations.stream().anyMatch(s -> s.key().equals(to) && s.type().equals("Source"));
		if (toSource) {
			return false;
		}
		connections.add(new Connection(from, to));
		dirty = true;
		return true;
	}

	@Override
	public void disconnect(Object from, Object to) {
		connections.remove(new Connection(from, to));
		dirty = true;
	}

	@Override
	public void deleteStation(Object key) {
		stations.removeIf(s -> s.key().equals(key));
		connections.removeIf(c -> c.from().equals(key) || c.to().equals(key));
		dirty = true;
	}

	@Override
	public boolean isDirty() {
		return dirty;
	}

	@Override
	public File file() {
		return null;
	}
}
