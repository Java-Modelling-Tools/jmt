package gui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;

import javax.swing.JButton;

import org.fest.swing.core.matcher.JButtonMatcher;
import org.fest.swing.edt.GuiActionRunner;
import org.fest.swing.edt.GuiQuery;
import org.fest.swing.finder.WindowFinder;
import org.fest.swing.fixture.FrameFixture;
import org.fest.swing.timing.Condition;
import org.fest.swing.timing.Pause;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import common.startScreen.GraphStartScreen;
import jwat.MainJwatWizard;
import util.ShortDescriptionButtonMatcher;

/**
 * Clicks through JWAT as a user does: start screen, JWAT, a demo button, "Load demo", and checks that the
 * demo loads and the wizard lets the user go on. Needs a display; use xvfb-run on a machine without one.
 * The demos are found in the jar, so the test does not depend on the working folder.
 */
public class JwatDemoClickTest {

	private static final String WORKLOAD_DEMO = "Open a demo file for workload analysis";
	private static final String FITTING_DEMO = "Open a demo file for fitting workload";

	private FrameFixture window;

	@Before
	public void setUp() {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		window = new FrameFixture(GuiActionRunner.execute(new GuiQuery<GraphStartScreen>() {
			protected GraphStartScreen executeInEDT() {
				return new GraphStartScreen();
			}
		}));
		window.show();
	}

	@After
	public void tearDown() {
		if (window != null) {
			window.cleanUp();
		}
	}

	@Test
	public void workloadDemoLoadsFromTheStartScreen() {
		loadDemo(WORKLOAD_DEMO);
	}

	@Test
	public void fittingDemoLoadsFromTheStartScreen() {
		loadDemo(FITTING_DEMO);
	}

	private void loadDemo(String demoButton) {
		// from a folder without examples, as with a jar started anywhere
		assertFalse("the test must run where there is no examples folder", new File("examples/jwat/Demo_WAFormat.jwatformat").isFile());
		window.button(new ShortDescriptionButtonMatcher(GraphStartScreen.JWAT_SHORT_DESCRIPTION)).click();
		final FrameFixture jwat = WindowFinder.findFrame(MainJwatWizard.class).using(window.robot);
		jwat.show();
		jwat.button(new ShortDescriptionButtonMatcher(demoButton)).click();
		assertFalse("Next is only offered once a demo is loaded", jwat.button(JButtonMatcher.withText("Next >")).target.isEnabled());
		jwat.button(JButtonMatcher.withText("Load demo")).click();
		// loading runs in the background; when it ends the wizard offers the next step
		Pause.pause(new Condition("the demo to load and Next to be enabled") {
			public boolean test() {
				return GuiActionRunner.execute(new GuiQuery<Boolean>() {
					protected Boolean executeInEDT() {
						for (java.awt.Component c : jwat.robot.finder().findAll(jwat.target, JButtonMatcher.withText("Next >"))) {
							return ((JButton) c).isEnabled();
						}
						return false;
					}
				});
			}
		}, 30000);
		assertTrue(jwat.button(JButtonMatcher.withText("Next >")).target.isEnabled());
		jwat.close();
	}
}
