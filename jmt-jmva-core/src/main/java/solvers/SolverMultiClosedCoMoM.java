/**
 * Copyright (C) 2013, Giuliano Casale
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.

 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.

 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package solvers;

import javax.naming.OperationNotSupportedException;

import random.engine.RandomEngine;
import solvers.dataStructures.QNModel;
import solvers.dataStructures.QNModel.QueueType;
import solvers.exceptions.BTFMatrixErrorException;
import solvers.exceptions.InconsistentLinearSystemException;
import solvers.exceptions.InternalErrorException;
import solvers.queueingnet.CoMoMBTFSolver;
import solvers.queueingnet.QNSolver;

/**
 * Solves a multiclass closed model with the exact CoMoM (Class Oriented Method
 * of Moments) algorithm [Cas09], one of the exact solution techniques available
 * in JMVA for closed product form queueing networks.
 * <p>This class implements the API to allow use by other applications. One can
 * define the queueing network model details, call the solvers transparently
 * and, afterwards, read the results.
 *
 * @author Michail Makaronidis, 2010
 */
public class SolverMultiClosedCoMoM extends SolverMulti {

	/**
	 * Array containing population for each class
	 */
	protected int[] population;
	protected Integer scale = 100000;

	private static final int MAX_PERTURBATIONS = 10;

	/**
	 * Contains the queueing network model
	 */
	public QNModel qnm;
	/**
	 * Number of threads that the MoMSolver should use
	 */
	protected int nThreads;

	private RandomEngine engine = RandomEngine.makeDefault();

	/**
	 * Creates new MoMSolverDispatcher
	 * 
	 * @param stations   number of service centers
	 * @param classes    number of classes
	 * @param population array of class populations
	 */
	public SolverMultiClosedCoMoM(int classes, int stations, int[] population) {
		super(classes, stations);
		this.classes = classes;
		this.stations = stations;
		this.population = population;
	}

	/**
	 * Initializes the solver with the system parameters. It must be called before
	 * trying to solve the model.
	 * 
	 * @param t    array of the types (LD or LI) of service centers
	 * @param s    matrix of service times of the service centers
	 * @param v    array of visits to the service centers
	 * @param nThr The number of threads the solver should use
	 * @return True if the operation is completed with success
	 */
	public boolean input(int[] t, double[][][] s, double[][] v, int nThr) {
		if ((t.length > stations) || (s.length > stations) || (v.length > stations)) {
			// wrong input.
			return false;
		}
		nThreads = nThr;
		visits = new double[stations][classes];
		for (int i = 0; i < stations; i++) {
			System.arraycopy(v[i], 0, visits[i], 0, classes);
		}

		servTime = new double[stations][classes][1];
		for (int i = 0; i < stations; i++) {
			for (int r = 0; r < classes; r++) {
				servTime[i][r][0] = s[i][r][0] * scale;
			}
		}

		try {
			int M = 0, R = this.classes;
			double[] Z = new double[classes];
			for (int r = 0; r < R; r++) {
				Z[r] = 0;
			}

			// Discover delay times (think times)
			for (int i = 0; i < stations; i++) {
				if (t[i] == LI) {
					M++;
				} else if (t[i] == DELAY) {
					for (int r = 0; r < classes; r++) {
						Z[r] += (int) (servTime[i][r][0] * visits[i][r]);
					}
				} else {
					return false;
				}
			}
			// Now Z contains the delay times

			// Discover service demands
			double[][] D = new double[M][R];
			int mIndex = 0; // current queue
			for (int i = 0; i < stations; i++) {
				if (t[i] == LI) {
					for (int r = 0; r < classes; r++) {
						D[mIndex][r] = (int) (servTime[i][r][0] * visits[i][r]);
					}
					mIndex++;
				}
			}
			// Now D contains service demands

			// Create queue multiplicities array
			// All multiplicities are set to 1, as JMT does not seem to use queue
			// multiplicities
			// If this array is instantiated properly, the rest of the MoMSolver can support
			// them
			Integer[] multiplicities = new Integer[M];
			for (int m = 0; m < M; m++) {
				multiplicities[m] = 1;
			}

			// Transform population from int[] to Integer[]
			Integer[] N = new Integer[R];
			for (int r = 0; r < R; r++) {
				N[r] = population[r];
			}

			// Instantiate queueing network model
			qnm = new QNModel(R, M, t, N, Z, multiplicities, D);
		} catch (Exception ex) {
			ex.printStackTrace();
			// Return false if initialisation fails for any reason.
			return false;
		}
		return true;
	}

