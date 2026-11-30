package jsimgraph.controller;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Properties;

import jsimgraph.JGraphMod.JmtCell;

import org.freehep.graphicsio.svg.SVGExportFileType;
import org.jgraph.JGraph;
import org.jgraph.graph.GraphConstants;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The canvas must be drawn straight onto its target, not through a bitmap at 100% screen scale. */
public class CanvasSharpnessTest {

	private Mediator m;
	private ZoomEditingTest editor;

	@Before
	public void setUp() throws Exception {
		editor = new ZoomEditingTest();
		editor.setUp();
		m = editor.m;
	}

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private Rectangle2D insertServer() throws Exception {
		m.newModel();
		m.getGraph().setSize(400, 300);
		JmtCell server = m.getCellFactory().createCell("ServerCell");
		m.InsertCell(new Point(50, 50), server);
		return GraphConstants.getBounds(server.getAttributes());
	}

	@Test
	public void isDrawnAtTheResolutionOfAHiDpiScreen() throws Exception {
		ZoomEditingTest.onEdt(new ZoomEditingTest.Task() {
			public void run() throws Exception {
				Rectangle2D station = insertServer();
				BufferedImage screen = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
				Graphics2D g = screen.createGraphics();
				g.scale(2, 2);
				g.setClip(0, 0, 400, 300);
				m.getGraph().paint(g);
				g.dispose();
				// an upscaled bitmap has only uniform 2x2 blocks
				int mixed = 0;
				for (int x = (int) station.getX() * 2; x < (int) station.getMaxX() * 2; x += 2) {
					for (int y = (int) station.getY() * 2; y < (int) station.getMaxY() * 2; y += 2) {
						int p = screen.getRGB(x, y);
						if (screen.getRGB(x + 1, y) != p || screen.getRGB(x, y + 1) != p
								|| screen.getRGB(x + 1, y + 1) != p) {
							mixed++;
						}
					}
				}
				assertTrue("the station was drawn at half resolution", mixed > 20);
			}
		});
	}

	/** The editing previews are drawn with XOR over JGraph's buffer, so it has to be on during a drag. */
	@Test
	public void buffersTheCanvasOnlyWhileTheMouseDrags() throws Exception {
		onEdtWithServer(new ZoomEditingTest.Task() {
			public void run() throws Exception {
				JGraph graph = m.getGraph();
				assertFalse(graph.isDoubleBuffered());
				editor.listener().mousePressed(mouse(MouseEvent.MOUSE_PRESSED, 300, 200));
				assertFalse("a plain click must not blur the canvas", graph.isDoubleBuffered());
				editor.listener().mouseDragged(mouse(MouseEvent.MOUSE_DRAGGED, 350, 250));
				assertTrue("no buffer during the drag", graph.isDoubleBuffered());
				editor.listener().mouseReleased(mouse(MouseEvent.MOUSE_RELEASED, 350, 250));
				assertFalse("the buffer stayed on", graph.isDoubleBuffered());
			}
		});
	}

	private void onEdtWithServer(final ZoomEditingTest.Task task) throws Exception {
		ZoomEditingTest.onEdt(new ZoomEditingTest.Task() {
			public void run() throws Exception {
				insertServer();
				task.run();
			}
		});
	}

	private MouseEvent mouse(int id, int x, int y) {
		return new MouseEvent(m.getGraph(), id, System.currentTimeMillis(), InputEvent.BUTTON1_DOWN_MASK, x, y, 1,
				false, MouseEvent.BUTTON1);
	}

	@Test
	public void exportsAsShapes() throws Exception {
		final File file = folder.newFile("model.svg");
		ZoomEditingTest.onEdt(new ZoomEditingTest.Task() {
			public void run() throws Exception {
				insertServer();
				JGraph graph = m.getGraph();
				new SVGExportFileType().exportToFile(file, graph, graph, new Properties(), "test");
			}
		});
		String svg = new String(Files.readAllBytes(file.toPath()), StandardCharsets.ISO_8859_1);
		assertFalse("the diagram was exported as a bitmap", svg.contains("<image"));
		assertTrue("no shapes", svg.contains("<path"));
	}
}
