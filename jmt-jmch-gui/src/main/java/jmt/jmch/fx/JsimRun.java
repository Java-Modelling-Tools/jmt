package jmt.jmch.fx;

import java.io.File;

import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import common.definitions.SimulationDefinition;
import common.distributions.Deterministic;
import common.distributions.Distribution;
import common.distributions.Exponential;
import common.distributions.Hyperexponential;
import common.distributions.Uniform;
import common.xml.XMLWriter;
import jmt.jmch.Solver;
import jmt.jmch.simulation.Simulation;
import simDispatcher.DispatcherJSIMschema;

/** The same queue run on the JMT simulation engine, for comparison with the animation (the "JSIM" lines of the results table). */
final class JsimRun {
	/** R, Q, X, N as in the animation. */
	record Result(double response, double queueTime, double throughput, double customers) {
	}

	private JsimRun() {
	}

	static Distribution convert(QueueModel.Dist d) {
		Distribution out;
		switch (d.kind()) {
		case DETERMINISTIC:
			out = new Deterministic();
			break;
		case UNIFORM:
			out = new Uniform();
			out.setC(d.c());
			break;
		case HYPEREXPONENTIAL:
			out = new Hyperexponential();
			out.setC(d.c());
			break;
		default:
			out = new Exponential();
		}
		out.setMean(d.mean());
		return out;
	}

	static Result run(Simulation sim, QueueModel.Dist arrival, QueueModel.Dist service, int servers, double[] prob, long seed) throws Exception {
		Solver solver = new Solver(sim, convert(arrival), convert(service), servers, prob, 100000, seed);
		File xml = File.createTempFile("jmch-sim", ".xml");
		File out = null;
		try {
			XMLWriter.writeXML(xml, solver.getModel());
			DispatcherJSIMschema dispatcher = new DispatcherJSIMschema(xml);
			dispatcher.setTerminalSimulation(true);
			dispatcher.setSimulationMaxDuration(120_000L);
			if (!dispatcher.solveModel()) {
				throw new IllegalStateException("The simulation did not complete");
			}
			out = dispatcher.getOutputFile();
			Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(out);
			return new Result(value(doc, SimulationDefinition.MEASURE_RP, SimulationDefinition.MEASURE_S_RP),
					value(doc, SimulationDefinition.MEASURE_QT, null), value(doc, SimulationDefinition.MEASURE_X, SimulationDefinition.MEASURE_S_X),
					value(doc, SimulationDefinition.MEASURE_QL, SimulationDefinition.MEASURE_S_CN));
		} finally {
			xml.delete();
			if (out != null) {
				out.delete();
			}
		}
	}

	private static double value(Document doc, String a, String b) {
		NodeList nodes = doc.getElementsByTagName("measure");
		for (int i = 0; i < nodes.getLength(); i++) {
			Element m = (Element) nodes.item(i);
			String type = m.getAttribute("measureType");
			if (type.isEmpty()) {
				type = m.getAttribute("type");
			}
			if (type.equals(a) || type.equals(b)) {
				try {
					return Double.parseDouble(m.getAttribute("meanValue"));
				} catch (NumberFormatException e) {
					return Double.NaN;
				}
			}
		}
		return Double.NaN;
	}
}
