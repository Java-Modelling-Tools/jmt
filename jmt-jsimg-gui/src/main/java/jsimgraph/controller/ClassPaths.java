package jsimgraph.controller;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import common.CommonConstants;
import common.definitions.CommonModel;
import common.definitions.ServerType;
import common.routingStrategies.ClassSwitchRouting;
import common.routingStrategies.DisabledRouting;
import common.routingStrategies.ProbabilityRouting;
import common.serviceStrategies.DisabledStrategy;

/**
 * Where the jobs of some classes can go: a weight in 0..1 for each edge they can follow
 * (the routing probability, or 0.5 when the strategy has no fixed probability) and the
 * stations where none of them can be served.
 */
public final class ClassPaths {

	private static final double UNKNOWN_WEIGHT = 0.5;

	private final boolean empty;
	private final Map<Object, Map<Object, Double>> weights = new HashMap<Object, Map<Object, Double>>();
	/** Per ticked class, in selection order, the weight of each edge it can follow. */
	private final Map<Object, Map<Object, Map<Object, Double>>> perClass = new java.util.LinkedHashMap<Object, Map<Object, Map<Object, Double>>>();
	private final Set<Object> served = new HashSet<Object>();

	private ClassPaths(boolean empty) {
		this.empty = empty;
	}

	/** The weight of the edge for the best of the selected classes, or null if none of them can use it. */
	public Double edgeWeight(Object sourceStationKey, Object targetStationKey) {
		Map<Object, Double> out = weights.get(sourceStationKey);
		return out == null ? null : out.get(targetStationKey);
	}

	/**
	 * The weight of the edge for each ticked class that can follow it, in the order the classes were ticked.
	 * A job that switched class on the way is still counted for the class that was ticked.
	 */
	public Map<Object, Double> edgeWeights(Object sourceStationKey, Object targetStationKey) {
		Map<Object, Double> result = new java.util.LinkedHashMap<Object, Double>();
		for (Map.Entry<Object, Map<Object, Map<Object, Double>>> e : perClass.entrySet()) {
			Map<Object, Double> out = e.getValue().get(sourceStationKey);
			Double w = out == null ? null : out.get(targetStationKey);
			if (w != null) {
				result.put(e.getKey(), w);
			}
		}
		return result;
	}

	/** True when classes are selected and none of them can be served at the station. */
	public boolean isShadowed(Object stationKey) {
		return !empty && !served.contains(stationKey);
	}

	public boolean isEmpty() {
		return empty;
	}

	public static ClassPaths compute(CommonModel model, Collection<Object> classKeys) {
		ClassPaths result = new ClassPaths(classKeys.isEmpty());
		for (Object cls : classKeys) {
			result.walk(model, cls, new HashSet<String>());
		}
		return result;
	}

	private void walk(CommonModel m, Object cls, Set<String> visited) {
		Deque<Object[]> todo = new ArrayDeque<Object[]>();
		if (m.getClassType(cls) == CommonConstants.CLASS_TYPE_CLOSED) {
			Object ref = m.getClassRefStation(cls);
			if (ref != null) {
				todo.add(new Object[] { ref, cls });
			}
		} else {
			for (Object source : m.getStationKeysSource()) {
				todo.add(new Object[] { source, cls });
			}
		}
		while (!todo.isEmpty()) {
			Object[] next = todo.poll();
			Object station = next[0];
			Object current = next[1];
			if (!visited.add(station + "/" + current)) {
				continue;
			}
			if (disabled(m, station, current)) {
				continue;
			}
			served.add(station);
			for (Object out : outClasses(m, station, current)) {
				follow(m, station, out, cls, todo);
			}
		}
	}

	/** A class switch node routes with the routing of the class it switches to. */
	private static Collection<Object> outClasses(CommonModel m, Object station, Object cls) {
		if (!CommonConstants.STATION_TYPE_CLASSSWITCH.equals(m.getStationType(station))) {
			return Collections.singletonList(cls);
		}
		List<Object> outs = new java.util.ArrayList<Object>();
		for (Object out : m.getClassKeys()) {
			if (m.getClassSwitchMatrix(station, cls, out) > 0) {
				outs.add(out);
			}
		}
		return outs;
	}

