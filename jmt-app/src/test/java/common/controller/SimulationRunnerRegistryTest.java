package common.controller;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import common.definitions.CommonModel;
import common.definitions.ResultsModel;

/**
 * Issue #85: JMCH creates its simulation runner through SimulationRunnerFactory.Registry,
 * which is filled by a class in another module. With the full application classpath, creating
 * a runner must work from a cold start, exactly as AnimationPanel does it, with no entry point
 * having registered anything first.
 */
public class SimulationRunnerRegistryTest {

	@Test
	public void runnerCanBeCreatedFromColdRegistry() {
		CommonModel model = new CommonModel();
		model.setSimulationResults(new ResultsModel(model.getPollingInterval(), ";", "."));

		SimulationRunner runner = SimulationRunnerFactory.Registry.create(null, model);

		assertNotNull(runner);
		assertTrue(runner.getClass().getSimpleName().equals("DispatcherThread"));
	}
}
