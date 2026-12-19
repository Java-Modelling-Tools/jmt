package jsimgraph.jsimgt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

public class ExprTest {

	private static Map<String, String> vars(String... kv) {
		Map<String, String> m = new HashMap<String, String>();
		for (int i = 0; i < kv.length; i += 2) {
			m.put(kv[i], kv[i + 1]);
		}
		return m;
	}

	private static void rejects(String expr, Map<String, String> v, String part) {
		try {
			Expr.evalInt(expr, v);
			fail("expected JsimgtException for " + expr);
		} catch (JsimgtException e) {
			assertTrue("message was: " + e.getMessage(), e.getMessage().contains(part));
		}
	}

	@Test
	public void evaluatesArithmetic() throws Exception {
		assertEquals(7, Expr.evalInt("${n}*2+1", vars("n", "3")));
		assertEquals(7, Expr.evalInt("${a}+${b}*2", vars("a", "1", "b", "3")));
		assertEquals(0, Expr.evalInt("${i}", vars("i", "0")));
		assertEquals(-2, Expr.evalInt("1 - 3", vars()));
	}

	@Test
	public void evaluatesComparisons() throws Exception {
		assertTrue(Expr.evalBool("${mode} = closed", vars("mode", "closed")));
		assertFalse(Expr.evalBool("${mode} = closed", vars("mode", "open")));
		assertFalse(Expr.evalBool("${n} != 0", vars("n", "0")));
		assertTrue(Expr.evalBool("${n} != 0", vars("n", "5")));
	}

	@Test
	public void rejectsUnknownVariable() {
		rejects("${zz}+1", vars(), "zz");
	}

	@Test
	public void rejectsGarbage() {
		rejects("${n}; exit", vars("n", "1"), "Invalid expression");
		rejects("1/0", vars(), "Invalid expression");
		rejects("", vars(), "Invalid expression");
	}

	@Test
	public void rejectsOverflow() {
		rejects("2000000000+2000000000", vars(), "too large");
	}

	@Test
	public void interpolatesNames() throws Exception {
		assertEquals("Queue 3 of 5", Expr.interpolate("Queue ${i} of ${n}", vars("i", "3", "n", "5")));
		assertEquals("plain", Expr.interpolate("plain", vars()));
	}
}
