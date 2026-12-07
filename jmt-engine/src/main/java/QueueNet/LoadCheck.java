package QueueNet;

import java.util.ArrayList;
import java.util.List;
import java.util.ListIterator;

import NetStrategies.RoutingStrategy;
import NetStrategies.ServiceStrategies.ServiceTimeStrategy;
import NetStrategies.RoutingStrategies.ClassSwitchRoutingParameter;
import NetStrategies.RoutingStrategies.ClassSwitchRoutingStrategy;
import NetStrategies.RoutingStrategies.EmpiricalStrategy;
import NetStrategies.RoutingStrategies.RandomStrategy;
import NetStrategies.ServiceStrategy;
import NodeSections.ClassSwitch;
import NodeSections.Delay;
import NodeSections.Queue;
import NodeSections.RandomSource;
import NodeSections.Router;
import NodeSections.Server;
import NodeSections.ServiceTunnel;

/**
 * Pre-run check of a network with open classes only: solves the traffic equations
 * from the routing probabilities and returns the stations whose load is rho &gt;= 1,
 * a necessary condition for instability.
 * One-sided: any model feature that makes rho unreliable (see {@link #stationLoads})
 * makes the check return nothing, and rho &lt; 1 never means stable.
 */
public final class LoadCheck {

	/** A station whose load is at least 1. */
	public static final class Overload {
		public final String station;
		public final double rho;

		Overload(String station, double rho) {
			this.station = station;
			this.rho = rho;
		}
	}

	private LoadCheck() {
	}

	/** One-line warning for the most loaded station of a non-empty {@link #overloaded} result. */
	public static String describe(Overload worst) {
		return String.format("Station '%s' has load rho = %.2f (>= 1): the model is probably unstable and the simulation may not converge "
				+ "or may exhaust memory.", worst.station, worst.rho);
	}

	/** Stations with rho &gt;= 1, highest load first; empty when rho is not computable. */
	public static List<Overload> overloaded(QueueNetwork net) {
		List<Overload> result = new ArrayList<Overload>();
		try {
			double[] rho = stationLoads(net);
			if (rho == null) {
				return result;
			}
			NetNode[] nodes = net.getNodes().toArray();
			for (int n = 0; n < nodes.length; n++) {
				if (rho[n] >= 1) {
					result.add(new Overload(nodes[n].getName(), rho[n]));
				}
			}
		} catch (Exception e) {
			// shortcut: any unexpected model shape means "not computable", stay silent
			result.clear();
		}
		result.sort((a, b) -> Double.compare(b.rho, a.rho));
		return result;
	}

