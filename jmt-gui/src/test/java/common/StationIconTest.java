package common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Scanner;

import javax.swing.ImageIcon;

import jmt.framework.gui.image.ImageLoader;
import jmt.framework.gui.image.VectorIcon;

import org.junit.Test;

public class StationIconTest {

	@Test
	public void theLoaderKeepsServerAVectorWhenMirroredAndRotated() {
		ImageIcon plain = JMTImageLoader.loadImage("Server");
		assertSize(plain, 90, 39);
		assertSize(JMTImageLoader.loadImage("Server", ImageLoader.MODIFIER_MIRROR), 90, 39);

		double cos = Math.abs(Math.cos(Math.toRadians(30)));
		double sin = Math.abs(Math.sin(Math.toRadians(30)));
		int width = (int) Math.ceil(90 * cos + 39 * sin);
		int height = (int) Math.ceil(90 * sin + 39 * cos);
		assertSize(JMTImageLoader.loadImage("Server", ImageLoader.MODIFIER_ROTATE, 30.0), width, height);
		assertSize(JMTImageLoader.loadImage("Server", ImageLoader.MODIFIER_MIRROR_AND_ROTATE, 30.0), width, height);
	}

	@Test
	public void everyStationIconIsAVectorOfTheOldSize() throws Exception {
		String[] icons = { "Source 32 32", "Sink 32 32", "Router 32 32", "Delay 48 79", "Server 90 39", "Fork 32 32",
				"Join 32 32", "Logger 32 32", "ClassSwitch 30 28", "Semaphore 32 32", "Scaler 32 32", "Place 32 32",
				"Transition 15 32", "ImmediateTransition 15 32", "TimedTransition 15 32", "HybridTransition 15 32" };
		for (String entry : icons) {
			String[] part = entry.split(" ");
			ImageIcon icon = JMTImageLoader.loadImage(part[0]);
			assertSize(icon, Integer.parseInt(part[1]), Integer.parseInt(part[2]));

			BufferedImage painted = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(),
					BufferedImage.TYPE_INT_ARGB);
			Graphics2D g = painted.createGraphics();
			icon.paintIcon(null, g, 0, 0);
			g.dispose();
			int drawn = 0;
			for (int x = 0; x < painted.getWidth(); x++) {
				for (int y = 0; y < painted.getHeight(); y++) {
					drawn += painted.getRGB(x, y) >>> 24 > 0 ? 1 : 0;
				}
			}
			assertTrue(part[0] + " is blank", drawn > painted.getWidth() * painted.getHeight() / 4);

			// Exports stay shapes only without gradients and text (no font needed)
			try (InputStream svg = StationIconTest.class.getResourceAsStream("/common/" + part[0] + ".svg")) {
				String source = new Scanner(svg, "UTF-8").useDelimiter("\\A").next();
				assertFalse(part[0] + " has a gradient or text", source.contains("Gradient") || source.contains("<text"));
			}
		}
	}

	private static void assertSize(ImageIcon icon, int width, int height) {
		assertTrue("not a vector: " + icon, icon instanceof VectorIcon);
		assertEquals(width, icon.getIconWidth());
		assertEquals(height, icon.getIconHeight());
	}
}
