package jsimgraph;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class DialogWidthTest {

	@Test
	public void keepsTheRequestedWidthUpToTwelvePoints() {
		assertEquals(780, DialogFactory.widthFor(780, 10, 1920));
		assertEquals(780, DialogFactory.widthFor(780, 12, 1920));
	}

	@Test
	public void widensWithALargerFontButNotBeyondTheScreen() {
		assertEquals(1194, DialogFactory.widthFor(975, 14, 1920));
		assertEquals(1365, DialogFactory.widthFor(1024, 16, 1920));
		assertEquals(1280, DialogFactory.widthFor(1024, 16, 1280));
		// a width the user chose is kept
		assertEquals(1600, DialogFactory.widthFor(1600, 16, 1920));
	}

	@Test
	public void savesTheWidthTheUserChoseNotTheWidening() {
		assertEquals(1024, DialogFactory.widthToSave(1365, 1365, 1024));
		assertEquals(1500, DialogFactory.widthToSave(1500, 1365, 1024));
		assertEquals(900, DialogFactory.widthToSave(900, 900, 900));
	}
}