	/** Load of every node (0 for nodes without a server), or null when not computable. */
	static double[] stationLoads(QueueNetwork net) throws Exception {
		NetNode[] nodes = net.getNodes().toArray();
		JobClass[] classes = net.getJobClasses().toArray();
		int N = nodes.length, C = classes.length, K = N * C;
		for (JobClass c : classes) {
			if (c.getType() != JobClass.OPEN_CLASS) {
				return null; // closed or mixed
			}
		}
		double[][] a = new double[K][K + 1]; // (I - P^T) x = e, augmented
		for (int k = 0; k < K; k++) {
			a[k][k] = 1;
		}
		for (int n = 0; n < N; n++) {
			NetNode node = nodes[n];
			if (node.isSink()) {
				continue;
			}
			NodeSection in = node.getSection(NodeSection.INPUT);
			NodeSection svc = node.getSection(NodeSection.SERVICE);
			NodeSection out = node.getSection(NodeSection.OUTPUT);
			if (in instanceof RandomSource) {
				ServiceStrategy[] arr = ((RandomSource) in).getStrategies();
				for (int c = 0; c < C; c++) {
					if (arr[c] instanceof ServiceTimeStrategy) {
						a[n * C + c][K] += 1.0 / arr[c].expect(in, classes[c]);
					} else if (arr[c] != null && !(arr[c] instanceof NetStrategies.ServiceStrategies.DisabledServiceTimeStrategy)) {
						return null;
					}
				}
			} else if (in instanceof Queue) {
				if (!((Queue) in).isInfinite()) {
					return null; // finite capacity: blocking or drop
				}
			} else {
				return null;
			}
			Float[][] sw = null;
			if (svc instanceof ClassSwitch) {
				sw = ((ClassSwitch) svc).getMatrix();
			} else if (!(svc instanceof Server && svc.getClass() == Server.class) && !(svc instanceof Delay)
					&& !(svc instanceof ServiceTunnel)) {
				return null; // fork, join, polling, PS, semaphore, ...
			}
			if (!(out instanceof Router)) {
				return null;
			}
			RoutingStrategy[] routes = ((Router) out).getRoutingStrategies();
			NetNode[] outs = node.getOutputNodes().toArray();
			for (int d = 0; d < C; d++) {
				for (int c = 0; c < C; c++) { // c = class after the (optional) class switch
					double pSwitch = sw == null ? (c == d ? 1 : 0) : sw[d][c];
					if (pSwitch == 0) {
						continue;
					}
					RoutingStrategy r = routes[c];
					if (r instanceof EmpiricalStrategy) {
						String[] names = ((EmpiricalStrategy) r).getNodeNames();
						double[] p = ((EmpiricalStrategy) r).getProbabilities();
						for (int i = 0; i < names.length; i++) {
							flow(a, nodes, C, n, d, indexOf(nodes, names[i]), c, pSwitch * p[i]);
						}
					} else if (r instanceof ClassSwitchRoutingStrategy) {
						for (ClassSwitchRoutingParameter s : ((ClassSwitchRoutingStrategy) r).getStations()) {
							flow(a, nodes, C, n, d, indexOf(nodes, s.getDestNode()), indexOfClass(classes, s.getToClass()),
									pSwitch * s.getDestProbability());
						}
					} else if (r instanceof RandomStrategy) {
						for (NetNode o : outs) {
							flow(a, nodes, C, n, d, indexOf(nodes, o.getName()), c, pSwitch / outs.length);
						}
					} else if (r != null && !(r instanceof NetStrategies.RoutingStrategies.DisabledRoutingStrategy)) {
						return null; // state-dependent or otherwise not a fixed probability
					}
				}
			}
		}
		double[] x = solve(a, K);
		if (x == null) {
			return null;
		}
		double[] rho = new double[N];
		for (int n = 0; n < N; n++) {
			NodeSection svc = nodes[n].getSection(NodeSection.SERVICE);
			if (!(svc instanceof Server) || svc.getClass() != Server.class) {
				continue;
			}
			Server s = (Server) svc;
			if (s.getServerTypes().size() > 1) {
				return null;
			}
			ServiceStrategy[] st = s.getServiceStrategies();
			for (int c = 0; c < C; c++) {
				double lambda = x[n * C + c];
				if (lambda <= 1e-12) {
					continue;
				}
				if (!(st[c] instanceof ServiceTimeStrategy)) {
					return null; // load dependent, zero or disabled service with traffic
				}
				rho[n] += lambda * s.getServerRequired(c) * st[c].expect(svc, classes[c]) / s.getNumberOfServers();
			}
		}
		return rho;
	}

	/** Adds the transition (n,d) -> (m,c) with probability p to the system. */
	private static void flow(double[][] a, NetNode[] nodes, int C, int n, int d, int m, int c, double p) {
		a[m * C + c][n * C + d] -= p;
	}

	private static int indexOf(NetNode[] nodes, String name) {
		for (int i = 0; i < nodes.length; i++) {
			if (nodes[i].getName().equals(name)) {
				return i;
			}
		}
		throw new IllegalStateException("unknown node " + name);
	}

	private static int indexOfClass(JobClass[] classes, String name) {
		for (int i = 0; i < classes.length; i++) {
			if (classes[i].getName().equals(name)) {
				return i;
			}
		}
		throw new IllegalStateException("unknown class " + name);
	}

	/** Gauss-Jordan with partial pivoting; null if singular (flow trapped in a loop) or not finite. */
	private static double[] solve(double[][] a, int K) {
		for (int col = 0; col < K; col++) {
			int piv = col;
			for (int r = col + 1; r < K; r++) {
				if (Math.abs(a[r][col]) > Math.abs(a[piv][col])) {
					piv = r;
				}
			}
			if (Math.abs(a[piv][col]) < 1e-12) {
				return null;
			}
			double[] t = a[col];
			a[col] = a[piv];
			a[piv] = t;
			for (int r = 0; r < K; r++) {
				if (r != col && a[r][col] != 0) {
					double f = a[r][col] / a[col][col];
					for (int j = col; j <= K; j++) {
						a[r][j] -= f * a[col][j];
					}
				}
			}
		}
		double[] x = new double[K];
		for (int k = 0; k < K; k++) {
			x[k] = a[k][K] / a[k][k];
			if (Double.isNaN(x[k]) || Double.isInfinite(x[k]) || x[k] < -1e-9) {
				return null;
			}
		}
		return x;
	}
}
