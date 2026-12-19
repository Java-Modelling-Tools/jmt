package jsimgraph.jsimgt;

import static jsimgraph.jsimgt.TestModels.add;
import static jsimgraph.jsimgt.TestModels.st;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.Test;
import org.w3c.dom.Element;

import common.CommonConstants;
import common.distributions.Distribution;
import jsimgraph.definitions.JSimGraphModel;
import jsimgraph.jsimgt.TemplateSpec.BindDef;
import jsimgraph.jsimgt.TemplateSpec.GroupDef;
import jsimgraph.jsimgt.TemplateSpec.ParamDef;

public class TemplateWriterTest {

	private static final TemplateSpec.Meta META = new TemplateSpec.Meta("Web \"farm\" & co", "me", "1.0", "2026-11-25", "d", "");

	private static ParamDef param(String name, int def) {
		return new ParamDef(name, name, TemplateSpec.Type.INT, Integer.toString(def), 1, 16, false, null, null);
	}

	private static byte[] write(JSimGraphModel m, int n) throws JsimgtException {
		return TemplateWriter.write(META, Arrays.asList(param("n", n), param("s", 3)),
				Arrays.asList(new GroupDef("web", "${n}", Arrays.asList("S"))),
				Arrays.asList(new BindDef("s", TemplateSpec.Target.SERVERS, "S", null)), m);
	}

	private static JSimGraphModel instantiate(byte[] bytes, String n) throws JsimgtException {
		Map<String, String> values = new HashMap<String, String>();
		values.put("n", n);
		JSimGraphModel m = new JSimGraphModel(null);
		ModelTemplate.instantiate(JsimgtParser.parse(new ByteArrayInputStream(bytes)), values, m);
		return m;
	}

	private static String state(JSimGraphModel m) {
		Element root = TestModels.document(m);
		root.removeAttribute("timestamp");
		return TestModels.xml(root);
	}

	@Test
	public void savedTemplateGivesBackTheSettings() throws Exception {
		JSimGraphModel m = TestModels.queue();
		m.setStationQueueCapacity(st(m, "S"), 9);
		JSimGraphModel back = instantiate(write(m, 1), "2");
		Object copy = st(back, "S 2"), cls = back.getClassByName("C");
		assertEquals(Integer.valueOf(3), back.getStationNumberOfServers(copy));
		assertEquals(Integer.valueOf(9), back.getStationQueueCapacity(copy));
		assertEquals(1.0, (Double) ((Distribution) back.getServiceTimeDistribution(copy, cls)).getParameter(0).getValue(), 1e-9);
		assertEquals(0.5, (Double) ((Distribution) back.getClassDistribution(cls)).getParameter(0).getValue(), 1e-9);
		assertEquals(2, back.getMeasureKeys().size());
		assertEquals("Web \"farm\" & co", JsimgtParser.parse(new ByteArrayInputStream(write(m, 1))).meta().name);
	}

	@Test
	public void noFolderOfTheAuthorIsWritten() throws Exception {
		File folder = new File(System.getProperty("java.io.tmpdir"), "author-logs");
		JSimGraphModel m = TestModels.queueWithLogger();
		m.setLoggingGlbParameter("path", folder.getAbsolutePath());
		byte[] bytes = write(m, 2);
		String text = new String(bytes, StandardCharsets.UTF_8);
		assertFalse(text, text.contains("author-logs"));
		assertFalse(text, text.contains(System.getProperty("user.home")));
		assertTrue(ModelTemplate.hasLogger(JsimgtParser.parse(new ByteArrayInputStream(bytes))));
		assertEquals(5, instantiate(bytes, "2").getStationKeys().size());
	}

	@Test
	public void theModelBeingSavedIsNotChanged() throws Exception {
		JSimGraphModel m = TestModels.queueWithLogger();
		String before = state(m);
		write(m, 2);
		assertEquals(before, state(m));
	}

	@Test
	public void refusesWhatOnlyShowsWithASecondCopy() {
		JSimGraphModel m = TestModels.queue();
		add(m, "S 2", CommonConstants.STATION_TYPE_SERVER);
		try {
			write(m, 1);
			fail("accepted");
		} catch (JsimgtException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("S 2"));
		}
	}

	@Test
	public void refusesAModelWithMeasureLogging() {
		JSimGraphModel m = TestModels.queue();
		m.addMeasure(common.definitions.SimulationDefinition.MEASURE_QL, st(m, "S"), m.getClassByName("C"), 0.99, 0.03, true);
		try {
			write(m, 1);
			fail("accepted");
		} catch (JsimgtException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("logging"));
		}
	}

	@Test
	public void worksWithoutGroupsOrBindings() throws Exception {
		List<ParamDef> none = new ArrayList<ParamDef>();
		byte[] bytes = TemplateWriter.write(META, none, new ArrayList<GroupDef>(), new ArrayList<BindDef>(), TestModels.queue());
		assertEquals(3, instantiate(bytes, "1").getStationKeys().size());
	}
}
