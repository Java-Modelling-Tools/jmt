package gui;

import jmt.framework.gui.components.JMTDialog;
import common.startScreen.GraphStartScreen;
import jmt.manual.ChapterIdentifier;
import jmt.manual.HelpOpener;
import util.TextButtonMatcher;

import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.finder.WindowFinder;
import org.fest.swing.fixture.DialogFixture;
import org.fest.swing.fixture.FrameFixture;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class MainGuiTest {

	private FrameFixture window;

	@Before
	public void setUp() {
		window = new FrameFixture(
				GuiActionRunner.execute(new GuiQuery<GraphStartScreen>() {
					protected GraphStartScreen executeInEDT() {
						return new GraphStartScreen();
					}
				}));
	}

	@Test
	public void mainWindowDisplaysCorrectly() {
		window.show();
	}
	
	@Test
	public void aboutWindowDisplaysCorrectly() {
		window.show();
		window.button(new TextButtonMatcher("Credits")).click();
		DialogFixture about = WindowFinder.findDialog(JMTDialog.class).using(window.robot);
		about.close();
	}
	
	@Test
	public void introWindowDisplaysCorrectly() {
		window.show();
		final java.util.List<String> opened = new java.util.concurrent.CopyOnWriteArrayList<String>();
		HelpOpener.setLauncher(url -> opened.add(url));
		try {
			window.button(new TextButtonMatcher("Introduction to JMT")).click();
			org.fest.swing.timing.Pause.pause(500);
			org.junit.Assert.assertEquals(java.util.Collections.singletonList(HelpOpener.url(ChapterIdentifier.INTRO)), opened);
		} finally {
			HelpOpener.setLauncher(null);
		}
	}

	@After
	public void tearDown() {
		window.cleanUp();
	}
}
