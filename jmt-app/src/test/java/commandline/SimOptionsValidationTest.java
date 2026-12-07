package commandline;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Map;

import jmt.commandline.Jmt;
import org.junit.Test;

public class SimOptionsValidationTest {

	private static String error(String... args) {
		try {
			Jmt.validateSimOptions(Jmt.parseParameters(args, 0));
		} catch (IllegalArgumentException e) {
			return e.getMessage();
		}
		return null;
	}

	@Test
	public void validOptionsPass() {
		assertEquals(null, error("-seed", "1", "-maxtime", "60", "-trace"));
		assertEquals(null, error("-visual-trace", "-visual-debug-tracer"));
		assertEquals(null, error());
	}

	@Test
	public void badNumbersAreRejected() {
		assertEquals("Invalid simulation seed. Should be a number.", error("-seed", "abc"));
		assertEquals("Invalid maximum simulation time. Should be a number.", error("-maxtime", "1.5"));
	}

	@Test
	public void missingValueIsRejected() {
		assertEquals("Invalid simulation seed. Should be a number.", error("-seed"));
		assertEquals("Invalid maximum simulation time. Should be a number.", error("-maxtime", "-seed", "1"));
	}

	@Test
	public void unknownOptionsAndStrayValuesAreRejected() {
		assertEquals("Unknown option: -sed", error("-sed", "5"));
		assertEquals("Unknown option: stray", error("stray"));
	}

	@Test
	public void simFailsBeforeLoadingTheModelOnBadOptions() throws Exception {
		try {
			Jmt.sim(new java.io.File("does-not-exist.jsimg"), new java.io.File("out"), Map.of("-seed", "x"));
			fail("expected IllegalArgumentException");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage().contains("seed"));
		}
	}
}
