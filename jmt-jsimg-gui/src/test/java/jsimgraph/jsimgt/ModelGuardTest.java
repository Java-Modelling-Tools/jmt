package jsimgraph.jsimgt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.fail;

import org.junit.Test;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

public class ModelGuardTest {

	private static Element clean(jsimgraph.definitions.JSimGraphModel m) {
		Element root = TestModels.document(m);
		ModelGuard.scrub(root);
		return root;
	}

	private static Element first(Element root, String tag) {
		return (Element) root.getElementsByTagName(tag).item(0);
	}

	private static Element param(Element root, String name) {
		for (String tag : new String[] { "parameter", "subParameter" }) {
			NodeList l = root.getElementsByTagName(tag);
			for (int i = 0; i < l.getLength(); i++) {
				Element e = (Element) l.item(i);
				if (name.equals(e.getAttribute("name"))) {
					return e;
				}
			}
		}
		throw new AssertionError("no parameter " + name);
	}

	private static Element value(Element root, String param) {
		return first(param(root, param), "value");
	}

	private static void rejected(Element root) {
		try {
			ModelGuard.check(root);
			fail("accepted");
		} catch (JsimgtException expected) {
			// the guard refused it
		}
	}

	private static Element append(Element parent, String tag) {
		Element e = parent.getOwnerDocument().createElement(tag);
		parent.appendChild(e);
		return e;
	}

	@Test
	public void cleanModelPasses() throws Exception {
		ModelGuard.check(clean(TestModels.queue()));
	}

	@Test
	public void loggerModelPasses() throws Exception {
		ModelGuard.check(clean(TestModels.queueWithLogger()));
		Element own = clean(TestModels.queueWithLogger());
		value(own, "logfileName").setTextContent("Log.csv");
		ModelGuard.check(own);
	}

	@Test
	public void everyStationTypeIsAccepted() throws Exception {
		for (String type : new String[] { "Delay", "Router", "Fork", "Join", "ClassSwitch", "Scaler", "Semaphore", "Place", "Transition" }) {
			jsimgraph.definitions.JSimGraphModel m = TestModels.queue();
			m.setConnected(TestModels.st(m, "S"), TestModels.st(m, "Out"), false);
			TestModels.add(m, "X", type);
			TestModels.connect(m, "S", "X");
			TestModels.connect(m, "X", "Out");
			try {
				ModelGuard.check(clean(m));
			} catch (JsimgtException e) {
				throw new AssertionError(type + ": " + e.getMessage());
			}
		}
	}

