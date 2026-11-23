package jsimgraph.fx;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import common.CommonConstants;
import common.distributions.Distribution;
import common.routingStrategies.ProbabilityRouting;
import common.routingStrategies.RandomRouting;
import common.routingStrategies.RoundRobinRouting;
import common.routingStrategies.RoutingStrategy;
import common.routingStrategies.ShortestQueueLengthRouting;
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
			return new StationParams(null, null, null, List.of());
		}
		boolean server = model.getStationType(key).equals(CommonConstants.STATION_TYPE_SERVER);
		List<ClassMean> service = new ArrayList<>();
		String policy = null;
		for (Object c : model.getClassKeys()) {
			service.add(new ClassMean(model.getClassName(c), meanOf(model.getServiceTimeDistribution(key, c))));
			if (policy == null) {
				policy = model.getQueueStrategy(key, c);
			}
		}
		return new StationParams(server ? model.getStationNumberOfServers(key) : null, model.getStationQueueCapacity(key), policy, service);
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
		if (p.capacity() != null && !p.capacity().equals(old.capacity())) {
			model.setStationQueueCapacity(key, p.capacity());
		}
		List<Object> classes = new ArrayList<>(model.getClassKeys());
		for (int i = 0; i < classes.size(); i++) {
			Object c = classes.get(i);
			if (p.policy() != null && !p.policy().equals(old.policy())) {
				model.setQueueStrategy(key, c, p.policy());
			}
			if (i < p.service().size() && i < old.service().size() && p.service().get(i).mean() != old.service().get(i).mean()) {
				Exponential e = new Exponential();
				e.setMean(p.service().get(i).mean());
				model.setServiceTimeDistribution(key, c, e);
			}
		}
		dirty = true;
	}

	private static String strategyName(Object r) {
		String n = ((RoutingStrategy) r).getName();
		return n.startsWith("Join the Shortest Queue") ? ROUTING_STRATEGIES.get(3) : n;
	}

	@Override
	public Routing routing(Object key) {
		for (Object c : model.getClassKeys()) {
			return routingOf(key, c);
		}
		return null;
	}

	private Routing routingOf(Object key, Object c) {
		Object r = model.getRoutingStrategy(key, c);
		if (r == null) {
			return null;
		}
		List<RoutingTarget> targets = new ArrayList<>();
		for (Object to : model.getForwardConnections(key)) {
			Double v = r instanceof ProbabilityRouting pr ? pr.getValues().get(to) : null;
			targets.add(new RoutingTarget(to, model.getStationName(to), v == null ? 0 : v));
		}
		return new Routing(strategyName(r), targets);
	}

	@Override
	public Routing routing(Object key, String className) {
		return routingOf(key, classKey(className));
	}

	@Override
	public void setRouting(Object key, String className, Routing routing) {
		Object c = classKey(className);
		if (routing.equals(routingOf(key, c))) {
			return;
		}
		checkpoint();
		model.setRoutingStrategy(key, c, newStrategy(routing));
		dirty = true;
	}

	private static RoutingStrategy newStrategy(Routing routing) {
		return switch (routing.strategy()) {
			case "Round Robin" -> new RoundRobinRouting();
			case "Probabilities" -> {
				ProbabilityRouting pr = new ProbabilityRouting();
				for (RoutingTarget t : routing.targets()) {
					pr.getValues().put(t.key(), t.probability());
				}
				yield pr;
			}
			case "Join the Shortest Queue (JSQ)" -> new ShortestQueueLengthRouting();
			default -> new RandomRouting();
		};
	}

	@Override
	public void setRouting(Object key, Routing routing) {
		if (routing.equals(routing(key))) {
			return;
		}
		checkpoint();
		for (Object c : model.getClassKeys()) {
			model.setRoutingStrategy(key, c, newStrategy(routing));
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

	private Object stationByName(String name) {
		for (Object k : model.getStationKeys()) {
			if (model.getStationName(k).equals(name)) {
				return k;
			}
		}
		return null;
	}

	private Object classByName(String name) {
		for (Object k : model.getClassKeys()) {
			if (model.getClassName(k).equals(name)) {
				return k;
			}
		}
		return null;
	}

	@Override
	public List<Index> indices() {
		List<Index> out = new ArrayList<>();
		for (Object m : model.getMeasureKeys()) {
			Object st = model.getMeasureStation(m), c = model.getMeasureClass(m);
			out.add(new Index(model.getMeasureType(m), st == null ? "" : model.getStationName(st), c == null ? "" : model.getClassName(c)));
		}
		return out;
	}

	@Override
	public void setIndices(List<Index> indices) {
		if (indices.equals(indices())) {
			return;
		}
		checkpoint();
		for (Object m : new ArrayList<>(model.getMeasureKeys())) {
			model.removeMeasure(m);
		}
		for (Index i : indices) {
			model.addMeasure(i.type(), stationByName(i.station()), classByName(i.className()));
		}
		dirty = true;
	}

	@Override
	public SimSettings simSettings() {
		Long seed = model.getSimulationSeed();
		Boolean random = model.getUseRandomSeed();
		return new SimSettings(random == null || random, seed == null ? 0 : seed);
	}

	@Override
	public void setSimSettings(SimSettings s) {
		if (s.equals(simSettings())) {
			return;
		}
		checkpoint();
		model.setUseRandomSeed(s.randomSeed());
		model.setSimulationSeed(s.seed());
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

	private static boolean scalar(Distribution d) {
		for (int i = 0; i < d.getNumberOfParameters(); i++) {
			Class<?> c = d.getParameter(i).getValueClass();
			if (!(c == Double.class || c == Long.class || c == Integer.class || c == String.class)) {
				return false;
			}
		}
		return true;
	}

	@Override
	public List<String> distributionKinds() {
		List<String> kinds = new ArrayList<>();
		for (Distribution d : Distribution.findAll()) {
			if (scalar(d)) {
				kinds.add(d.getName());
			}
		}
		return kinds;
	}

	private static Dist describe(Distribution d) {
		List<DistParam> ps = new ArrayList<>();
		for (int i = 0; i < d.getNumberOfParameters(); i++) {
			Distribution.Parameter p = d.getParameter(i);
			ps.add(new DistParam(p.getName(), p.getDescription(), String.valueOf(p.getValue())));
		}
		return new Dist(d.getName(), ps);
	}

	@Override
	public Dist newDistribution(String kind) {
		for (Distribution d : Distribution.findAll()) {
			if (d.getName().equals(kind)) {
				return describe(d.clone());
			}
		}
		throw new IllegalArgumentException("Unknown distribution " + kind);
	}

	private static Distribution build(Dist dist) {
		for (Distribution d : Distribution.findAll()) {
			if (d.getName().equals(dist.kind())) {
				Distribution c = d.clone();
				for (DistParam p : dist.params()) {
					if (!c.getParameter(p.name()).setValue(p.value().trim())) {
						throw new IllegalArgumentException("Invalid value for " + p.label() + ": " + p.value());
					}
				}
				if (!c.checkValue()) {
					throw new IllegalArgumentException(c.getPrecondition() == null ? "The parameters are not valid for " + dist.kind() : c.getPrecondition());
				}
				return c;
			}
		}
		throw new IllegalArgumentException("Unknown distribution " + dist.kind());
	}

	private Object classKey(String name) {
		for (Object c : model.getClassKeys()) {
			if (model.getClassName(c).equals(name)) {
				return c;
			}
		}
		throw new IllegalArgumentException("Unknown class " + name);
	}

	@Override
	public String checkDistribution(Dist dist) {
		try {
			build(dist);
			return null;
		} catch (IllegalArgumentException e) {
			return e.getMessage();
		}
	}

	@Override
	public Dist serviceDistribution(Object station, String className) {
		return model.getServiceTimeDistribution(station, classKey(className)) instanceof Distribution d && scalar(d) ? describe(d) : null;
	}

	@Override
	public void setServiceDistribution(Object station, String className, Dist dist) {
		Distribution d = build(dist);
		if (dist.equals(serviceDistribution(station, className))) {
			return;
		}
		checkpoint();
		model.setServiceTimeDistribution(station, classKey(className), d);
		dirty = true;
	}

	@Override
	public Dist arrivalDistribution(String className) {
		Object k = classKey(className);
		return model.getClassType(k) == CommonConstants.CLASS_TYPE_OPEN && model.getClassDistribution(k) instanceof Distribution d && scalar(d) ? describe(d) : null;
	}

	@Override
	public void setArrivalDistribution(String className, Dist dist) {
		Distribution d = build(dist);
		if (dist.equals(arrivalDistribution(className))) {
			return;
		}
		checkpoint();
		model.setClassDistribution(classKey(className), d);
		dirty = true;
	}

	private static final List<String> SERVER_SCHEDULING = List.of(CommonConstants.STATION_QUEUE_STRATEGY_NON_PREEMPTIVE,
			CommonConstants.STATION_QUEUE_STRATEGY_NON_PREEMPTIVE_PRIORITY, CommonConstants.STATION_QUEUE_STRATEGY_PREEMPTIVE,
			CommonConstants.STATION_QUEUE_STRATEGY_PREEMPTIVE_PRIORITY, CommonConstants.STATION_QUEUE_STRATEGY_PSSERVER,
			CommonConstants.STATION_QUEUE_STRATEGY_PSSERVER_PRIORITY);

	@Override
	public List<String> schedulingPolicies(Object station) {
		return model.getStationType(station).equals(CommonConstants.STATION_TYPE_SERVER) ? SERVER_SCHEDULING : List.of();
	}

	@Override
	public String schedulingPolicy(Object station) {
		String p = model.getStationQueueStrategy(station);
		return SERVER_SCHEDULING.contains(p) ? p : null;
	}

	@Override
	public List<String> classPolicies(Object station, String scheduling) {
		return switch (scheduling) {
			case CommonConstants.STATION_QUEUE_STRATEGY_PSSERVER, CommonConstants.STATION_QUEUE_STRATEGY_PSSERVER_PRIORITY -> List.of(
					CommonConstants.QUEUE_STRATEGY_PS, CommonConstants.QUEUE_STRATEGY_DPS, CommonConstants.QUEUE_STRATEGY_GPS, CommonConstants.QUEUE_STRATEGY_QBPS);
			case CommonConstants.STATION_QUEUE_STRATEGY_PREEMPTIVE -> List.of(CommonConstants.QUEUE_STRATEGY_FCFS_PR,
					CommonConstants.QUEUE_STRATEGY_LCFS_PR, CommonConstants.QUEUE_STRATEGY_SRPT, CommonConstants.QUEUE_STRATEGY_EDF);
			case CommonConstants.STATION_QUEUE_STRATEGY_PREEMPTIVE_PRIORITY -> List.of(CommonConstants.QUEUE_STRATEGY_FCFS_PR,
					CommonConstants.QUEUE_STRATEGY_LCFS_PR, CommonConstants.QUEUE_STRATEGY_SRPT, CommonConstants.QUEUE_STRATEGY_EDF,
					CommonConstants.QUEUE_STRATEGY_TBS);
			default -> List.of(CommonConstants.QUEUE_STRATEGY_FCFS, CommonConstants.QUEUE_STRATEGY_LCFS, CommonConstants.QUEUE_STRATEGY_RAND,
					CommonConstants.QUEUE_STRATEGY_SJF, CommonConstants.QUEUE_STRATEGY_LJF, CommonConstants.QUEUE_STRATEGY_SEPT,
					CommonConstants.QUEUE_STRATEGY_LEPT, CommonConstants.QUEUE_STRATEGY_EDD);
		};
	}

	@Override
	public void setSchedulingPolicy(Object station, String policy) {
		if (policy.equals(schedulingPolicy(station))) {
			return;
		}
		checkpoint();
		model.setStationQueueStrategy(station, policy);
		List<String> allowed = classPolicies(station, policy);
		boolean plainPs = policy.equals(CommonConstants.STATION_QUEUE_STRATEGY_PSSERVER);
		for (Object c : model.getClassKeys()) {
			if (!allowed.contains(model.getQueueStrategy(station, c))) {
				model.setQueueStrategy(station, c, allowed.get(0));
				if (!plainPs) {
					model.setServiceWeight(station, c, common.Defaults.getAsDouble("serviceWeight"));
				}
			}
			model.updateBalkingParameter(station, c, policy);
		}
		dirty = true;
	}

	@Override
	public String classPolicy(Object station, String className) {
		return model.getQueueStrategy(station, classKey(className));
	}

	@Override
	public void setClassPolicy(Object station, String className, String policy) {
		Object c = classKey(className);
		if (policy.equals(model.getQueueStrategy(station, c))) {
			return;
		}
		checkpoint();
		model.setQueueStrategy(station, c, policy);
		dirty = true;
	}

	@Override
	public int classPriority(String className) {
		Integer p = model.getClassPriority(classKey(className));
		return p == null ? 0 : p;
	}

	@Override
	public void setClassPriority(String className, int priority) {
		if (priority == classPriority(className)) {
			return;
		}
		checkpoint();
		model.setClassPriority(classKey(className), priority);
		dirty = true;
	}

	@Override
	public List<String> exportToMva() {
		analytical.ExactModel output = new analytical.ExactModel();
		List<String> problems;
		try {
			problems = common.definitions.convertors.JSIMtoJMVAConvertor.convert(model, output);
		} catch (RuntimeException e) {
			throw new IllegalStateException("The model cannot be converted to JMVA: " + (e.getMessage() != null ? e.getMessage() : e), e);
		}
		jmva.fx.JmvaWindow.show(output);
		return problems == null ? List.of() : problems;
	}

	// ---- extra settings of the station types without a service or queue section

	private static Prop bool(String id, String label, boolean v) {
		return new Prop(id, label, "bool", String.valueOf(v));
	}

	private static int intOf(Map<String, String> v, String id, int min, String what) {
		try {
			int x = Integer.parseInt(v.get(id).trim());
			if (x >= min) {
				return x;
			}
		} catch (NumberFormatException e) {
			// falls through to the message
		}
		throw new IllegalArgumentException(what + " must be an integer, " + min + " or more.");
	}

	private static double realOf(Map<String, String> v, String id, double min, double max, String what) {
		try {
			double x = Double.parseDouble(v.get(id).trim());
			if (x >= min && x <= max) {
				return x;
			}
		} catch (NumberFormatException e) {
			// falls through to the message
		}
		throw new IllegalArgumentException(what + " must be a number between " + min + " and " + max + ".");
	}

	@Override
	public List<PropSheet> extraParams(Object key) {
		String type = model.getStationType(key);
		List<Prop> p = new ArrayList<>();
		switch (type) {
			case CommonConstants.STATION_TYPE_FORK -> {
				p.add(bool("fork.simplified", "Simplified fork (the same number of jobs on every outgoing link)", Boolean.TRUE.equals(model.getIsSimplifiedFork(key))));
				p.add(new Prop("fork.jobs", "Jobs per link", "int", String.valueOf(model.getStationNumberOfServers(key))));
				p.add(new Prop("fork.block", "Fork block (jobs forked together, -1 = none)", "int", String.valueOf(model.getForkBlock(key))));
				return List.of(new PropSheet("Fork", p));
			}
			case CommonConstants.STATION_TYPE_SEMAPHORE -> {
				for (Object c : model.getClassKeys()) {
					p.add(new Prop("sem." + model.getClassName(c), "Threshold, " + model.getClassName(c), "int", String.valueOf(model.getSemaphoreThreshold(key, c))));
				}
				return List.of(new PropSheet("Semaphore", p));
			}
			case CommonConstants.STATION_TYPE_CLASSSWITCH -> {
				for (Object in : model.getClassKeys()) {
					for (Object out : model.getClassKeys()) {
						p.add(new Prop("cs." + model.getClassName(in) + "." + model.getClassName(out),
								"Probability " + model.getClassName(in) + " \u2192 " + model.getClassName(out), "real",
								String.valueOf(model.getClassSwitchMatrix(key, in, out))));
					}
				}
				return List.of(new PropSheet("Class switch matrix", p));
			}
			case CommonConstants.STATION_TYPE_LOGGER -> {
				log.LoggerParameters lp = model.getLoggingParameters(key);
				p.add(new Prop("log.name", "File name", "text", lp.name));
				p.add(new Prop("log.path", "Path", "text", lp.path));
				p.add(bool("log.exec", "Execution timestamp", Boolean.TRUE.equals(lp.boolExecTimestamp)));
				p.add(bool("log.loggername", "Logger name", Boolean.TRUE.equals(lp.boolLoggername)));
				p.add(bool("log.timestamp", "Timestamp", Boolean.TRUE.equals(lp.boolTimeStamp)));
				p.add(bool("log.jobid", "Job id", Boolean.TRUE.equals(lp.boolJobID)));
				p.add(bool("log.jobclass", "Job class", Boolean.TRUE.equals(lp.boolJobClass)));
				p.add(bool("log.sameclass", "Time since the previous job of the same class", Boolean.TRUE.equals(lp.boolTimeSameClass)));
				p.add(bool("log.anyclass", "Time since the previous job of any class", Boolean.TRUE.equals(lp.boolTimeAnyClass)));
				return List.of(new PropSheet("Logger", p));
			}
			case CommonConstants.STATION_TYPE_PLACE -> {
				p.add(new Prop("place.cap", "Max number of jobs in the place (-1 = infinite)", "int", String.valueOf(model.getStationQueueCapacity(key))));
				for (Object c : model.getClassKeys()) {
					String cn = model.getClassName(c);
					p.add(new Prop("place.cap." + cn, "Capacity, " + cn + " (-1 = infinite)", "int", String.valueOf(model.getQueueCapacity(key, c))));
					p.add(new Prop("place.policy." + cn, "Queue policy, " + cn, choice(placePolicies()), model.getQueueStrategy(key, c)));
					p.add(new Prop("place.drop." + cn, "Drop rule, " + cn, choice(placeDropRules()), model.getDropRule(key, c)));
				}
				return List.of(new PropSheet("Storage", p));
			}
			case CommonConstants.STATION_TYPE_TRANSITION -> {
				List<PropSheet> sheets = new ArrayList<>();
				for (int i = 0; i < model.getTransitionModeListSize(key); i++) {
					List<Prop> m = new ArrayList<>();
					m.add(new Prop("mode." + i + ".name", "Mode name", "text", model.getTransitionModeName(key, i)));
					m.add(new Prop("mode." + i + ".priority", "Firing priority", "int", String.valueOf(model.getFiringPriority(key, i))));
					m.add(new Prop("mode." + i + ".weight", "Firing weight", "real", String.valueOf(model.getFiringWeight(key, i))));
					for (Object place : model.getBackwardConnectedPlaces(key)) {
						for (Object c : model.getClassKeys()) {
							String at = model.getStationName(place) + ", " + model.getClassName(c);
							m.add(new Prop("mode." + i + ".enable." + model.getStationName(place) + "." + model.getClassName(c), "Enabling condition, " + at, "int",
									String.valueOf(model.getEnablingCondition(key, i, place, c))));
							m.add(new Prop("mode." + i + ".inhibit." + model.getStationName(place) + "." + model.getClassName(c), "Inhibiting condition, " + at, "int",
									String.valueOf(model.getInhibitingCondition(key, i, place, c))));
						}
					}
					for (Object out : model.getForwardConnections(key)) {
						for (Object c : model.getClassKeys()) {
							m.add(new Prop("mode." + i + ".out." + model.getStationName(out) + "." + model.getClassName(c),
									"Firing outcome, " + model.getStationName(out) + ", " + model.getClassName(c), "int",
									String.valueOf(model.getFiringOutcome(key, i, out, c))));
						}
					}
					sheets.add(new PropSheet("Mode " + model.getTransitionModeName(key, i), m));
				}
				return sheets;
			}
			default -> {
				return List.of();
			}
		}
	}

	@Override
	public void setExtraParams(Object key, Map<String, String> v) {
		String type = model.getStationType(key);
		Map<String, String> current = new java.util.HashMap<>();
		extraParams(key).forEach(sheet -> sheet.props().forEach(pr -> current.put(pr.id(), pr.value())));
		if (current.equals(v)) {
			return;
		}
		// everything is parsed before anything is written, so an invalid value changes nothing
		Runnable apply;
		switch (type) {
			case CommonConstants.STATION_TYPE_FORK -> {
				boolean simplified = Boolean.parseBoolean(v.get("fork.simplified"));
				int jobs = intOf(v, "fork.jobs", 1, "Jobs per link");
				int block = intOf(v, "fork.block", -1, "The fork block (-1 for none)");
				if (block == 0) {
					throw new IllegalArgumentException("The fork block must be -1 (none) or 1 or more.");
				}
				apply = () -> {
					model.setIsSimplifiedFork(key, simplified);
					model.setStationNumberOfServers(key, jobs);
					model.setForkBlock(key, block);
				};
			}
			case CommonConstants.STATION_TYPE_SEMAPHORE -> {
				Map<Object, Integer> t = new java.util.LinkedHashMap<>();
				for (Object c : model.getClassKeys()) {
					t.put(c, intOf(v, "sem." + model.getClassName(c), 1, "The threshold of " + model.getClassName(c)));
				}
				apply = () -> t.forEach((c, x) -> model.setSemaphoreThreshold(key, c, x));
			}
			case CommonConstants.STATION_TYPE_CLASSSWITCH -> {
				Map<Object[], Float> cells = new java.util.LinkedHashMap<>();
				for (Object in : model.getClassKeys()) {
					double sum = 0;
					for (Object out : model.getClassKeys()) {
						double x = realOf(v, "cs." + model.getClassName(in) + "." + model.getClassName(out), 0, 1, "A probability");
						sum += x;
						cells.put(new Object[] { in, out }, (float) x);
					}
					if (Math.abs(sum - 1) > 1e-6) {
						throw new IllegalArgumentException("The probabilities out of class " + model.getClassName(in) + " must sum to 1 (they sum to " + sum + ").");
					}
				}
				apply = () -> cells.forEach((k, x) -> model.setClassSwitchMatrix(key, k[0], k[1], x));
			}
			case CommonConstants.STATION_TYPE_LOGGER -> {
				log.LoggerParameters lp = (log.LoggerParameters) model.getLoggingParameters(key).clone();
				lp.name = v.get("log.name");
				lp.path = v.get("log.path");
				lp.boolExecTimestamp = Boolean.parseBoolean(v.get("log.exec"));
				lp.boolLoggername = Boolean.parseBoolean(v.get("log.loggername"));
				lp.boolTimeStamp = Boolean.parseBoolean(v.get("log.timestamp"));
				lp.boolJobID = Boolean.parseBoolean(v.get("log.jobid"));
				lp.boolJobClass = Boolean.parseBoolean(v.get("log.jobclass"));
				lp.boolTimeSameClass = Boolean.parseBoolean(v.get("log.sameclass"));
				lp.boolTimeAnyClass = Boolean.parseBoolean(v.get("log.anyclass"));
				apply = () -> model.setLoggingParameters(key, lp);
			}
			case CommonConstants.STATION_TYPE_PLACE -> {
				int cap = intOf(v, "place.cap", -1, "The place capacity (-1 for infinite)");
				if (cap == 0) {
					throw new IllegalArgumentException("The place capacity must be -1 (infinite) or 1 or more.");
				}
				List<Runnable> writes = new ArrayList<>();
				writes.add(() -> model.setStationQueueCapacity(key, cap));
				for (Object c : model.getClassKeys()) {
					String cn = model.getClassName(c);
					int ccap = intOf(v, "place.cap." + cn, -1, "The capacity of " + cn + " (-1 for infinite)");
					if (ccap == 0) {
						throw new IllegalArgumentException("The capacity of " + cn + " must be -1 (infinite) or 1 or more.");
					}
					String policy = v.get("place.policy." + cn), drop = v.get("place.drop." + cn);
					if (!placePolicies().contains(policy) || !placeDropRules().contains(drop)) {
						throw new IllegalArgumentException("Choose a queue policy and a drop rule for " + cn + ".");
					}
					writes.add(() -> {
						model.setQueueCapacity(key, c, ccap);
						model.setQueueStrategy(key, c, policy);
						model.setDropRule(key, c, drop);
					});
				}
				apply = () -> writes.forEach(Runnable::run);
			}
			case CommonConstants.STATION_TYPE_TRANSITION -> {
				List<Runnable> writes = new ArrayList<>();
				for (int i = 0; i < model.getTransitionModeListSize(key); i++) {
					final int mode = i;
					String name = v.get("mode." + i + ".name");
					if (name == null || name.isBlank()) {
						throw new IllegalArgumentException("A mode name cannot be empty.");
					}
					int priority = intOf(v, "mode." + i + ".priority", 0, "The firing priority");
					double weight = realOf(v, "mode." + i + ".weight", 0, Double.MAX_VALUE, "The firing weight");
					writes.add(() -> {
						model.setTransitionModeName(key, mode, name.trim());
						model.setFiringPriority(key, mode, priority);
						model.setFiringWeight(key, mode, weight);
					});
					for (Object place : model.getBackwardConnectedPlaces(key)) {
						for (Object c : model.getClassKeys()) {
							String at = model.getStationName(place) + "." + model.getClassName(c);
							int en = intOf(v, "mode." + i + ".enable." + at, 0, "An enabling condition");
							int inh = intOf(v, "mode." + i + ".inhibit." + at, 0, "An inhibiting condition");
							writes.add(() -> {
								model.setEnablingCondition(key, mode, place, c, en);
								model.setInhibitingCondition(key, mode, place, c, inh);
							});
						}
					}
					for (Object out : model.getForwardConnections(key)) {
						for (Object c : model.getClassKeys()) {
							int o = intOf(v, "mode." + i + ".out." + model.getStationName(out) + "." + model.getClassName(c), 0, "A firing outcome");
							writes.add(() -> model.setFiringOutcome(key, mode, out, c, o));
						}
					}
				}
				apply = () -> writes.forEach(Runnable::run);
			}
			default -> {
				return;
			}
		}
		checkpoint();
		apply.run();
		dirty = true;
	}

	// ---- blocking regions

	@Override
	public List<Region> regions() {
		List<Region> out = new ArrayList<>();
		for (Object r : model.getRegionKeys()) {
			List<ClassRegion> classes = new ArrayList<>();
			for (Object c : model.getClassKeys()) {
				Integer max = model.getRegionClassCustomerConstraint(r, c);
				Boolean drop = model.getRegionClassDropRule(r, c);
				classes.add(new ClassRegion(model.getClassName(c), max == null ? -1 : max, Boolean.TRUE.equals(drop)));
			}
			Integer max = model.getRegionCustomerConstraint(r);
			out.add(new Region(r, model.getRegionName(r), new ArrayList<>(model.getBlockingRegionStations(r)), max == null ? -1 : max, classes));
		}
		return out;
	}

	@Override
	public Object addRegion(List<Object> stations) {
		if (stations.isEmpty()) {
			return null;
		}
		checkpoint();
		Object key = model.addBlockingRegion();
		for (Object st : stations) {
			if (!model.canRegionStationBeAdded(key, st)) {
				model.deleteBlockingRegion(key);
				undoStack.pop(); // nothing changed after all
				return null;
			}
		}
		stations.forEach(st -> model.addRegionStation(key, st));
		dirty = true;
		return key;
	}

	@Override
	public void setRegion(Region r) {
		if (r.name() == null || r.name().isBlank()) {
			throw new IllegalArgumentException("The region name cannot be empty.");
		}
		if (r.maxJobs() == 0 || r.maxJobs() < -1) {
			throw new IllegalArgumentException("The region limit must be -1 (no limit) or 1 or more.");
		}
		for (ClassRegion c : r.classes()) {
			if (c.maxJobs() == 0 || c.maxJobs() < -1) {
				throw new IllegalArgumentException("The limit for " + c.className() + " must be -1 (no limit) or 1 or more.");
			}
		}
		if (r.equals(regions().stream().filter(x -> x.key().equals(r.key())).findFirst().orElse(null))) {
			return;
		}
		checkpoint();
		model.setRegionName(r.key(), r.name().trim());
		model.setRegionCustomerConstraint(r.key(), r.maxJobs());
		for (ClassRegion c : r.classes()) {
			Object ck = classKey(c.className());
			model.setRegionClassCustomerConstraint(r.key(), ck, c.maxJobs());
			model.setRegionClassDropRule(r.key(), ck, c.drop());
		}
		dirty = true;
	}

	@Override
	public void deleteRegion(Object key) {
		checkpoint();
		model.deleteBlockingRegion(key);
		dirty = true;
	}

	// ---- Place

	private static List<String> placePolicies() {
		return List.of(CommonConstants.QUEUE_STRATEGY_FCFS, CommonConstants.QUEUE_STRATEGY_LCFS, CommonConstants.QUEUE_STRATEGY_RAND);
	}

	private static List<String> placeDropRules() {
		return List.of(CommonConstants.FINITE_DROP, CommonConstants.FINITE_BLOCK, CommonConstants.FINITE_WAITING);
	}

	private static String choice(List<String> options) {
		return "choice:" + String.join("|", options);
	}
}