	private void follow(CommonModel m, Object station, Object cls, Object origin, Deque<Object[]> todo) {
		List<Object> targets = m.getForwardConnections(station);
		if (targets == null || targets.isEmpty()) {
			return;
		}
		Object routing = m.getRoutingStrategy(station, cls);
		for (Object target : targets) {
			double w;
			if (CommonConstants.STATION_TYPE_FORK.equals(m.getStationType(station))) {
				w = 1.0;
			} else if (routing instanceof DisabledRouting) {
				w = 0;
			} else if (routing instanceof ProbabilityRouting) {
				w = share(((ProbabilityRouting) routing).getValues(), target);
			} else if (routing instanceof ClassSwitchRouting) {
				w = share(((ClassSwitchRouting) routing).getValues(), target);
			} else {
				w = targets.size() == 1 ? 1.0 : UNKNOWN_WEIGHT;
			}
			if (w <= 0 || disabled(m, target, cls)) {
				continue;
			}
			Map<Object, Double> out = weights.get(station);
			if (out == null) {
				out = new HashMap<Object, Double>();
				weights.put(station, out);
			}
			Double old = out.get(target);
			out.put(target, old == null ? w : Math.max(old, w));
			Map<Object, Map<Object, Double>> mine = perClass.get(origin);
			if (mine == null) {
				mine = new HashMap<Object, Map<Object, Double>>();
				perClass.put(origin, mine);
			}
			Map<Object, Double> mineOut = mine.get(station);
			if (mineOut == null) {
				mineOut = new HashMap<Object, Double>();
				mine.put(station, mineOut);
			}
			Double mineOld = mineOut.get(target);
			mineOut.put(target, mineOld == null ? w : Math.max(mineOld, w));
			for (Object next : routing instanceof ClassSwitchRouting ? switchedTo((ClassSwitchRouting) routing, target, cls) : Collections.singletonList(cls)) {
				todo.add(new Object[] { target, next });
			}
		}
	}

	/** The classes a job becomes on the way to the target; unchanged if no switch is defined. */
	private static Collection<Object> switchedTo(ClassSwitchRouting routing, Object target, Object cls) {
		List<Object> outs = new java.util.ArrayList<Object>();
		Map<Object, Double> paths = routing.getOutPaths().get(target);
		if (paths != null) {
			for (Map.Entry<Object, Double> e : paths.entrySet()) {
				if (e.getValue() != null && e.getValue() > 0) {
					outs.add(e.getKey());
				}
			}
		}
		return outs.isEmpty() ? Collections.singletonList(cls) : outs;
	}

	/** The target's value over the sum of all values, 0 if the sum is 0. */
	private static double share(Map<Object, Double> values, Object target) {
		double sum = 0;
		for (Double v : values.values()) {
			sum += v == null ? 0 : v;
		}
		Double mine = values.get(target);
		return sum <= 0 || mine == null ? 0 : mine / sum;
	}

	/** Disabled service time at a queue; with several server types only if all are disabled. */
	private static boolean disabled(CommonModel m, Object station, Object cls) {
		String type = m.getStationType(station);
		if (!CommonConstants.STATION_TYPE_SERVER.equals(type) && !CommonConstants.STATION_TYPE_DELAY.equals(type)) {
			return false;
		}
		List<ServerType> servers = m.getServerTypes(station);
		if (servers == null || servers.isEmpty()) {
			return m.getServiceTimeDistribution(station, cls) instanceof DisabledStrategy;
		}
		for (ServerType server : servers) {
			Object key = m.getServerTypeKey(station, server.getName());
			if (!(m.getServiceTimeDistribution(station, cls, key) instanceof DisabledStrategy)) {
				return false;
			}
		}
		return true;
	}
}
