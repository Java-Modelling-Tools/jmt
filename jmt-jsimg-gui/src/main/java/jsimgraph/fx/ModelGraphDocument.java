package jsimgraph.fx;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.ArrayList;
import java.util.List;

import common.CommonConstants;
import common.distributions.Distribution;
import common.distributions.Exponential;
import common.xml.HeadlessModelFileView;
import common.xml.ModelLoader;
import common.xml.XMLArchiver;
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

	/** Replaced on undo/redo, which reload the model from a snapshot. */
	JSimGraphModel model;
	private File file;
	private boolean dirty;
	private final Deque<byte[]> undoStack = new ArrayDeque<>();
	private final Deque<byte[]> redoStack = new ArrayDeque<>();
	private boolean inGesture;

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
		checkpoint();
		Object key = model.addStation(type);
		model.setStationPosition(key, new JMTPoint(x, y, false));
		dirty = true;
		return key;
	}

	@Override
	public void moveStation(Object key, double x, double y) {
		JMTPoint old = model.getStationPosition(key);
		if (old.getX() != x || old.getY() != y) {
			if (!inGesture) {
				checkpoint();
				inGesture = true;
			}
			model.setStationPosition(key, new JMTPoint(x, y, old.isRotate(), old.getAngle()));
			dirty = true;
		}
	}

	@Override
	public boolean connect(Object from, Object to) {
		if (model.areConnected(from, to)) {
			return true;
		}
		checkpoint();
		boolean ok = model.setConnected(from, to, true);
		dirty |= ok;
		return ok;
	}

	@Override
	public void disconnect(Object from, Object to) {
		checkpoint();
		model.setConnected(from, to, false);
		dirty = true;
	}

	@Override
	public void deleteStation(Object key) {
		checkpoint();
		model.deleteStation(key);
		dirty = true;
	}

	@Override
	public void renameStation(Object key, String name) {
		checkpoint();
		model.setStationName(key, name);
		dirty = true;
	}

	@Override
	public void addOpenClass(String name, double arrivalRate) {
		checkpoint();
		Exponential e = new Exponential();
		e.setMean(1 / arrivalRate);
		model.addClass(name, CommonConstants.CLASS_TYPE_OPEN, 0, 0.0, null, e);
		dirty = true;
	}

	private boolean hasService(Object key) {
		String t = model.getStationType(key);
		return t.equals(CommonConstants.STATION_TYPE_SERVER) || t.equals(CommonConstants.STATION_TYPE_DELAY);
	}

	private static double meanOf(Object distribution) {
		return distribution instanceof Distribution d ? d.getMean() : Double.NaN;
	}

	@Override
	public StationParams stationParams(Object key) {
		if (!hasService(key)) {
			return new StationParams(null, null);
		}
		Integer servers = model.getStationType(key).equals(CommonConstants.STATION_TYPE_SERVER) ? model.getStationNumberOfServers(key) : null;
		Double mean = null;
		for (Object c : model.getClassKeys()) {
			mean = meanOf(model.getServiceTimeDistribution(key, c));
			break; // one value for all classes; per-class service times are not editable yet
		}
		return new StationParams(servers, mean);
	}

	@Override
	public void setStationParams(Object key, StationParams p) {
		StationParams old = stationParams(key);
		if (p.equals(old)) {
			return;
		}
		checkpoint();
		if (p.servers() != null && !p.servers().equals(old.servers())) {
			model.setStationNumberOfServers(key, p.servers());
		}
		if (p.serviceMean() != null && !p.serviceMean().equals(old.serviceMean())) {
			for (Object c : model.getClassKeys()) {
				Exponential e = new Exponential();
				e.setMean(p.serviceMean());
				model.setServiceTimeDistribution(key, c, e);
			}
		}
		dirty = true;
	}

	@Override
	public List<ClassParams> classes() {
		List<ClassParams> out = new ArrayList<>();
		for (Object k : model.getClassKeys()) {
			boolean open = model.getClassType(k) == CommonConstants.CLASS_TYPE_OPEN;
			double mean = meanOf(model.getClassDistribution(k));
			Integer pop = model.getClassPopulation(k);
			out.add(new ClassParams(model.getClassName(k), open, mean > 0 ? 1 / mean : 0, pop == null ? 0 : pop));
		}
		return out;
	}

	@Override
	public void setClass(int index, ClassParams p) {
		Object k = model.getClassKeys().get(index);
		ClassParams old = classes().get(index);
		if (p.equals(old)) {
			return;
		}
		checkpoint();
		model.setClassName(k, p.name());
		if (p.open() != old.open()) {
			model.setClassType(k, p.open() ? CommonConstants.CLASS_TYPE_OPEN : CommonConstants.CLASS_TYPE_CLOSED);
			if (!p.open() && model.getClassRefStation(k) == null) {
				for (Object st : model.getStationKeys()) {
					if (model.getStationType(st).equals(CommonConstants.STATION_TYPE_SERVER)) {
						model.setClassRefStation(k, st);
						break;
					}
				}
			}
		}
		if (p.open() && p.rate() != old.rate()) {
			Exponential e = new Exponential();
			e.setMean(1 / p.rate());
			model.setClassDistribution(k, e);
		}
		if (!p.open()) {
			model.setClassPopulation(k, p.population());
		}
		dirty = true;
	}

	@Override
	public List<String> classNames() {
		List<String> out = new ArrayList<>();
		for (Object k : model.getClassKeys()) {
			out.add(model.getClassName(k));
		}
		return out;
	}

	@Override
	public void endGesture() {
		inGesture = false;
	}

	@Override
	public boolean canUndo() {
		return !undoStack.isEmpty();
	}

	@Override
	public boolean canRedo() {
		return !redoStack.isEmpty();
	}

	@Override
	public void undo() {
		if (!undoStack.isEmpty()) {
			redoStack.push(snapshot());
			restore(undoStack.pop());
		}
	}

	@Override
	public void redo() {
		if (!redoStack.isEmpty()) {
			undoStack.push(snapshot());
			restore(redoStack.pop());
		}
	}

	/** Saves the state before a change; a new change forgets the redo history. */
	private void checkpoint() {
		undoStack.push(snapshot());
		redoStack.clear();
	}

	private byte[] snapshot() {
		try {
			File f = File.createTempFile("jmt-undo", ".jsimg");
			try {
				XMLArchiver.saveModel(f, model);
				return Files.readAllBytes(f.toPath());
			} finally {
				f.delete();
			}
		} catch (IOException e) {
			throw new IllegalStateException("Cannot snapshot the model", e);
		}
	}

	private void restore(byte[] bytes) {
		try {
			File f = File.createTempFile("jmt-undo", ".jsimg");
			try {
				Files.write(f.toPath(), bytes);
				JSimGraphModel m = new JSimGraphModel(null);
				ModelLoader loader = new ModelLoader(ModelLoader.JMODEL, ModelLoader.JMODEL_SAVE, new HeadlessModelFileView());
				int state = loader.loadModel(m, null, f);
				if (state != ModelLoader.SUCCESS && state != ModelLoader.WARNING) {
					throw new IllegalStateException("Cannot restore the model: " + loader.getFailureMotivation());
				}
				model = m;
				dirty = true;
			} finally {
				f.delete();
			}
		} catch (IOException e) {
			throw new IllegalStateException("Cannot restore the model", e);
		}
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
