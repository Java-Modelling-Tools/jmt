package jmt.fx.editor;

import java.io.File;
import java.util.List;

/** What the graph editor needs from a queueing-network model: stations with positions, connections, and edits. */
public interface GraphDocument {

	/** A station; {@code key} identifies it in the model, {@code x}/{@code y} is the top-left corner. */
	record Station(Object key, String name, String type, double x, double y) {
	}

	record Connection(Object from, Object to) {
	}

	List<Station> stations();

	List<Connection> connections();

	/** Station types the palette offers, in display order. */
	List<String> stationTypes();

	/** @return the key of the new station */
	Object addStation(String type, double x, double y);

	void moveStation(Object key, double x, double y);

	/** @return false when the model refuses the connection (for example, into a source) */
	boolean connect(Object from, Object to);

	void disconnect(Object from, Object to);

	void deleteStation(Object key);

	/** Renames a station; the model may adjust the name to keep it unique. */
	void renameStation(Object key, String name);

	/** Defines an open class with exponential arrivals; a model needs at least one class to be simulated. */
	void addOpenClass(String name, double arrivalRate);

	List<String> classNames();

	/** Mean of an exponential service time for one class. */
	record ClassMean(String className, double mean) {
	}

	/**
	 * Editable parameters of a station; a null field means it does not apply to that station type.
	 * {@code capacity} is -1 for an unbounded queue; {@code policy} is one of {@link #QUEUE_POLICIES}.
	 */
	record StationParams(Integer servers, Integer capacity, String policy, List<ClassMean> service) {
	}

	List<String> QUEUE_POLICIES = List.of("FCFS", "LCFS", "RAND");

	StationParams stationParams(Object key);

	/** Fields equal to the current ones are left untouched (so a non-exponential service time survives an unrelated edit). */
	void setStationParams(Object key, StationParams params);

	/** A station reachable from the one being edited, with its routing probability (used by the Probabilities strategy). */
	record RoutingTarget(Object key, String name, double probability) {
	}

	/** Routing out of a station, the same for every class. */
	record Routing(String strategy, List<RoutingTarget> targets) {
	}

	List<String> ROUTING_STRATEGIES = List.of("Random", "Round Robin", "Probabilities", "Join the Shortest Queue (JSQ)");

	/** @return null when the station has no routing section (a Sink) or the model has no class yet */
	Routing routing(Object key);

	void setRouting(Object key, Routing routing);

	/** Routing out of a station for one class; null when there is none. */
	default Routing routing(Object key, String className) {
		return routing(key);
	}

	/** Sets the routing of one class only, leaving the others as they are. */
	default void setRouting(Object key, String className, Routing routing) {
		setRouting(key, routing);
	}

	/** Editable parameters of a class; {@code rate} applies to open classes, {@code population} to closed ones. */
	record ClassParams(String name, boolean open, double rate, int population) {
	}

	List<ClassParams> classes();

	/** @param index position in {@link #classes()} */
	void setClass(int index, ClassParams params);

	/** A performance index to estimate: {@code station} is empty for network-wide indices, {@code className} empty for all classes. */
	record Index(String type, String station, String className) {
	}

	List<String> INDEX_TYPES = List.of("Number of Customers", "Queue Time", "Response Time", "Residence Time", "Throughput", "Utilization",
			"Arrival Rate", "Drop Rate", "System Number of Customers", "System Response Time", "System Throughput");

	List<Index> indices();

	void setIndices(List<Index> indices);

	record SimSettings(boolean randomSeed, long seed) {
	}

	SimSettings simSettings();

	void setSimSettings(SimSettings settings);

	/** One editable parameter of a distribution, with its value as text. */
	record DistParam(String name, String label, String value) {
	}

	/** A probability distribution with scalar parameters, e.g. {@code Erlang(lambda=0.8, k=4)}. */
	record Dist(String kind, List<DistParam> params) {
		public String summary() {
			StringBuilder b = new StringBuilder(kind);
			if (!params.isEmpty()) {
				b.append('(');
				for (int i = 0; i < params.size(); i++) {
					b.append(i == 0 ? "" : ", ").append(params.get(i).value());
				}
				b.append(')');
			}
			return b.toString();
		}
	}

	/** The distribution kinds the user can pick for service and interarrival times; empty when the document has no such support. */
	default List<String> distributionKinds() {
		return List.of();
	}

