package common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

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

	private static void assertSize(ImageIcon icon, int width, int height) {
		assertTrue("not a vector: " + icon, icon instanceof VectorIcon);
		assertEquals(width, icon.getIconWidth());
		assertEquals(height, icon.getIconHeight());
	}
}
