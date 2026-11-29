package common;

import static org.junit.Assert.assertTrue;

import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.Test;

public class DarkIconTest {

	private static void assertResolves(String name, String file) {
		String url = String.valueOf(new ImageLoaderImpl().getImageURL(name));
		assertTrue(name + " -> " + url, url.endsWith("/" + file));
	}

	@Test
	public void darkVariantUsedOnlyInDark() throws Exception {
		LookAndFeel previous = UIManager.getLookAndFeel();
		try {
			UIManager.setLookAndFeel("com.formdev.flatlaf.FlatDarkLaf");
			assertResolves("ShowGrid.png", "ShowGrid_dark.png");
			assertResolves("Whatif.png", "Whatif_dark.png");
			assertResolves("Save.png", "Save.png");
			assertResolves("Measure.png", "Measure_dark.png");
			assertResolves("logo.gif", "logo_dark.gif");
			assertResolves("logo_icl.png", "logo_icl_dark.png");
			assertResolves("logo_spencer.png", "logo_spencer_dark.png");
			assertResolves("StartScreenJWat.png", "StartScreenJWat_dark.png");
			assertResolves("StartScreenJMCH.png", "StartScreenJMCH_dark.png");
			for (String gif : new String[] { "Error", "Warning" }) {
				assertResolves(gif + ".gif", gif + "_dark.gif");
				java.awt.image.BufferedImage image = javax.imageio.ImageIO
						.read(new ImageLoaderImpl().getImageURL(gif + ".gif"));
				org.junit.Assert.assertEquals(gif + " keeps a white box", 0, image.getRGB(0, 0) >>> 24);
			}
			UIManager.setLookAndFeel("com.formdev.flatlaf.FlatLightLaf");
			assertResolves("ShowGrid.png", "ShowGrid.png");
		} finally {
			UIManager.setLookAndFeel(previous);
		}
	}
}
