package jsimgraph.mainGui;

import java.awt.geom.Point2D;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.lang.reflect.Field;

import javax.swing.SwingUtilities;

import org.junit.Test;

import common.CommonConstants;
import jsimgraph.JGraphMod.JmtCell;
import jsimgraph.controller.Mediator;
import jsimgraph.definitions.JSimGraphModel;

/** Issue #11 repro: delete queue->sink edge in the real JSIMgraph, insert a logger, inspect routing, save. */
public class Issue11EdgeDeleteTest {
	@Test
	public void deleteEdgeInsertLogger() throws Exception {
		File f = File.createTempFile("issue11", ".jsimg");
		Files.copy(new File("../examples/jsim/qn_models/open_1class_1stat_mg1ps.jsimg").toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING);
		final Throwable[] err = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				JSIMGraphMain w = new JSIMGraphMain();
				Field fl = JSIMGraphMain.class.getDeclaredField("mediator");
				fl.setAccessible(true);
				Mediator med = (Mediator) fl.get(w);
				med.openModel(f);
				JSimGraphModel m = med.getModel();
				Object q = null, sink = null;
				for (Object k : m.getStationKeys()) {
					System.out.println("station " + m.getStationName(k) + " " + m.getStationType(k));
					if (m.getStationType(k).equals("Server")) q = k;
					if (m.getStationType(k).equals("Sink")) sink = k;
				}
				Object c = m.getClassKeys().get(0);
				System.out.println("routing before: " + m.getRoutingStrategy(q, c) + " fwd " + m.getForwardConnections(q));
				med.delete(new Object[] { med.getConnectionEdge(q, sink) });
				System.out.println("routing after delete: " + m.getRoutingStrategy(q, c) + " fwd " + m.getForwardConnections(q));
				JmtCell log = med.getCellFactory().createCell(CommonConstants.STATION_TYPE_LOGGER + "Cell");
				med.InsertCell(new Point2D.Double(300, 300), log);
				Object lk = ((jsimgraph.JGraphMod.CellComponent) log.getUserObject()).getKey();
				med.connect(med.getStationCell(q), log);
				med.connect(log, med.getStationCell(sink));
				System.out.println("routing after insert: " + m.getRoutingStrategy(q, c) + " fwd " + m.getForwardConnections(q));
				med.saveModel();
				System.out.println("saved ok; hasChanges=" + m.toString());
			} catch (Throwable t) {
				err[0] = t;
				t.printStackTrace();
			}
		});
		if (err[0] != null) throw new RuntimeException(err[0]);
	}
}
