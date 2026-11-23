package jsimgraph.fx;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import common.CommonConstants;
import common.definitions.SimulationDefinition;
import common.xml.XMLArchiver;
import jmt.fx.editor.GraphDocument;
import jmt.fx.editor.SimulationService;
import simDispatcher.DispatcherJSIMschema;

/** Runs the JMT simulation engine on a document, the way {@code jmt.commandline.Jmt sim} does. */
public final class ModelSimulationService implements SimulationService {

	private volatile DispatcherJSIMschema running;

	/** True from the start of {@link #run} to its end, including the time spent loading the model. */
	private volatile boolean active;

	@Override
	public void cancel() {
		if (!active) {
			return;
		}
		// Like the Swing Stop button, abort the measures; the engine refuses while the model is still loading, so keep asking until it accepts.
		Thread t = new Thread(() -> {
			while (active) {
				DispatcherJSIMschema d = running;
				if (d != null && d.abortAllMeasures()) {
					return; // the engine ends the run once every measure is aborted, as the Swing Stop button does
				}
				try {
					Thread.sleep(200);
				} catch (InterruptedException e) {
					return;
				}
			}
		}, "jsimgraph-fx-cancel");
		t.setDaemon(true);
		t.start();
	}

	@Override
	public List<Measure> run(GraphDocument document, int maxSeconds) throws Exception {
		active = true;
		try {
			return runChecked(document, maxSeconds);
		} finally {
			active = false;
		}
	}

	private List<Measure> runChecked(GraphDocument document, int maxSeconds) throws Exception {
		ModelGraphDocument d = (ModelGraphDocument) document;
		if (d.model.getClassKeys().isEmpty()) {
			throw new IllegalStateException("The model has no class: add a class before simulating.");
		}
		// The engine needs at least one performance index; a model drawn from scratch has none, so add some for this run only.
		List<Object> added = new ArrayList<>();
		if (d.model.getMeasureKeys().isEmpty()) {
			for (Object st : d.model.getStationKeys()) {
				String type = d.model.getStationType(st);
				if (type.equals(CommonConstants.STATION_TYPE_SERVER) || type.equals(CommonConstants.STATION_TYPE_DELAY)) {
					for (Object c : d.model.getClassKeys()) {
						added.add(d.model.addMeasure(SimulationDefinition.MEASURE_QL, st, c));
						added.add(d.model.addMeasure(SimulationDefinition.MEASURE_RP, st, c));
					}
				}
			}
			if (added.isEmpty()) {
				throw new IllegalStateException("The model has no server or delay station to measure.");
			}
		}
		File archive = File.createTempFile("jmt-sim", ".jsimg");
		File sim = File.createTempFile("jmt-sim", ".jsim");
		File output = null;
		try {
			XMLArchiver.saveModel(archive, d.model);
			DocumentBuilder db = DocumentBuilderFactory.newInstance().newDocumentBuilder();
			Element root = XMLArchiver.getSimFromArchiveDocument(db.parse(archive));
			Document doc = db.newDocument();
			Element copy = (Element) doc.importNode(root, true);
			copy.removeAttribute("xsi:noNamespaceSchemaLocation");
			doc.appendChild(copy);
			TransformerFactory.newInstance().newTransformer().transform(new DOMSource(doc), new StreamResult(sim));

			DispatcherJSIMschema dispatcher = new DispatcherJSIMschema(sim);
			dispatcher.setTerminalSimulation(true);
			running = dispatcher;
			dispatcher.setSimulationMaxDuration(maxSeconds * 1000L);
			if (!dispatcher.solveModel()) {
				throw new IllegalStateException("The simulation did not complete");
			}
			output = dispatcher.getOutputFile();
			return parse(db.parse(output));
		} catch (IllegalStateException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException("The model cannot be simulated: " + (e.getMessage() != null ? e.getMessage() : e), e);
		} finally {
			running = null;
			added.forEach(d.model::removeMeasure);
			archive.delete();
			sim.delete();
			if (output != null) {
				output.delete();
			}
		}
	}

	private static List<Measure> parse(Document result) {
		List<Measure> out = new ArrayList<>();
		NodeList nodes = result.getElementsByTagName("measure");
		for (int i = 0; i < nodes.getLength(); i++) {
			Element m = (Element) nodes.item(i);
			out.add(new Measure(m.getAttribute("type"), m.getAttribute("station"), m.getAttribute("class"),
					number(m, "meanValue"), number(m, "lowerLimit"), number(m, "upperLimit"), Boolean.parseBoolean(m.getAttribute("successful")),
					number(m, "alfa"), number(m, "precision"), (long) number(m, "analyzedSamples")));
		}
		return out;
	}

	private static double number(Element m, String attr) {
		try {
			return Double.parseDouble(m.getAttribute(attr));
		} catch (NumberFormatException e) {
			return Double.NaN;
		}
	}
}
