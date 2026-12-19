package jsimgraph.jsimgt.share;

import static org.junit.Assert.*;

import java.util.List;
import java.util.Map;

import org.junit.Test;

public class JsonTest {
	@Test
	public void parsesNested() throws Exception {
		Map<String, Object> o = Json.obj(Json.parse("{\"a\":[1,2.5,true,null],\"b\":{\"c\":\"x\\\"y\\u00e9\"}}"));
		List<Object> a = Json.arr(o.get("a"));
		assertEquals(4, a.size());
		assertEquals(2.5, (Double) a.get(1), 0);
		assertEquals(Boolean.TRUE, a.get(2));
		assertNull(a.get(3));
		assertEquals("x\"yé", Json.str(o.get("b"), "c"));
		assertNull(Json.str(o, "missing"));
	}

	@Test
	public void rejectsBadInput() {
		for (String s : new String[] { "{} x", "\"abc", "{\"a\":", "" }) {
			try {
				Json.parse(s);
				fail(s);
			} catch (ShareException e) {
				assertEquals(ShareException.Kind.INVALID, e.kind);
			}
		}
		StringBuilder deep = new StringBuilder();
		for (int i = 0; i < 60; i++) {
			deep.append('[');
		}
		try {
			Json.parse(deep.toString());
			fail();
		} catch (ShareException e) {
			assertEquals(ShareException.Kind.INVALID, e.kind);
		}
	}

	@Test
	public void quotes() {
		assertEquals("\"a\\\"b\\n\"", Json.quote("a\"b\n"));
	}
}