	/** The models shipped with JMT are what people really build; only parametric analyses are meant to be refused. */
	@Test
	public void shippedExampleModelsAreAccepted() throws Exception {
		java.io.File[] files = new java.io.File("../examples/jsim/qn_models").listFiles((d, n) -> n.endsWith(".jsimg"));
		java.util.List<String> refused = new java.util.ArrayList<String>();
		int checked = 0;
		for (java.io.File f : files) {
			Element archive = javax.xml.parsers.DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f).getDocumentElement();
			if (archive.getElementsByTagName("parametric").getLength() > 0 || !"archive".equals(archive.getTagName())) {
				continue;
			}
			jsimgraph.definitions.JSimGraphModel m = new jsimgraph.definitions.JSimGraphModel(null);
			common.xml.XMLReader.parseXML(first(archive, "sim"), m);
			for (Object k : m.getStationKeys()) {
				m.setStationPosition(k, new jsimgraph.definitions.JMTPoint(1, 1, false));
			}
			checked++;
			try {
				ModelGuard.check(clean(m));
			} catch (JsimgtException e) {
				refused.add(f.getName() + ": " + e.getMessage());
			}
		}
		org.junit.Assert.assertTrue("no examples found", checked > 5);
		assertEquals(java.util.Collections.emptyList(), refused);
	}

	@Test
	public void scrubRemovesLogPathAndResults() throws Exception {
		Element root = TestModels.document(TestModels.queueWithLogger());
		append(root, "results");
		ModelGuard.scrub(root);
		Element sim = first(root, "sim");
		for (String a : new String[] { "logPath", "logDelimiter", "logDecimalSeparator", "logReplaceMode" }) {
			assertEquals(a, "", sim.getAttribute(a));
		}
		assertEquals("", value(root, "logfilePath").getTextContent());
		assertEquals(0, root.getElementsByTagName("results").getLength());
		assertEquals("", root.getAttribute("timestamp"));
		assertEquals("", sim.getAttribute("xsi:noNamespaceSchemaLocation"));
		assertEquals("", root.getAttribute("xmlns:xsi"));
	}

	@Test
	public void rejectsForeignClassPath() throws Exception {
		Element root = clean(TestModels.queue());
		first(root, "parameter").setAttribute("classPath", "java.io.FileWriter");
		rejected(root);
	}

	@Test
	public void rejectsQualifiedSectionClassName() throws Exception {
		Element root = clean(TestModels.queue());
		first(root, "section").setAttribute("className", "a.b.C");
		rejected(root);
	}

	@Test
	public void rejectsParametricAndResults() throws Exception {
		Element root = clean(TestModels.queue());
		append(first(root, "jmodel"), "parametric");
		rejected(root);
		root = clean(TestModels.queue());
		append(root, "results");
		rejected(root);
	}

	@Test
	public void rejectsExtraRootChildren() throws Exception {
		Element root = clean(TestModels.queue());
		append(root, "sim");
		rejected(root);
		root = clean(TestModels.queue());
		append(root, "other");
		rejected(root);
	}

	@Test
	public void rejectsLogAttributes() throws Exception {
		Element root = clean(TestModels.queue());
		first(root, "sim").setAttribute("logPath", "/tmp");
		rejected(root);
	}

	@Test
	public void rejectsFileParameter() throws Exception {
		Element root = clean(TestModels.queue());
		Element p = append(first(root, "section"), "subParameter");
		p.setAttribute("classPath", "java.lang.String");
		p.setAttribute("name", "fileName");
		append(p, "value").setTextContent("/etc/passwd");
		rejected(root);
	}

	@Test
	public void rejectsReplayerAndTrace() throws Exception {
		Element root = clean(TestModels.queue());
		first(root, "parameter").setAttribute("classPath", "random.Replayer");
		rejected(root);
		root = clean(TestModels.queue());
		first(root, "parameter").setAttribute("classPath", "random.TracePar");
		rejected(root);
	}

	@Test
	public void rejectsDangerousLoggerFileNames() throws Exception {
		for (String bad : new String[] { "../x.csv", ".bashrc", "other.csv", "a/Log.csv" }) {
			Element root = clean(TestModels.queueWithLogger());
			value(root, "logfileName").setTextContent(bad);
			rejected(root);
		}
		// the file name follows the station name, so a station name with a path must not get through either
		Element root = clean(TestModels.queueWithLogger());
		((Element) param(root, "logfileName").getParentNode().getParentNode()).setAttribute("name", "../Log");
		value(root, "logfileName").setTextContent("../Log.csv");
		rejected(root);
		// a comment would let the reader see only part of the text that was checked
		root = clean(TestModels.queueWithLogger());
		Element v = value(root, "logfileName");
		v.insertBefore(v.getOwnerDocument().createComment("x"), v.getFirstChild());
		rejected(root);
	}

	@Test
	public void rejectsLoggerPath() throws Exception {
		Element root = clean(TestModels.queueWithLogger());
		value(root, "logfilePath").setTextContent("/tmp/");
		rejected(root);
	}

	@Test
	public void rejectsMeasureLogging() throws Exception {
		Element root = clean(TestModels.queue());
		first(root, "measure").setAttribute("verbose", "TRUE");
		rejected(root);
	}

	@Test
	public void rejectsMarkup() throws Exception {
		Element root = clean(TestModels.queue());
		first(root, "node").setAttribute("name", "<html>");
		rejected(root);
		root = clean(TestModels.queue());
		first(root, "value").setTextContent("<html>");
		rejected(root);
	}
}
