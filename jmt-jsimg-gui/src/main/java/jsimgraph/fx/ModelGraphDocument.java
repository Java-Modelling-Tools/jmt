package jsimgraph.fx;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import common.CommonConstants;
import jmt.fx.editor.GraphDocument;
import jsimgraph.definitions.JMTPoint;
import jsimgraph.definitions.JSimGraphModel;

/** A JSIMgraph model seen as a {@link GraphDocument}: stations with positions, and the connections between them. */
public final class ModelGraphDocument implements GraphDocument {

	/** Palette order; the types {@code JSimGraphModel.addStation} accepts. */
	static final List<String> TYPES = List.of(CommonConstants.STATION_TYPE_SOURCE, CommonConstants.STATION_TYPE_SINK,
			CommonConstants.STATION_TYPE_TERMINAL, CommonConstants.STATION_TYPE_ROUTER, CommonConstants.STATION_TYPE_DELAY,
			CommonConstants.STATION_TYPE_SERVER, CommonConstants.STATION_TYPE_FORK, CommonConstants.STATION_TYPE_JOIN,
			CommonConstants.STATION_TYPE_LOGGER, CommonConstants.STATION_TYPE_CLASSSWITCH, CommonConstants.STATION_TYPE_SEMAPHORE,
			CommonConstants.STATION_TYPE_SCALER, CommonConstants.STATION_TYPE_PLACE, CommonConstants.STATION_TYPE_TRANSITION);

	final JSimGraphModel model;
	private File file;
	private boolean dirty;

	ModelGraphDocument(JSimGraphModel model, File file) {
		this.model = model;
		this.file = file;
		placeUnpositionedStations();
	}

	/** Models made elsewhere may have stations without a position: lay them out on a grid so they are visible. */
	private void placeUnpositionedStations() {
		int i = 0;
		for (Object k : model.getStationKeys()) {
			if (model.getStationPosition(k) == null) {
				model.setStationPosition(k, new JMTPoint(40 + (i % 6) * 130, 40 + (i / 6) * 110, false));
			}
			i++;
		}
	}

	@Override
	public List<Station> stations() {
		List<Station> out = new ArrayList<>();
		for (Object k : model.getStationKeys()) {
			JMTPoint p = model.getStationPosition(k);
			out.add(new Station(k, model.getStationName(k), model.getStationType(k), p.getX(), p.getY()));
		}
		return out;
	}

	@Override
	public List<Connection> connections() {
		List<Connection> out = new ArrayList<>();
		for (Object k : model.getStationKeys()) {
			for (Object to : model.getForwardConnections(k)) {
				out.add(new Connection(k, to));
			}
		}
		return out;
	}

	@Override
	public List<String> stationTypes() {
		return TYPES;
	}

	@Override
	public Object addStation(String type, double x, double y) {
		Object key = model.addStation(type);
		model.setStationPosition(key, new JMTPoint(x, y, false));
		dirty = true;
		return key;
	}

	@Override
	public void moveStation(Object key, double x, double y) {
		JMTPoint old = model.getStationPosition(key);
		if (old.getX() != x || old.getY() != y) {
			model.setStationPosition(key, new JMTPoint(x, y, old.isRotate(), old.getAngle()));
			dirty = true;
		}
	}

	@Override
	public boolean connect(Object from, Object to) {
		if (model.areConnected(from, to)) {
			return true;
		}
		boolean ok = model.setConnected(from, to, true);
		dirty |= ok;
		return ok;
	}

	@Override
	public void disconnect(Object from, Object to) {
		model.setConnected(from, to, false);
		dirty = true;
	}

	@Override
	public void deleteStation(Object key) {
		model.deleteStation(key);
		dirty = true;
	}

	@Override
	public boolean isDirty() {
		return dirty;
	}

	@Override
	public File file() {
		return file;
	}

	void saved(File f) {
		file = f;
		dirty = false;
	}
}
