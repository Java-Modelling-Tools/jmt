package jsimgraph.controller;

import static org.junit.Assert.assertEquals;

import java.lang.reflect.Field;

import javax.swing.SwingUtilities;

import org.junit.Test;

import common.Defaults;
import jsimgraph.mainGui.JSIMGraphMain;

/** The real Swing actions follow {@link ActionStates} after newModel and closeModel. Needs a display (xvfb-run). */
public class ModelLifecycleActionsTest {

	@Test
	public void actionsFollowNewAndCloseModel() throws Exception {
		Defaults.set("showDefaultTemplates", "false"); // avoid the modal download dialog; not saved
		SwingUtilities.invokeAndWait(() -> {
			JSIMGraphMain w = new JSIMGraphMain();
			try {
				Field f = JSIMGraphMain.class.getDeclaredField("mediator");
				f.setAccessible(true);
				Mediator m = (Mediator) f.get(w);

				m.newModel();
				assertEquals("save after new", true, m.getSaveModel().isEnabled());
				assertEquals("simulate after new", true, m.getSimulate().isEnabled());
				assertEquals("snap after new", true, m.getSnapToGrid().isEnabled());
				assertEquals("cut after new", false, m.getCutAction().isEnabled());
				assertEquals("select after new", false, m.getSetSelect().isEnabled());
				assertEquals("results after new", false, m.getShowResults().isEnabled());

				m.closeModel();
				assertEquals("save after close", false, m.getSaveModel().isEnabled());
				assertEquals("simulate after close", false, m.getSimulate().isEnabled());
				assertEquals("snap after close", false, m.getSnapToGrid().isEnabled());
				assertEquals("close after close", false, m.getCloseModel().isEnabled());
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			} finally {
				w.dispose();
			}
		});
	}
}
