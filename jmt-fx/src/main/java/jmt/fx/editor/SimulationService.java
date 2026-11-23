package jmt.fx.editor;

import java.util.List;

/** Runs a simulation of a document and returns its performance indices. Blocking: call it off the UI thread. */
public interface SimulationService {

	/** One performance index with its confidence interval; {@code className} is empty for station-wide indices. */
	record Measure(String type, String station, String className, double mean, double lower, double upper, boolean successful, double alfa,
			double precision, long samples) {

		/** A measure without the precision details (NaN, NaN, 0). */
		public Measure(String type, String station, String className, double mean, double lower, double upper, boolean successful) {
			this(type, station, className, mean, lower, upper, successful, Double.NaN, Double.NaN, 0);
		}
	}

	/**
	 * @param maxSeconds stop after this long even if the precision was not reached
	 * @throws Exception with a message the user can read, e.g. when the model is incomplete
	 */
	List<Measure> run(GraphDocument document, int maxSeconds) throws Exception;

	/** Stops a running {@link #run} from another thread; that call then fails with an exception. Does nothing when idle. */
	default void cancel() {
	}
}
