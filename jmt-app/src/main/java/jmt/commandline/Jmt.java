/**
 * Copyright (C) 2016, Laboratorio di Valutazione delle Prestazioni - Politecnico di Milano

 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.

 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.

 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin St, Fifth Floor, Boston, MA 02110-1301 USA
 */

package jmt.commandline;

import log.SimEventTracer;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.channels.FileChannel;
import java.util.HashMap;
import java.util.Map;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Source;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import solvers.dispatchers.SolverDispatcher;
import jmt.common.exception.InputDataException;
import jmt.common.exception.SolverException;
import simDispatcher.DispatcherJSIMschema;
import common.xml.XMLArchiver;
import jsimgraph.mainGui.JSIMGraphMain;
import jsimwiz.JSIMWizMain;

import jmva.JMVAWizard;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

/**
 * Entry point of the JMT application.
 */
/**
 * Entry point of the JMT application.
 */
/**
 * Entry point of the JMT application.
 */
/**
 * Entry point of the JMT application.
 */
public class Jmt {

	private static final String OPTION_SEED = "-seed";
	private static final String OPTION_MAXTIME = "-maxtime";
	public static final String OPTION_TRACE = "-trace";
	public static final String OPTION_VISUAL_TRACE = "-visual-trace";
	public static final String OPTION_VISUAL_DEBUG_TRACER = "-visual-debug-tracer";

	public static void printDocument(Document doc, OutputStream out) throws IOException, TransformerException {
		TransformerFactory tf = TransformerFactory.newInstance();
		Transformer transformer = tf.newTransformer();
		transformer.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
		transformer.setOutputProperty(OutputKeys.INDENT, "yes");
		transformer.setOutputProperty(OutputKeys.METHOD, "xml");
		transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no");
		transformer.setOutputProperty("{http://xml.apache.org/xslt}indent-amount", "4");

		transformer.transform(new DOMSource(doc), 
				new StreamResult(new OutputStreamWriter(out, "UTF-8")));
	}

	public static void help() {
		System.err.println("Usage: jmt.commandline.Jmt [mva|sim|jsimw|jsimg] [modelfilename] [options]");
		System.err.println("mva options:");
		System.err.println("  <none>");
		System.err.println("sim options:");
		System.err.println("  -seed 1234 : sets the simulation seed to 1234");
		System.err.println("  -maxtime 60 : sets the maximum simulation time to 60 seconds");
		System.err.println("  -trace : activates visual-debug-tracer mode (logs in traces/ folder, requires packaged JAR)");
		System.err.println("jsimw options:");
		System.err.println("  <none>");
		System.err.println("jsimg options:");
		System.err.println("  <none>");
		System.exit(0);
	}

	public static void copyFile(File sourceFile, File destFile) throws IOException {
		if (!destFile.exists()) {
			destFile.createNewFile();
		}

		FileChannel source = null;
		FileChannel destination = null;
		try {
			source = new FileInputStream(sourceFile).getChannel();
			destination = new FileOutputStream(destFile).getChannel();

			//previous code: destination.transferFrom(source, 0, source.size());
			//should be to avoid infinite loops.

			long count = 0;
			long size = source.size();
			while ((count += destination.transferFrom(source, 0, size - count)) < size);
		} finally {
			if (source != null) {
				source.close();
			}
			if (destination != null) {
				destination.close();
			}
		}
	}

	public static void main(String[] args) throws Exception {
		if (args.length < 2) {
			help();
		}
		File model = new File(args[1]);
		if (!model.isFile()) {
			System.err.print("Invalid model file: " + model.getAbsolutePath());
			System.exit(1);
		}
		if (args[0].equals("mva")) {
			File result = new File(args[1] + "-result.jmva");
			mva(model, result);
		} else if (args[0].equals("sim")) {
			File result = new File(args[1] + "-result.jsim");
			Map<String, String> options = parseParameters(args, 2);
			try {
				validateSimOptions(options);
			} catch (IllegalArgumentException ex) {
				System.err.println(ex.getMessage());
				System.exit(1);
			}
			sim(model, result, options);
		} else if (args[0].equals("jsimw")) {
			JSIMWizMain.main(new String[] { args[1] });
		} else if (args[0].equals("jsimg")) {
			JSIMGraphMain.main(new String[] { args[1] });
		} else if (args[0].equals("jmva")) {
			new JMVAWizard(args[1]);
		} else {
			help();
		}
	}

	public static void mva(File model, File result) throws InputDataException, SolverException, IOException {
		SolverDispatcher dispatcher = new SolverDispatcher();
		// Starts the solution
		dispatcher.solve(model);
		copyFile(model, result);
	}

	public static boolean sim(File model, File result) throws Exception {
		return sim(model, result, new HashMap<String, String>());
	}

