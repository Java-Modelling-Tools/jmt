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
}
