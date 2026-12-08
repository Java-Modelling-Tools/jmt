package gui.fest;

import static org.junit.Assert.assertEquals;

import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.file.Files;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import org.fest.swing.core.BasicRobot;
import org.fest.swing.core.Robot;
import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.fixture.DialogFixture;
import org.fest.swing.fixture.FrameFixture;
import org.fest.swing.timing.Condition;
import org.fest.swing.timing.Pause;
import org.fest.swing.timing.Timeout;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import common.Defaults;
import common.startScreen.GraphStartScreen;
import jaba.JabaWizard;
import jmt.framework.gui.components.JMTDialog;
import jmt.manual.ChapterIdentifier;
import jmt.manual.HelpOpener;
import jmva.JMVAWizard;
import jsimgraph.mainGui.JSIMGraphMain;
import jsimwiz.JSIMWizMain;
import jwat.MainJwatWizard;
import util.ShortDescriptionButtonMatcher;
import util.TextButtonMatcher;

/**
 * The JMT start screen: credits, the introduction, and each tool button opens its tool window.
 * Opening a tool runs no solver or engine. Needs a display; see the gui-tests profile.
 */
public class StartScreenGuiTest {

	/** JMT's work folder for the whole test JVM, never the user's. */
	private static final File WORK_DIR = createWorkDir();

	@Rule
	public org.junit.rules.Timeout timeout = org.junit.rules.Timeout.seconds(60);

	private Robot robot;
	private FrameFixture start;

	@Before
	public void setUp() {
		Assume.assumeFalse("FEST needs a display", GraphicsEnvironment.isHeadless());
		// JSIMgraph and JSIMwiz save their defaults: keep them out of the user's JMT folder, skip the templates prompt
		System.setProperty("jmt.work.dir", WORK_DIR.getAbsolutePath());
		Defaults.reload();
		Defaults.set("showDefaultTemplates", "false");
		Defaults.save();
		robot = BasicRobot.robotWithNewAwtHierarchy();
		// shown where it centres itself, see FestWindows
		GuiActionRunner.execute(new GuiQuery<Void>() {
			@Override
			protected Void executeInEDT() {
				new GraphStartScreen().setVisible(true);
				return null;
			}
		});
		start = new FrameFixture(robot, FestWindows.showing(GraphStartScreen.class));
	}

	@After
	public void tearDown() {
		HelpOpener.setLauncher(null);
		if (robot != null) {
			robot.cleanUp(); // disposes the windows and releases the FEST screen lock, also after a failure
		}
		// jmt.work.dir is left set: a window stuck after a timeout may still save its defaults later
	}

	@Test
	public void creditsOpensTheAboutDialog() {
		start.button(new TextButtonMatcher("Credits")).click();
		DialogFixture about = new DialogFixture(robot, FestWindows.showing(JMTDialog.class));
		about.requireVisible();
		about.close();
	}

	@Test
	public void introductionOpensTheIntroductionChapter() {
		final List<String> opened = new CopyOnWriteArrayList<String>();
		HelpOpener.setLauncher(url -> opened.add(url));
		start.button(new TextButtonMatcher("Introduction to JMT")).click();
		Pause.pause(new Condition("the introduction to open") {
			@Override
			public boolean test() {
				return !opened.isEmpty();
			}
		}, Timeout.timeout(5, TimeUnit.SECONDS));
		assertEquals(Collections.singletonList(HelpOpener.url(ChapterIdentifier.INTRO)), opened);
	}

	@Test
	public void jmvaButtonOpensJmva() {
		opens(GraphStartScreen.JMVA_SHORT_DESCRIPTION, JMVAWizard.class);
	}

	@Test
	public void jabaButtonOpensJaba() {
		opens(GraphStartScreen.JABA_SHORT_DESCRIPTION, JabaWizard.class);
	}

	@Test
	public void jwatButtonOpensJwat() {
		opens(GraphStartScreen.JWAT_SHORT_DESCRIPTION, MainJwatWizard.class);
	}

	@Test
	public void jsimwizButtonOpensJsimwiz() {
		opens(GraphStartScreen.JSIM_SHORT_DESCRIPTION, JSIMWizMain.class);
	}

	@Test
	public void jsimgraphButtonOpensJsimgraph() {
		opens(GraphStartScreen.JMODEL_SHORT_DESCRIPTION, JSIMGraphMain.class);
	}

	@Test
	public void jmchButtonOpensJmch() {
		opens(GraphStartScreen.JMCH_SHORT_DESCRIPTION, jmt.jmch.wizard.MainWizard.class);
	}

	// ---- helpers ----

	private void opens(String button, Class<? extends Frame> tool) {
		start.button(new ShortDescriptionButtonMatcher(button)).click();
		FrameFixture window = new FrameFixture(robot, FestWindows.showing(tool));
		window.requireVisible();
	}

	private static File createWorkDir() {
		try {
			File dir = Files.createTempDirectory("jmt-fest-work").toFile();
			dir.deleteOnExit();
			return dir;
		} catch (java.io.IOException e) {
			throw new IllegalStateException(e);
		}
	}
}
