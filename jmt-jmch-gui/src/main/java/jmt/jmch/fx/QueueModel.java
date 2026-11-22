package jmt.jmch.fx;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The queue behind the JMCH animation: jobs arrive at a source, are routed to one or three stations (queue of five places plus
 * the servers; a job that finds the station full is dropped), are served with a scheduling policy and leave through the sink.
 * Time is virtual: {@link #step()} moves to the next arrival or completion.
 */
final class QueueModel {
	enum Policy { FCFS, LCFS, SJF, LJF, PS }

	enum Routing { NONE, RR, PROBABILITIES, JSQ }

	enum Kind { EXPONENTIAL, DETERMINISTIC, UNIFORM, HYPEREXPONENTIAL }

	/** A distribution given by its mean and, for the two non-exponential random ones, its coefficient of variation. */
	record Dist(Kind kind, double mean, double c) {
		double sample(Random r) {
			switch (kind) {
			case DETERMINISTIC:
				return mean;
			case UNIFORM: {
				double half = mean * c * Math.sqrt(3);
				return mean - half + 2 * half * r.nextDouble();
			}
			case HYPEREXPONENTIAL: {
				double p = 0.5 * (1 - Math.sqrt((c * c - 1) / (c * c + 1)));
				double rate = r.nextDouble() < p ? 2 * p / mean : 2 * (1 - p) / mean;
				return -Math.log(1 - r.nextDouble()) / rate;
			}
			default:
				return -Math.log(1 - r.nextDouble()) * mean;
			}
		}

		@Override
		public String toString() {
			return switch (kind) {
			case DETERMINISTIC -> "Deterministic";
			case UNIFORM -> "Uniform";
			case HYPEREXPONENTIAL -> "Hyperexponential";
			default -> "Exponential";
			};
		}
	}

	static final class Job {
		final int id;
		final double arrival, demand;
		double remaining, started = -1;
		Job(int id, double arrival, double demand) {
			this.id = id;
			this.arrival = arrival;
			this.demand = demand;
			this.remaining = demand;
		}
	}

	static final class Station {
		final List<Job> waiting = new ArrayList<>();
		final List<Job> serving = new ArrayList<>();
		int total() {
			return waiting.size() + serving.size();
		}
	}

	static final int QUEUE_PLACES = 5;

	final Policy policy;
	final Routing routing;
	final int servers;
	final double[] probabilities;
	final Dist interArrival, service;
	final int maxJobs;
	/** Jobs a station holds, waiting and in service; jobs arriving beyond it are dropped. */
	final int capacity;
	/** Time spent with 0, 1, 2... jobs in the (single) station, to compare with the Markov chain. */
	final List<Double> stateTime = new ArrayList<>();
	final List<Station> stations = new ArrayList<>();

	private final Random random;
	private double now, nextArrival;
	private int generated, completed, dropped, rr;
	private double responseSum, waitSum;
	/** Text describing the last event, for the animation to show. */
	String lastEvent = "";

	QueueModel(Policy policy, Routing routing, int servers, double[] probabilities, Dist interArrival, Dist service, int maxJobs, long seed) {
		this(policy, routing, servers, probabilities, interArrival, service, maxJobs, seed, 0);
	}

	/** @param capacity jobs a station can hold; 0 for the animation default (five places plus the servers) */
	QueueModel(Policy policy, Routing routing, int servers, double[] probabilities, Dist interArrival, Dist service, int maxJobs, long seed,
			int capacity) {
		this.policy = policy;
		this.routing = routing;
		this.servers = routing == Routing.NONE ? Math.max(1, servers) : 1;
		this.probabilities = probabilities;
		this.interArrival = interArrival;
		this.service = service;
		this.maxJobs = maxJobs;
		this.random = new Random(seed);
		this.capacity = capacity > 0 ? capacity : policy == Policy.PS ? Integer.MAX_VALUE : QUEUE_PLACES + this.servers;
		for (int i = 0; i < (routing == Routing.NONE ? 1 : 3); i++) {
			stations.add(new Station());
		}
		nextArrival = interArrival.sample(random);
	}

	double now() {
		return now;
	}

	int generated() {
		return generated;
	}

	int completed() {
		return completed;
	}

	int dropped() {
		return dropped;
	}

	boolean finished() {
		if (generated < maxJobs) {
			return false;
		}
		for (Station s : stations) {
			if (s.total() > 0) {
				return false;
			}
		}
		return true;
	}

	private double rate(Station s) {
		return s.serving.isEmpty() ? 0 : Math.min(1.0, (double) servers / s.serving.size());
	}

	/** Time of the next event, or infinity when there is none. */
	private double nextEventTime() {
		double t = generated < maxJobs ? nextArrival : Double.POSITIVE_INFINITY;
		for (Station s : stations) {
			double r = rate(s);
			for (Job j : s.serving) {
				t = Math.min(t, now + j.remaining / r);
			}
		}
		return t;
	}

	/** Moves to the next arrival or completion. Returns false when the system has finished. */
	boolean step() {
		double t = nextEventTime();
		if (Double.isInfinite(t)) {
			return false;
		}
		advanceTo(t);
		return true;
	}

	/** Processes every event up to {@code time} (the clock then stands at {@code time}). */
	void runUntil(double time) {
		while (true) {
			double t = nextEventTime();
			if (t > time) {
				break;
			}
			advanceTo(t);
		}
		double dt = time - now;
		if (dt > 0) {
			elapse(dt);
			now = time;
		}
	}

	private void elapse(double dt) {
		for (Station s : stations) {
			double r = rate(s);
			for (Job j : s.serving) {
				j.remaining = Math.max(0, j.remaining - dt * r);
			}
		}
		int n = stations.get(0).total();
		while (stateTime.size() <= n) {
			stateTime.add(0.0);
		}
		stateTime.set(n, stateTime.get(n) + dt);
	}

	private void advanceTo(double t) {
		elapse(t - now);
		now = t;
		// completions first, so a job leaving at the instant another arrives frees its place
		for (Station s : stations) {
			for (int i = 0; i < s.serving.size(); i++) {
				Job j = s.serving.get(i);
				if (j.remaining <= 1e-12) {
					s.serving.remove(i--);
					completed++;
					double response = now - j.arrival;
					responseSum += response;
					waitSum += response - j.demand;
					lastEvent = "Job " + j.id + " leaves";
					start(s);
				}
			}
		}
		if (generated < maxJobs && nextArrival <= now + 1e-12) {
			arrive();
			nextArrival = now + interArrival.sample(random);
		}
	}

	private void arrive() {
		Job job = new Job(++generated, now, service.sample(random));
		Station s = stations.get(route());
		if (s.total() >= capacity) {
			dropped++;
			lastEvent = "Job " + job.id + " dropped (the station is full)";
			return;
		}
		lastEvent = "Job " + job.id + " arrives";
		if (policy == Policy.PS) {
			job.started = now;
			s.serving.add(job);
		} else {
			s.waiting.add(job);
			start(s);
		}
	}

	private int route() {
		switch (routing) {
		case RR:
			return rr++ % 3;
		case PROBABILITIES: {
			double u = random.nextDouble(), acc = 0;
			for (int i = 0; i < 3; i++) {
				acc += probabilities[i];
				if (u < acc) {
					return i;
				}
			}
			return 2;
		}
		case JSQ: {
			int best = 0;
			for (int i = 1; i < 3; i++) {
				if (stations.get(i).total() < stations.get(best).total()) {
					best = i;
				}
			}
			return best;
		}
		default:
			return 0;
		}
	}

	private void start(Station s) {
		while (s.serving.size() < servers && !s.waiting.isEmpty()) {
			int pick = 0;
			for (int i = 1; i < s.waiting.size(); i++) {
				Job c = s.waiting.get(i), b = s.waiting.get(pick);
				boolean better = switch (policy) {
				case LCFS -> true;
				case SJF -> c.demand < b.demand;
				case LJF -> c.demand > b.demand;
				default -> false;
				};
				if (better) {
					pick = i;
				}
			}
			Job j = s.waiting.remove(pick);
			j.started = now;
			s.serving.add(j);
		}
	}

	// ---- measures, as the animation reports them

	/** Mean response time of the completed jobs. */
	double responseTime() {
		return completed == 0 ? 0 : responseSum / completed;
	}

	/** Mean time spent waiting before service. */
	double queueTime() {
		return completed == 0 ? 0 : waitSum / completed;
	}

	double throughput() {
		return now <= 0 ? 0 : completed / now;
	}

	/** Mean number of customers, by Little's law as the Swing animation computes it. */
	double customers() {
		return throughput() * responseTime();
	}
}
