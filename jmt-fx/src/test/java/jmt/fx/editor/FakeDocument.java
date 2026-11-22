package jmt.fx.editor;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

/** In-memory {@link GraphDocument}: refuses connections into a Source, like the real model. */
class FakeDocument implements GraphDocument {

	final java.util.Map<String, Double> rates = new java.util.HashMap<>();

	final List<Station> stations = new ArrayList<>();
	final List<Connection> connections = new ArrayList<>();
	boolean dirty;
	final List<String> classes = new ArrayList<>();
	final List<List<Station>> undoStations = new ArrayList<>();
	final List<List<Station>> redoStations = new ArrayList<>();
	int gestures;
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
	public void renameStation(Object key, String name) {
		for (int i = 0; i < stations.size(); i++) {
			Station s = stations.get(i);
			if (s.key().equals(key)) {
				stations.set(i, new Station(key, name, s.type(), s.x(), s.y()));
				dirty = true;
			}
		}
	}

	@Override
	public void addOpenClass(String name, double arrivalRate) {
		classes.add(name);
		dirty = true;
	}

	@Override
	public List<String> classNames() {
		return List.copyOf(classes);
	}

	@Override
	public void endGesture() {
		gestures++;
	}

	/** Test hook: remember the current stations as the state to undo to. */
	void checkpoint() {
		undoStations.add(List.copyOf(stations));
	}

	@Override
	public boolean canUndo() {
		return !undoStations.isEmpty();
	}

	@Override
	public boolean canRedo() {
		return !redoStations.isEmpty();
	}

	@Override
	public void undo() {
		redoStations.add(List.copyOf(stations));
		stations.clear();
		stations.addAll(undoStations.remove(undoStations.size() - 1));
	}

	@Override
	public void redo() {
		undoStations.add(List.copyOf(stations));
		stations.clear();
		stations.addAll(redoStations.remove(redoStations.size() - 1));
	}

	@Override
	public boolean isDirty() {
		return dirty;
	}

	@Override
	public File file() {
		return null;
	}

	StationParams lastParams;

	@Override
	public StationParams stationParams(Object key) {
		return new StationParams(1, -1, "FCFS", List.of());
	}

	@Override
	public void setStationParams(Object key, StationParams params) {
		lastParams = params;
		dirty = true;
	}

	@Override
	public List<ClassParams> classes() {
		return classes.stream().map(n -> new ClassParams(n, true, rates.getOrDefault(n, 1.0), 0)).toList();
	}

	@Override
	public void setClass(int index, ClassParams params) {
		classes.set(index, params.name());
		rates.put(params.name(), params.rate());
		dirty = true;
	}

	@Override
	public Routing routing(Object key) {
		return new Routing("Random", List.of());
	}

	@Override
	public void setRouting(Object key, Routing routing) {
		dirty = true;
	}

	@Override
	public List<Index> indices() {
		return List.of();
	}

	@Override
	public void setIndices(List<Index> indices) {
		dirty = true;
	}

	@Override
	public SimSettings simSettings() {
		return new SimSettings(true, 0);
	}

	@Override
	public void setSimSettings(SimSettings settings) {
		dirty = true;
	}
}
