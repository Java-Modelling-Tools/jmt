package simEngine;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import QueueNet.LoadCheck;

/** Pre-run load check (#89): warns only when rho >= 1 can be computed. */
class LoadCheckTest {

	@TempDir
	Path dir;

	/** Queue size placeholder used by queueSection: -1 = infinite. */
	private static String SIZE = "-1";
	private static String ARR = "0.5";
	private static String SRV = "2.0";

	private static final String EXP = "<subParameter classPath=\"jmt.engine.NetStrategies.ServiceStrategies.ServiceTimeStrategy\" name=\"ServiceTimeStrategy\">"
			+ "<subParameter classPath=\"jmt.engine.random.Exponential\" name=\"Exponential\"/>"
			+ "<subParameter classPath=\"jmt.engine.random.ExponentialPar\" name=\"distrPar\"><subParameter classPath=\"java.lang.Double\" name=\"lambda\"><value>%s</value></subParameter></subParameter>"
			+ "</subParameter>";

	private static String exp(String rate) {
		return String.format(EXP, rate);
	}

	private static String strategy(String cls, String rate) {
		return "<parameter array=\"true\" classPath=\"jmt.engine.NetStrategies.ServiceStrategy\" name=\"ServiceStrategy\"><refClass>" + cls + "</refClass>" + exp(rate) + "</parameter>";
	}

	private static String router(String cls) {
		return "<section className=\"Router\"><parameter array=\"true\" classPath=\"jmt.engine.NetStrategies.RoutingStrategy\" name=\"RoutingStrategy\"><refClass>" + cls
				+ "</refClass><subParameter classPath=\"jmt.engine.NetStrategies.RoutingStrategies.RandomStrategy\" name=\"Random\"/></parameter></section>";
	}

	private static String queueSection(String cls) {
		return "<section className=\"Queue\"><parameter classPath=\"java.lang.Integer\" name=\"size\"><value>" + SIZE + "</value></parameter>"
				+ "<parameter array=\"true\" classPath=\"java.lang.String\" name=\"dropStrategies\"><refClass>" + cls + "</refClass><subParameter classPath=\"java.lang.String\" name=\"dropStrategy\"><value>drop</value></subParameter></parameter>"
				+ "<parameter classPath=\"jmt.engine.NetStrategies.QueueGetStrategies.FCFSstrategy\" name=\"FCFSstrategy\"/>"
				+ "<parameter array=\"true\" classPath=\"jmt.engine.NetStrategies.QueuePutStrategy\" name=\"QueuePutStrategy\"><refClass>" + cls
				+ "</refClass><subParameter classPath=\"jmt.engine.NetStrategies.QueuePutStrategies.TailStrategy\" name=\"TailStrategy\"/></parameter></section>";
	}

	private static String server(String cls, String rate) {
		return "<section className=\"Server\"><parameter classPath=\"java.lang.Integer\" name=\"maxJobs\"><value>1</value></parameter>"
				+ "<parameter array=\"true\" classPath=\"java.lang.Integer\" name=\"numberOfVisits\"><refClass>" + cls
				+ "</refClass><subParameter classPath=\"java.lang.Integer\" name=\"numberOfVisits\"><value>1</value></subParameter></parameter>" + strategy(cls, rate) + "</section>";
	}

	private static String measure(String type, String nodeType, String node, String cls) {
		return "<measure alpha=\"0.01\" name=\"" + type + node + cls + "\" nodeType=\"" + nodeType + "\" precision=\"0.03\" referenceNode=\"" + node + "\" referenceUserClass=\"" + cls
				+ "\" type=\"" + type + "\" verbose=\"false\"/>";
	}

	private static String open(String attrs, String measures, String region) {
		return "<?xml version=\"1.0\" encoding=\"ISO-8859-1\" standalone=\"no\"?><sim xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" " + attrs
				+ " xsi:noNamespaceSchemaLocation=\"SIMmodeldefinition.xsd\">"
				+ "<userClass name=\"C1\" priority=\"0\" referenceSource=\"Src\" type=\"open\"/>"
				+ "<node name=\"Src\"><section className=\"RandomSource\">" + strategy("C1", ARR) + "</section><section className=\"ServiceTunnel\"/>" + router("C1") + "</node>"
				+ "<node name=\"Q\">" + queueSection("C1") + server("C1", SRV) + router("C1") + "</node>"
				+ "<node name=\"Snk\"><section className=\"JobSink\"/></node>"
				+ measures + "<connection source=\"Src\" target=\"Q\"/><connection source=\"Q\" target=\"Snk\"/>" + region + "</sim>";
	}

