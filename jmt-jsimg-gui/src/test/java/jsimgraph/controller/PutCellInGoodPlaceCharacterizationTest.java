package jsimgraph.controller;

import static org.junit.Assert.assertEquals;

import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.lang.reflect.Field;

import org.jgraph.graph.GraphConstants;
import org.junit.Test;

import common.Defaults;
import jsimgraph.JGraphMod.JmtCell;
import jsimgraph.mainGui.JSIMGraphMain;

/**
 * Characterization of {@link Mediator#putCellInGoodPlace}: pins where a cell dropped on top of an
 * unrelated straight edge ends up, so the three copies of the edge-avoidance code can be merged
 * without changing behaviour. Needs a display (xvfb-run).
 */
public class PutCellInGoodPlaceCharacterizationTest {

	/**
	 * Builds Delay a -> Delay b, drops a new cell of {@code type} at {@code drop} (top-left) and
	 * runs the placement; returns the final bounds.
	 */
	private static String place(String type, Point2D a, Point2D b, Point2D... drops) throws Exception {
		// Swing is single-threaded: running off the EDT races with edge-view layout and gives flaky results
		String[] result = new String[1];
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			try {
				result[0] = placeOnEdt(type, a, b, drops);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
		return result[0];
	}

	private static String placeOnEdt(String type, Point2D a, Point2D b, Point2D... drops) throws Exception {
		// the Mediator constructor otherwise opens a modal "download templates?" dialog; not saved to disk
		Defaults.set("showDefaultTemplates", "false");
		JSIMGraphMain w = new JSIMGraphMain();
		try {
			Field f = JSIMGraphMain.class.getDeclaredField("mediator");
			f.setAccessible(true);
			Mediator med = (Mediator) f.get(w);
			med.newModel();
			JmtCell ca = med.getCellFactory().createCell("DelayCell");
			JmtCell cb = med.getCellFactory().createCell("DelayCell");
			med.InsertCell(a, ca);
			med.InsertCell(b, cb);
			med.connect(ca, cb);
			StringBuilder out = new StringBuilder();
			for (Point2D drop : drops) {
				JmtCell c = med.getCellFactory().createCell(type);
				med.InsertCell(drop, c);
				med.putCellInGoodPlace(c, (int) drop.getX(), (int) drop.getY(), true);
				Rectangle r = GraphConstants.getBounds(c.getAttributes()).getBounds();
				out.append(out.length() == 0 ? "" : " ").append(r.x).append(',').append(r.y);
			}
			return out.toString();
		} finally {
			w.dispose();
		}
	}

	private static final Point2D H_A = new Point2D.Double(100, 200);
	private static final Point2D H_B = new Point2D.Double(500, 200);
	private static final Point2D S_A = new Point2D.Double(100, 100);
	private static final Point2D S_B = new Point2D.Double(180, 460);
	private static final Point2D D_B = new Point2D.Double(500, 400);

	private static Point2D[] drops(int... xy) {
		Point2D[] d = new Point2D[xy.length / 2];
		for (int i = 0; i < d.length; i++) {
			d[i] = new Point2D.Double(xy[2 * i], xy[2 * i + 1]);
		}
		return d;
	}

	/** Each drop in its own fresh window, so placements do not influence each other. */
	private static String alone(String type, Point2D a, Point2D b, Point2D[] drops) throws Exception {
		StringBuilder out = new StringBuilder();
		for (Point2D drop : drops) {
			out.append(out.length() == 0 ? "" : " ").append(place(type, a, b, drop));
		}
		return out.toString();
	}

	// Source/Sink and two-port cells (Server) run through three different copies of the edge-avoidance code.

	@Test
	public void horizontalEdgeMovesCellAboveIt() throws Exception {
		Point2D[] d = drops(250, 200, 310, 200, 370, 200);
		assertEquals("250,176 310,176 370,176", alone("SourceCell", H_A, H_B, d));
		assertEquals("250,176 310,176 370,176", alone("SinkCell", H_A, H_B, d));
		assertEquals("250,169 310,169 370,169", alone("ServerCell", H_A, H_B, d));
	}

	@Test
	public void steepEdgeMovesCellSideways() throws Exception {
		Point2D[] d = drops(138, 226, 150, 280, 162, 334);
		assertEquals("93,226 183,280 183,334", alone("SourceCell", S_A, S_B, d));
		assertEquals("111,226 183,280 183,334", alone("SinkCell", S_A, S_B, d));
		assertEquals("183,226 183,280 183,334", alone("ServerCell", S_A, S_B, d));
	}

	@Test
	public void cellNotTouchingAnyEdgeStaysPut() throws Exception {
		Point2D[] d = drops(250, 205, 310, 250, 370, 295);
		for (String type : new String[] { "SourceCell", "SinkCell", "ServerCell" }) {
			assertEquals("250,205 310,250 370,295", alone(type, S_A, D_B, d));
		}
	}

	/** The sp counter makes successive placements on the same edge differ from a single one. */
	@Test
	public void successivePlacementsAreStaggered() throws Exception {
		Point2D[] d = drops(250, 200, 310, 200, 370, 200, 430, 200);
		assertEquals("250,176 310,200 370,200 430,200", place("SourceCell", H_A, H_B, d));
		assertEquals("250,176 310,176 370,176 430,176", place("SinkCell", H_A, H_B, d));
		assertEquals("250,169 310,200 370,200 430,200", place("ServerCell", H_A, H_B, d));
	}
}