	/** A distribution of that kind with default parameters. */
	default Dist newDistribution(String kind) {
		throw new UnsupportedOperationException();
	}

	/** The station scheduling policies offered for a station (Swing's "Station queue policy"); empty when the station has none. */
	default List<String> schedulingPolicies(Object station) {
		return List.of();
	}

	default String schedulingPolicy(Object station) {
		return null;
	}

	/** The per-class queue policies allowed under a station scheduling policy. */
	default List<String> classPolicies(Object station, String schedulingPolicy) {
		return List.of();
	}

	/** Changes the scheduling policy; every class gets a policy valid under it (the first allowed one when its current one is not). */
	default void setSchedulingPolicy(Object station, String policy) {
		throw new UnsupportedOperationException();
	}

	default String classPolicy(Object station, String className) {
		return null;
	}

	default void setClassPolicy(Object station, String className, String policy) {
		throw new UnsupportedOperationException();
	}

	/** Priority of a class (0 = highest); used by the "(Priority)" scheduling policies. */
	default int classPriority(String className) {
		return 0;
	}

	default void setClassPriority(String className, int priority) {
		throw new UnsupportedOperationException();
	}

	/** How many jobs of one class a blocking region admits ({@code maxJobs} -1 = no limit) and whether it drops the ones it cannot admit. */
	record ClassRegion(String className, int maxJobs, boolean drop) {
	}

	/** A blocking region: a set of stations that together admit at most {@code maxJobs} jobs ({@code -1} = no limit). */
	record Region(Object key, String name, List<Object> stations, int maxJobs, List<ClassRegion> classes) {
	}

	default List<Region> regions() {
		return List.of();
	}

	/** Creates a region around the stations. @return its key, or null when a station cannot be in a region (a source, a sink) or is in another one */
	default Object addRegion(List<Object> stations) {
		return null;
	}

	/** Changes the name and limits of a region. @throws IllegalArgumentException with a readable message when a value is invalid */
	default void setRegion(Region region) {
		throw new UnsupportedOperationException();
	}

	default void deleteRegion(Object key) {
		throw new UnsupportedOperationException();
	}

	/** One extra station setting: {@code kind} is "int", "real", "bool", "text" or "choice:A|B|C" (one of the listed values); {@code value} is its text form ("true"/"false" for bool). */
	record Prop(String id, String label, String kind, String value) {
	}

	/** A group of extra settings shown as a tab of the station dialog (fork degree, semaphore thresholds, class-switch matrix, ...). */
	record PropSheet(String title, List<Prop> props) {
	}

	/** Settings of station types that the other station records do not cover; empty when there are none. */
	default List<PropSheet> extraParams(Object station) {
		return List.of();
	}

	/** @param values new value of each {@link Prop#id()} of {@link #extraParams}
	 *  @throws IllegalArgumentException with a readable message when a value is invalid; nothing is changed then */
	default void setExtraParams(Object station, java.util.Map<String, String> values) {
		throw new UnsupportedOperationException();
	}

	/**
	 * Converts the model for JMVA and opens it there; call on the UI thread.
	 * @return what the conversion could not keep (shown as a warning), empty when nothing was lost
	 * @throws IllegalStateException when the model cannot be converted at all
	 */
	default List<String> exportToMva() {
		throw new UnsupportedOperationException();
	}

	/** @return null when the distribution is valid, else why not */
	default String checkDistribution(Dist dist) {
		return null;
	}

	/** @return null when the station has no service time for that class or it is not a plain distribution */
	default Dist serviceDistribution(Object station, String className) {
		return null;
	}

	/** @throws IllegalArgumentException with a readable message when a value is invalid */
	default void setServiceDistribution(Object station, String className, Dist dist) {
		throw new UnsupportedOperationException();
	}

	/** Interarrival time of an open class; null for a closed class or a non-plain distribution. */
	default Dist arrivalDistribution(String className) {
		return null;
	}

	default void setArrivalDistribution(String className, Dist dist) {
		throw new UnsupportedOperationException();
	}

	/** Called when a mouse gesture ends, so that a drag counts as one undoable change. */
	void endGesture();

	boolean canUndo();

	boolean canRedo();

	/** Undoes the last change. Station keys may change, so callers must drop any key they hold. */
	void undo();

	void redo();

	boolean isDirty();

	/** The file this document was opened from or last saved to; null for a new one. */
	File file();
}