	private static final String ATTRS = "disableStatisticStop=\"false\" logDecimalSeparator=\".\" logDelimiter=\",\" logPath=\"\" logReplaceMode=\"0\" maxSamples=\"5000\" name=\"tiny\" polling=\"1.0\"";

	private Simulation load(String xml) throws Exception {
		Path f = dir.resolve("m.xml");
		Files.write(f, xml.getBytes(StandardCharsets.ISO_8859_1));
		SimLoader loader = new SimLoader(f.toString());
		Simulation sim = loader.getSim();
		sim.setXmlSimModelDefPath(f.toString());
		sim.setRandomEngineSeed(11L);
		sim.initialize();
		return sim;
	}

	private List<LoadCheck.Overload> check(String arrival, String service, String size) throws Exception {
		ARR = arrival;
		SRV = service;
		SIZE = size;
		return LoadCheck.overloaded(load(open(ATTRS, measure("System Response Time", "", "", ""), "")).getNetwork());
	}

	@Test
	void overloadedStationIsReportedWithItsLoad() throws Exception {
		List<LoadCheck.Overload> o = check("0.5", "0.25", "-1"); // rho = 0.5 / 0.25 = 2
		assertEquals(1, o.size());
		assertEquals("Q", o.get(0).station);
		assertEquals(2.0, o.get(0).rho, 1e-9);
	}

	@Test
	void stableModelIsSilent() throws Exception {
		assertTrue(check("0.5", "2.0", "-1").isEmpty()); // rho = 0.25
	}

	@Test
	void finiteCapacityIsSilent() throws Exception {
		assertTrue(check("0.5", "0.25", "5").isEmpty()); // rho = 2 but the buffer bounds the queue
	}

	// ---- two classes with a class switch node: Src -> Q1 -> CS(C1 -> C2) -> Q2 -> Snk

	private static String multi(String tag, String[] cls, String[] inner) {
		StringBuilder b = new StringBuilder();
		for (int i = 0; i < cls.length; i++) {
			b.append("<refClass>").append(cls[i]).append("</refClass>").append(inner[i]);
		}
		return b.toString();
	}

	private static String strategies(String rate1, String rate2) {
		String disabled = "<subParameter classPath=\"jmt.engine.NetStrategies.ServiceStrategies.DisabledServiceTimeStrategy\" name=\"DisabledServiceTimeStrategy\"/>";
		return "<parameter array=\"true\" classPath=\"jmt.engine.NetStrategies.ServiceStrategy\" name=\"ServiceStrategy\">"
				+ multi("s", new String[] { "C1", "C2" }, new String[] { rate1 == null ? disabled : exp(rate1), rate2 == null ? disabled : exp(rate2) })
				+ "</parameter>";
	}

	private static String twoClassRouter() {
		String r = "<subParameter classPath=\"jmt.engine.NetStrategies.RoutingStrategies.RandomStrategy\" name=\"Random\"/>";
		return "<section className=\"Router\"><parameter array=\"true\" classPath=\"jmt.engine.NetStrategies.RoutingStrategy\" name=\"RoutingStrategy\">"
				+ multi("r", new String[] { "C1", "C2" }, new String[] { r, r }) + "</parameter></section>";
	}

	private static String twoClassQueue() {
		String drop = "<subParameter classPath=\"java.lang.String\" name=\"dropStrategy\"><value>drop</value></subParameter>";
		String tail = "<subParameter classPath=\"jmt.engine.NetStrategies.QueuePutStrategies.TailStrategy\" name=\"TailStrategy\"/>";
		return "<section className=\"Queue\"><parameter classPath=\"java.lang.Integer\" name=\"size\"><value>-1</value></parameter>"
				+ "<parameter array=\"true\" classPath=\"java.lang.String\" name=\"dropStrategies\">" + multi("d", new String[] { "C1", "C2" }, new String[] { drop, drop }) + "</parameter>"
				+ "<parameter classPath=\"jmt.engine.NetStrategies.QueueGetStrategies.FCFSstrategy\" name=\"FCFSstrategy\"/>"
				+ "<parameter array=\"true\" classPath=\"jmt.engine.NetStrategies.QueuePutStrategy\" name=\"QueuePutStrategy\">" + multi("q", new String[] { "C1", "C2" }, new String[] { tail, tail }) + "</parameter></section>";
	}

