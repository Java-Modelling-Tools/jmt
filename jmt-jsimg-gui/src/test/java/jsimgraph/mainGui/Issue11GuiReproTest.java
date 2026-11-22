package jsimgraph.mainGui;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import org.junit.Test;

import common.definitions.CommonModel;
import jsimgraph.JGraphMod.JmtCell;
import jsimgraph.JGraphMod.JmtEdge;
import jsimgraph.controller.Mediator;

/** Scratch repro for issue #11: delete queue->sink edge in the real JSIMgraph, insert a logger, inspect routing, save. */
public class Issue11GuiReproTest {
	@Test
	public void deleteEdgeInsertLogger() throws Exception {
		File f = File.createTempFile("issue11", ".jsimg");
		Files.copy(new File("../examples/jsim/qn_models/open_1class_1stat_mm1k.jsimg").toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING);
		JSIMGraphMain w = new JSIMGraphMain();
		java.lang.reflect.Field fm = JSIMGraphMain.class.getDeclaredField("mediator");
		fm.setAccessible(true);
		Mediator med = (Mediator) fm.get(w);
		med.openModel(f);
		CommonModel m = med.getModel();
		Object q = null, sink = null;
		for (Object k : m.getStationKeys()) {
			System.out.println("station " + m.getStationName(k) + " " + m.getStationType(k));
			if (m.getStationType(k).equals("Server")) q = k;
			if (m.getStationType(k).equals("Sink")) sink = k;
		}
		Object c = m.getClassKeys().get(0);
		System.out.println("fwd before: " + m.getForwardConnections(q) + " strat " + m.getRoutingStrategy(q, c));
		m.setRoutingStrategy(q, c, new common.routingStrategies.ProbabilityRouting());
		m.setRoutingStrategy(m.getStationKeysSource().get(0), c, new common.routingStrategies.ProbabilityRouting());
		JmtEdge e = med.getConnectionEdge(q, sink);
		System.out.println("edge: " + e);
		med.delete(new Object[] { e });
		System.out.println("fwd after delete: " + m.getForwardConnections(q) + " strat " + m.getRoutingStrategy(q, c));
		JmtCell log = med.getCellFactory().createCell("LoggerCell");
		med.InsertCell(new java.awt.geom.Point2D.Double(300, 300), log);
		med.connect(med.getStationCell(q), log);
		med.connect(log, med.getStationCell(sink));
		System.out.println("fwd after insert: " + m.getForwardConnections(q) + " strat " + m.getRoutingStrategy(q, c));
		med.saveModel();
		System.out.println("saved, size " + f.length());
		System.out.println(new String(Files.readAllBytes(f.toPath())).replaceAll("(?s).*(<node name=\"M/M/1/11\".*?</node>).*","$1"));
		w.dispose();
	}
}
