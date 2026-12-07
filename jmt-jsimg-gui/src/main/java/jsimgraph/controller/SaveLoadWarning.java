package jsimgraph.controller;

import java.io.File;
import java.util.List;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;

import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import QueueNet.LoadCheck;
import common.xml.XMLArchiver;
import simEngine.SimLoader;
import simEngine.Simulation;

/**
 * Checks a saved JSIMgraph model for stations with load rho &gt;= 1 (see {@link LoadCheck}),
 * so the user is told on save instead of when the run fails.
 */
final class SaveLoadWarning {

	private SaveLoadWarning() {
	}

	/** Warning text for the saved archive, or null when there is nothing to report or the check cannot run. */
	static String check(File archive) {
		File temp = null;
		try {
			DocumentBuilder db = DocumentBuilderFactory.newInstance().newDocumentBuilder();
			Element sim = XMLArchiver.getSimFromArchiveDocument(db.parse(archive));
			Document doc = db.newDocument();
			Element copy = (Element) doc.importNode(sim, true);
			copy.removeAttribute("xsi:noNamespaceSchemaLocation");
			doc.appendChild(copy);
			// verbose measures create log files when the simulation is initialized
			NodeList measures = copy.getElementsByTagName("measure");
			for (int i = 0; i < measures.getLength(); i++) {
				((Element) measures.item(i)).setAttribute("verbose", "false");
			}
			temp = File.createTempFile("jmt-loadcheck", ".jsim");
			TransformerFactory.newInstance().newTransformer().transform(new DOMSource(doc), new StreamResult(temp));
			Simulation simulation = new SimLoader(temp.getPath()).getSim();
			simulation.setXmlSimModelDefPath(temp.getPath());
			simulation.initialize();
			List<LoadCheck.Overload> over = LoadCheck.overloaded(simulation.getNetwork());
			return over.isEmpty() ? null : LoadCheck.describe(over.get(0));
		} catch (Exception e) {
			return null; // shortcut: an advisory check never blocks or reports errors on save
		} finally {
			if (temp != null) {
				temp.delete();
			}
		}
	}
}
