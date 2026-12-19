package common.controller;

import static org.junit.Assert.assertNotNull;

import java.lang.reflect.Field;

import org.junit.Test;

/** Issue #85: the registry must fill itself, without any entry point calling register(). */
public class SimulationRunnerFactoryTest {

	@Test
	public void registryResolvesFactoryLazily() throws Exception {
		Field f = SimulationRunnerFactory.Registry.class.getDeclaredField("instance");
		f.setAccessible(true);
		f.set(null, null);
		// DispatcherThread needs a real gui/model; we only check that no "not registered" exception is thrown.
		try {
			SimulationRunnerFactory.Registry.create(null, null);
		} catch (IllegalStateException e) {
			throw e;
		} catch (RuntimeException ignored) {
			// factory was found and invoked
		}
		f.setAccessible(true);
		assertNotNull(f.get(null));
	}
}
