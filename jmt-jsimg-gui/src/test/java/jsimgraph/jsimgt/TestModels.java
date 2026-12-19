package jsimgraph.jsimgt;

import java.util.ArrayList;

import org.w3c.dom.Element;

import common.CommonConstants;
import common.definitions.CommonModel;
import common.definitions.ServerType;
import common.definitions.SimulationDefinition;
import common.distributions.Exponential;
import common.xml.XMLArchiver;
import jsimgraph.definitions.JMTPoint;
import jsimgraph.definitions.JSimGraphModel;

/** Small headless models for the version-2 template tests. */
final class TestModels {

	private TestModels() {
	}

	static Object add(CommonModel m, String name, String type) {
		Object key = m.addStation(name, type, 1, new ArrayList<ServerType>());
		((JSimGraphModel) m).setStationPosition(key, new JMTPoint(100 * m.getStationKeys().size(), 100, false));
		return key;
	}

	static Object st(CommonModel m, String name) {
		return m.getStationByName(name);
	}

	static void connect(CommonModel m, String from, String to) {
		m.setConnected(st(m, from), st(m, to), true);
	}

	/** Src -> S -> Out, one open class "C" (exp arrivals 0.5, exp service 1), one response time index on S. */
	static JSimGraphModel queue() {
		JSimGraphModel m = new JSimGraphModel(null);
		add(m, "Src", CommonConstants.STATION_TYPE_SOURCE);
		add(m, "S", CommonConstants.STATION_TYPE_SERVER);
		add(m, "Out", CommonConstants.STATION_TYPE_SINK);
		Exponential arrivals = new Exponential();
		arrivals.setMean(2);
		Object c = m.addClass("C", CommonConstants.CLASS_TYPE_OPEN, 0, 0.0, null, arrivals);
		m.setClassRefStation(c, st(m, "Src"));
		connect(m, "Src", "S");
		connect(m, "S", "Out");
		Exponential service = new Exponential();
		service.setMean(1);
		m.setServiceTimeDistribution(st(m, "S"), c, service);
		m.addMeasure(SimulationDefinition.MEASURE_RP, st(m, "S"), c);
		return m;
	}

	/** {@link #queue()} with a Logger station "Log" between S and Out. */
	static JSimGraphModel queueWithLogger() {
		JSimGraphModel m = queue();
		m.setConnected(st(m, "S"), st(m, "Out"), false);
		add(m, "Log", CommonConstants.STATION_TYPE_LOGGER);
		connect(m, "S", "Log");
		connect(m, "Log", "Out");
		return m;
	}

	static Element document(CommonModel m) {
		return XMLArchiver.getDocument(m, "t").getDocumentElement();
	}

	static String xml(Element e) {
		try {
			javax.xml.transform.Transformer t = javax.xml.transform.TransformerFactory.newInstance().newTransformer();
			t.setOutputProperty(javax.xml.transform.OutputKeys.OMIT_XML_DECLARATION, "yes");
			java.io.StringWriter out = new java.io.StringWriter();
			t.transform(new javax.xml.transform.dom.DOMSource(e), new javax.xml.transform.stream.StreamResult(out));
			return out.toString();
		} catch (javax.xml.transform.TransformerException x) {
			throw new AssertionError(x);
		}
	}

	/** A version-2 template around the scrubbed model; the three strings are the contents of their elements. */
	static String template(CommonModel m, String params, String groups, String bindings) {
		Element archive = document(m);
		ModelGuard.scrub(archive);
		return "<jsimgt version=\"2\"><meta name=\"t\" author=\"a\" version=\"1.0\"/><parameters>" + params + "</parameters><model>"
				+ xml(archive) + "</model><groups>" + groups + "</groups><bindings>" + bindings + "</bindings></jsimgt>";
	}

	static TemplateSpec parse(String template) throws JsimgtException {
		return JsimgtParser.parse(new java.io.ByteArrayInputStream(template.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
	}

	static String intParam(String name, int def, int min, int max) {
		return "<int name=\"" + name + "\" label=\"" + name + "\" default=\"" + def + "\" min=\"" + min + "\" max=\"" + max + "\"/>";
	}

	static String group(String id, String param, String... stations) {
		StringBuilder b = new StringBuilder("<group id=\"" + id + "\" count=\"${" + param + "}\">");
		for (String station : stations) {
			b.append("<station name=\"").append(station).append("\"/>");
		}
		return b.append("</group>").toString();
	}
}