	/**
	 * Solves the system through the MoM algorithm. input(...) must have been called
	 * first.
	 *
	 */
	@Override
	public void solve() {
		QNModel original = qnm;
		Exception failure = null;
		// Identical stations make the linear system singular: retry with randomly perturbed demands
		for (int attempt = 0; attempt <= MAX_PERTURBATIONS; attempt++) {
			try {
				qnm = attempt == 0 ? original : perturb(original);
				QNSolver c = new CoMoMBTFSolver(qnm);
				c.computeNormalisingConstant();
				c.computePerformanceMeasures();
				failure = null;
				break;
			} catch (Exception e) {
				failure = e;
			}
		}
		if (failure != null) {
			throw new IllegalStateException("CoMoM could not solve this model. Please select another algorithm.", failure);
		}

		clsThroughput = qnm.getMeanThroughputsAsDoubles();
		queueLen = qnm.getMeanQueueLengthsAsDoubles();

		throughput = new double[stations][classes];
		utilization = new double[stations][classes];
		scThroughput = new double[stations];
		scUtilization = new double[stations];
		scResidTime = new double[stations];
		scQueueLen = new double[stations];
		double[][] clsQueueLen = new double[stations][classes];
		int shift = 0;
		for (int m = 0; m < stations; m++) {
			if (qnm.getQueueType(m) == QueueType.LI) {
				for (int r = 0; r < classes; r++) {
					throughput[m][r] = clsThroughput[r] * visits[m][r] * scale;
					utilization[m][r] = throughput[m][r] * servTime[m][r][0] / scale; // Umc=Xmc*Smc
					residenceTime[m][r] = queueLen[m - shift][r] / clsThroughput[r] / scale;
					clsQueueLen[m][r] = queueLen[m - shift][r];
				}
			} else if (qnm.getQueueType(m) == QueueType.DELAY) {
				shift = shift + 1;
				for (int r = 0; r < classes; r++) {
					throughput[m][r] = clsThroughput[r] * visits[m][r] * scale;
					utilization[m][r] = throughput[m][r] * servTime[m][r][0] / scale; // Umc=Xmc*Smc
					clsQueueLen[m][r] = utilization[m][r];
					residenceTime[m][r] = servTime[m][r][0] / scale;
				}
			}
			for (int r = 0; r < classes; r++) {
				scThroughput[m] += throughput[m][r];
				scUtilization[m] += utilization[m][r];
				scResidTime[m] += residenceTime[m][r];
				scQueueLen[m] += clsQueueLen[m][r];
			}
		}
		queueLen = clsQueueLen;

		// NEW
		// @author Stefano Omini
		// compute system parameters
		sysResponseTime = 0;
		sysNumJobs = 0;

		// for (c = 0; c < classes; c++) {
		// for (m = 0; m < stations; m++) {
		// clsRespTime[c] += residenceTime[m][c];
		// sysNumJobs += queueLen[m][c];
		// }
		// sysResponseTime += clsRespTime[c];
		// }

		sysThroughput = sysNumJobs / sysResponseTime;
		// end NEW
	}

	private QNModel perturb(QNModel model) throws InternalErrorException {
		double[][] D = new double[model.M][model.R];
		int[] T = new int[stations];
		double[] Z = new double[model.R];
		Integer[] mi = new Integer[model.M];
		Integer[] N = new Integer[model.R];
		for (int i = 0; i < stations; i++) {
			T[i] = model.getQueueType(i).ordinal();
		}
		for (int i = 0; i < model.M; i++) {
			mi[i] = model.getMultiplicitiesVector().get(i);
		}
		for (int r = 0; r < model.R; r++) {
			Z[r] = model.getDelay(r);
			N[r] = model.getPopulationVector().get(r);
			for (int i = 0; i < model.M; i++) {
				// i is a perturbation of 10^-6 magnitude
				D[i][r] = model.getDemand(i, r) + (i + 1) + (int) Math.round((int) 100 * engine.raw2());
			}
		}
		return new QNModel(model.R, model.M, T, N, Z, mi, D);
	}

	@Override
	public boolean hasSufficientProcessingCapacity() {
		// only closed class - no saturation problem
		return true;
	}

}
