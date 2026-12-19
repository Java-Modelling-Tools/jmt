package jsimgraph.jsimgt;

import static jsimgraph.jsimgt.TestModels.group;
import static jsimgraph.jsimgt.TestModels.intParam;
import static jsimgraph.jsimgt.TestModels.parse;
import static jsimgraph.jsimgt.TestModels.template;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;

import org.junit.Test;

import common.CommonConstants;
import jsimgraph.definitions.JSimGraphModel;

public class JsimgtV2ParserTest {

	private static final String N = intParam("n", 2, 1, 8);

	private static String queue(String params, String groups, String binds) {
		return template(TestModels.queue(), params, groups, binds);
	}

	private static void rejected(String xml, String reason) {
		try {
			parse(xml);
			fail("accepted");
		} catch (JsimgtException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(reason));
		}
	}

	@Test
	public void parsesGroupsAndBindings() throws Exception {
		TemplateSpec spec = parse(queue(N, group("web", "n", "S"), "<bind param=\"n\" target=\"mean\" station=\"S\" class=\"C\"/>"));
		assertEquals("t", spec.meta().name);
		assertEquals(1, spec.params().size());
		TemplateSpec.Embedded e = spec.embedded();
		assertEquals("archive", e.model.getTagName());
		assertEquals("web", e.groups.get(0).id);
		assertEquals("${n}", e.groups.get(0).countExpr);
		assertEquals(Arrays.asList("S"), e.groups.get(0).stations);
		TemplateSpec.BindDef b = e.binds.get(0);
		assertEquals(TemplateSpec.Target.MEAN, b.target);
		assertEquals("n", b.param);
		assertEquals("S", b.station);
		assertEquals("C", b.clazz);
		assertNull(parse(queue("", "", "<bind param=\"n\" target=\"mean\" class=\"C\"/>").replace("<parameters></parameters>",
				"<parameters>" + N + "</parameters>")).embedded().binds.get(0).station);
	}

	@Test
	public void versionOneHasNoEmbeddedModel() throws Exception {
		TemplateSpec spec = JsimgtParser.parse(getClass().getResourceAsStream("/jsimgraph/jsimgt/examples/Parallel.jsimgt"));
		assertNotNull(spec);
		assertNull(spec.embedded());
	}

	@Test
	public void rejectsUnknownVersionAndDoctype() {
		rejected(queue("", "", "").replace("version=\"2\"", "version=\"3\""), "version");
		rejected("<!DOCTYPE jsimgt []>" + queue("", "", ""), "DOCTYPE");
	}

	@Test
	public void runsTheModelGuard() {
		rejected(queue("", "", "").replace("random.Exponential\"", "java.io.FileWriter\""), "unexpected class");
	}

	@Test
	public void rejectsBadGroups() {
		rejected(queue(N, group("a", "n", "Nope"), ""), "Nope");
		rejected(queue(N, group("a", "n", "S") + group("a", "n", "Out"), ""), "Duplicate group");
		rejected(queue(N, group("a", "n", "S") + group("b", "n", "S"), ""), "more than one group");
		rejected(queue(N, group("a", "missing", "S"), ""), "missing");
		rejected(queue(intParam("n", 0, 0, 8), group("a", "n", "S"), ""), "at least 1");
		rejected(queue(N, group("a", "n", "S").replace("${n}", "${n}+1"), ""), "count");
	}

	@Test
	public void rejectsBadParameters() {
		rejected(queue(N + N, "", ""), "Duplicate parameter");
		rejected(queue("<choice name=\"c\" label=\"c\" default=\"x\"><option value=\"x\"/></choice>", "", ""), "choice");
	}

	@Test
	public void rejectsBadBindings() {
		rejected(queue(N, "", "<bind param=\"x\" target=\"servers\" station=\"S\"/>"), "unknown parameter");
		rejected(queue(N, "", "<bind param=\"n\" target=\"servers\"/>"), "needs a station");
		rejected(queue(N, "", "<bind param=\"n\" target=\"population\"/>"), "needs a class");
		rejected(queue(N, "", "<bind param=\"n\" target=\"population\" class=\"C\"/>"), "closed");
		rejected(queue(N, "", "<bind param=\"n\" target=\"mean\" station=\"S\"/>"), "needs a class");
		rejected(queue(N, "", "<bind param=\"n\" target=\"servers\" station=\"Nope\"/>"), "Nope");
		rejected(queue(N, "", "<bind param=\"n\" target=\"mean\" class=\"Nope\"/>"), "Nope");
	}

	@Test
	public void rejectsGroupsAtPetriStations() {
		JSimGraphModel m = TestModels.queue();
		TestModels.add(m, "P", CommonConstants.STATION_TYPE_PLACE);
		TestModels.add(m, "T", CommonConstants.STATION_TYPE_TRANSITION);
		TestModels.connect(m, "S", "P");
		TestModels.connect(m, "P", "T");
		rejected(template(m, N, group("a", "n", "P"), ""), "Petri");
		rejected(template(m, N, group("a", "n", "S"), ""), "Petri");
	}
}