	public static boolean sim(File model, File result, Map<String, String> options) throws Exception {
		validateSimOptions(options);
		DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
		DocumentBuilder db = dbf.newDocumentBuilder();

		Document doc = db.parse(model);
		Element sim = XMLArchiver.getSimFromArchiveDocument(doc);

		Document doc2 = db.newDocument();
		Node dup = doc2.importNode(sim, true);
		NamedNodeMap attributes = dup.getAttributes();
		attributes.removeNamedItem("xsi:noNamespaceSchemaLocation");
		doc2.appendChild(dup);

		// serialize in memory; the engine reads it without a temporary model file
		TransformerFactory tranFactory = TransformerFactory.newInstance();
		Transformer aTransformer = tranFactory.newTransformer();
		Source src = new DOMSource(doc2);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		aTransformer.transform(src, new StreamResult(bytes));

		// the second argument only chooses where the engine writes its results (the system temp folder, as before)
		DispatcherJSIMschema dispatcher = new DispatcherJSIMschema(new ByteArrayInputStream(bytes.toByteArray()),
				new File(System.getProperty("java.io.tmpdir"), "tempfileSim.jsim"));
		dispatcher.setTerminalSimulation(true);
		if (options.containsKey(OPTION_SEED)) {
			dispatcher.setSimulationSeed(Long.parseLong(options.get(OPTION_SEED)));
		}
		if (options.containsKey(OPTION_MAXTIME)) {
			dispatcher.setSimulationMaxDuration(Long.parseLong(options.get(OPTION_MAXTIME)) * 1000);
		}

		if (isTraceOptionRequested(options) && !handleTraceOption(options)) {
			throw new IllegalArgumentException("Cannot activate the visual debug tracer.");
		}

		// Starts the simulation
		boolean success;
		try {
			success = dispatcher.solveModel();
		} finally {
			if (isTraceOptionRequested(options)) {
				SimEventTracer.stop();
				File traceFile = SimEventTracer.getCurrentOutputFile();
				if (traceFile != null) {
					System.out.println("Visual debug trace written to: " + traceFile.getAbsolutePath());
				}
			}
		}
		File output = dispatcher.getOutputFile();
		copyFile(output, result);
		output.delete();
		return success;
	}

	/**
	 * Checks the options of the sim command: only known options, numeric values for -seed and -maxtime.
	 * @throws IllegalArgumentException with a message ready to show to the user
	 */
	public static void validateSimOptions(Map<String, String> options) {
		for (Map.Entry<String, String> e : options.entrySet()) {
			String name = e.getKey();
			if (name.equals(OPTION_SEED) || name.equals(OPTION_MAXTIME)) {
				String what = name.equals(OPTION_SEED) ? "simulation seed" : "maximum simulation time";
				try {
					Long.parseLong(e.getValue());
				} catch (NumberFormatException ex) {
					throw new IllegalArgumentException("Invalid " + what + ". Should be a number.");
				}
			} else if (!name.equals(OPTION_TRACE) && !name.equals(OPTION_VISUAL_TRACE) && !name.equals(OPTION_VISUAL_DEBUG_TRACER)) {
				throw new IllegalArgumentException("Unknown option: " + (name.isEmpty() ? e.getValue() : name));
			}
		}
	}

	public static boolean isTraceOptionRequested(Map<String, String> options) {
		return options != null && (options.containsKey(OPTION_TRACE)
				|| options.containsKey(OPTION_VISUAL_TRACE)
				|| options.containsKey(OPTION_VISUAL_DEBUG_TRACER));
	}

	public static boolean handleTraceOption(Map<String, String> options) {
		if (isTraceOptionRequested(options)) {
			if (!SimEventTracer.isRunningFromJar() && !SimEventTracer.isVmOptionActive()) {
				System.err.println("Error: Visual-debug-tracer mode can only be activated when running from a packaged JMT JAR archive.");
				return false;
			}
			SimEventTracer.enableVisualDebugTracer(false);
			File tracesDir = new File(SimEventTracer.OUTPUT_FILE);
			System.out.println("Visual debug tracer activated. Output directory: " + tracesDir.getAbsolutePath());
		}
		return true;
	}

	/**
	 * Returns a map with option name as key and list of parameters as value. Parameter without options are saved with "" as key
	 * @param args command line args
	 * @param startIndex the first index to consider in params
	 * @return a map with option as key and 
	 */
	public static Map<String, String> parseParameters(String[] args, int startIndex) {
		Map<String, String> options = new HashMap<String, String>();
		// Parses command line options
		String option = "";
		for (int i = startIndex; i < args.length; i++) {
			String str = args[i];
			if (str.startsWith("-")) {
				option = str.toLowerCase();
				options.put(option, null);
			} else {
				options.put(option, str);
				// Reset options field.
				option = "";
			}
		}
		return options;
	}

}