	private static String twoClassServer(String rate1, String rate2) {
		String one = "<subParameter classPath=\"java.lang.Integer\" name=\"numberOfVisits\"><value>1</value></subParameter>";
		return "<section className=\"Server\"><parameter classPath=\"java.lang.Integer\" name=\"maxJobs\"><value>1</value></parameter>"
				+ "<parameter array=\"true\" classPath=\"java.lang.Integer\" name=\"numberOfVisits\">" + multi("v", new String[] { "C1", "C2" }, new String[] { one, one }) + "</parameter>"
				+ strategies(rate1, rate2) + "</section>";
	}

	private static String cell(String v) {
		return "<subParameter classPath=\"java.lang.Float\" name=\"cell\"><value>" + v + "</value></subParameter>";
	}

	private static String switchSection() {
		String row1 = "<subParameter array=\"true\" classPath=\"java.lang.Float\" name=\"row\">" + multi("c", new String[] { "C1", "C2" }, new String[] { cell("0.0"), cell("1.0") }) + "</subParameter>";
		String row2 = "<subParameter array=\"true\" classPath=\"java.lang.Float\" name=\"row\">" + multi("c", new String[] { "C1", "C2" }, new String[] { cell("0.0"), cell("1.0") }) + "</subParameter>";
		return "<section className=\"ClassSwitch\"><parameter array=\"true\" classPath=\"java.lang.Object\" name=\"matrix\">"
				+ multi("m", new String[] { "C1", "C2" }, new String[] { row1, row2 }) + "</parameter></section>";
	}

	private List<LoadCheck.Overload> classSwitchModel(String q2RateForC2) throws Exception {
		String xml = "<?xml version=\"1.0\" encoding=\"ISO-8859-1\" standalone=\"no\"?><sim xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\" " + ATTRS
				+ " xsi:noNamespaceSchemaLocation=\"SIMmodeldefinition.xsd\">"
				+ "<userClass name=\"C1\" priority=\"0\" referenceSource=\"Src\" type=\"open\"/><userClass name=\"C2\" priority=\"0\" referenceSource=\"Src\" type=\"open\"/>"
				+ "<node name=\"Src\"><section className=\"RandomSource\">" + strategies("0.5", null) + "</section><section className=\"ServiceTunnel\"/>" + twoClassRouter() + "</node>"
				+ "<node name=\"Q1\">" + twoClassQueue() + twoClassServer("4.0", "4.0") + twoClassRouter() + "</node>"
				+ "<node name=\"CS\">" + twoClassQueue().replace("Queue", "Queue") + switchSection() + twoClassRouter() + "</node>"
				+ "<node name=\"Q2\">" + twoClassQueue() + twoClassServer("4.0", q2RateForC2) + twoClassRouter() + "</node>"
				+ "<node name=\"Snk\"><section className=\"JobSink\"/></node>"
				+ measure("System Response Time", "", "", "")
				+ "<connection source=\"Src\" target=\"Q1\"/><connection source=\"Q1\" target=\"CS\"/><connection source=\"CS\" target=\"Q2\"/><connection source=\"Q2\" target=\"Snk\"/></sim>";
		return LoadCheck.overloaded(load(xml).getNetwork());
	}

	@Test
	void loadIsComputedAcrossAClassSwitch() throws Exception {
		// C1 (0.5/s) is switched to C2 before Q2, which serves C2 at rate 0.25 -> rho(Q2) = 2; Q1 has rho = 0.125
		List<LoadCheck.Overload> o = classSwitchModel("0.25");
		assertEquals(1, o.size());
		assertEquals("Q2", o.get(0).station);
		assertEquals(2.0, o.get(0).rho, 1e-9);
	}

	@Test
	void classSwitchModelWithFastEnoughServerIsSilent() throws Exception {
		assertTrue(classSwitchModel("4.0").isEmpty());
	}
}
