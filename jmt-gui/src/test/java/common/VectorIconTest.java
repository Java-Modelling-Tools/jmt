package common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.util.Arrays;

import javax.swing.ImageIcon;

import jmt.framework.gui.image.VectorIcon;

import org.freehep.graphicsio.pdf.PDFGraphics2D;
import org.freehep.graphicsio.ps.PSGraphics2D;
import org.freehep.graphicsio.svg.SVGGraphics2D;
import org.junit.Test;

public class VectorIconTest {

	private static final int RED = 0xFFFF0000;
	private static final int BLUE = 0xFF0000FF;

	private final VectorIcon icon = new VectorIcon(VectorIconTest.class.getResource("/vector-probe.svg"));

	@Test
	public void hasTheSizeOfTheDrawing() {
		assertEquals(20, icon.getIconWidth());
		assertEquals(10, icon.getIconHeight());
	}

	@Test
	public void isDrawnFromTheVectorWhenScaled() {
		BufferedImage vector = paint(icon, 4);
		BufferedImage stretched = new BufferedImage(80, 40, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = stretched.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
		g.drawImage(icon.getImage(), 0, 0, 80, 40, null);
		g.dispose();
		assertFalse(Arrays.equals(pixels(vector), pixels(stretched)));
	}

	@Test
	public void mirrorsAndRotates() {
		BufferedImage plain = paint(icon, 1);
		assertEquals(RED, plain.getRGB(2, 7));
		BufferedImage mirrored = paint(new VectorIcon(icon, true, 0), 1);
		assertEquals(BLUE, mirrored.getRGB(2, 7));
		assertEquals(RED, mirrored.getRGB(17, 7));
		VectorIcon turned = new VectorIcon(icon, false, 90);
		assertTrue(turned.getIconWidth() == 10 || turned.getIconWidth() == 11);
		assertTrue(turned.getIconHeight() == 20 || turned.getIconHeight() == 21);
		assertEquals(BLUE, paint(turned, 1).getRGB(5, 17));
	}

	@Test
	public void survivesSerialization() throws Exception {
		VectorIcon mirrored = new VectorIcon(icon, true, 0);
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
			out.writeObject(mirrored);
		}
		try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
			VectorIcon copy = (VectorIcon) in.readObject();
			assertTrue(Arrays.equals(pixels(paint(mirrored, 2)), pixels(paint(copy, 2))));
		}
	}

	@Test
	public void exportsAsShapes() throws Exception {
		Dimension size = new Dimension(20, 10);

		ByteArrayOutputStream svg = new ByteArrayOutputStream();
		SVGGraphics2D s = new SVGGraphics2D(svg, size);
		s.startExport();
		icon.paintIcon(null, s, 0, 0);
		s.endExport();
		String text = svg.toString("ISO-8859-1");
		assertTrue("no shapes", text.contains("<path"));
		assertFalse("a bitmap was embedded", text.contains("<image"));

		ByteArrayOutputStream pdf = new ByteArrayOutputStream();
		PDFGraphics2D p = new PDFGraphics2D(pdf, size);
		p.startExport();
		icon.paintIcon(null, p, 0, 0);
		p.endExport();
		assertTrue(pdf.size() > 0);

		ByteArrayOutputStream ps = new ByteArrayOutputStream();
		PSGraphics2D e = new PSGraphics2D(ps, size);
		e.startExport();
		icon.paintIcon(null, e, 0, 0);
		e.endExport();
		assertTrue(ps.size() > 0);
	}

	private static BufferedImage paint(ImageIcon icon, int scale) {
		BufferedImage out = new BufferedImage(icon.getIconWidth() * scale, icon.getIconHeight() * scale,
				BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = out.createGraphics();
		g.scale(scale, scale);
		icon.paintIcon(null, g, 0, 0);
		g.dispose();
		return out;
	}

	private static int[] pixels(BufferedImage image) {
		return image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
	}
}
