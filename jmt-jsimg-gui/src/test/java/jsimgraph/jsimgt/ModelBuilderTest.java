package jsimgraph.jsimgt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.HashSet;
import java.util.Set;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import jsimgraph.controller.Mediator;
import jsimgraph.mainGui.JSIMGraphMain;

/** Builds real models on a real canvas; skipped without a display (run with xvfb-run). */
public class ModelBuilderTest {

	private static Mediator mediator() throws Exception {
		common.Defaults.set("showDefaultTemplates", "false"); // avoid the modal download prompt; not saved
		final JSIMGraphMain[] main = new JSIMGraphMain[1];
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				main[0] = new JSIMGraphMain();
			}
		});
		Field f = JSIMGraphMain.class.getDeclaredField("mediator");
		f.setAccessible(true);
		final Mediator m = (Mediator) f.get(main[0]);
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				m.newModel(); // creates the graph and the station definition, as the application does at startup
			}
		});
		return m;
	}

	private static void build(final Mediator m, String example, java.util.Map<String, String> values) throws Exception {
		InputStream in = ModelBuilderTest.class.getResourceAsStream("/jsimgraph/jsimgt/examples/" + example + ".jsimgt");
		final TemplateSpec spec = JsimgtParser.parse(in);
		final ExpandedGraph g = Expander.expand(spec, values);
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				new ModelBuilder(m, spec).build(g, Layout.compute(g));
			}
		});
	}

	/** JMT reserves the type names (Fork, ClassSwitch, ...), so a station named "Fork" becomes "Fork_1". */
	@Test
	public void parallelIsInsertedWithNamesAndConnections() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		Mediator m = mediator();
		build(m, "Parallel", ExpanderTest.v("n", "3"));
		assertEquals(5, m.getModel().getStationKeys().size());
		Set<String> names = new HashSet<String>();
		for (Object k : m.getModel().getStationKeys()) {
			names.add(m.getModel().getStationName(k));
		}
		assertTrue(names.toString(), names.contains("Queue 0") && names.contains("Queue 2") && names.contains("Fork_1") && names.contains("Join"));
	}

	@Test
	public void unusedPrototypesLeaveNoStationBehind() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		final Mediator m = mediator();
		InputStream in = ModelBuilderTest.class.getResourceAsStream("/jsimgraph/jsimgt/examples/Parallel.jsimgt");
		final TemplateSpec spec = JsimgtParser.parse(in);
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				ModelBuilder b = new ModelBuilder(m, spec);
				b.prototype("q.srv");
				b.discardUnused();
			}
		});
		assertEquals(0, m.getModel().getStationKeys().size());
	}

	@Test
	public void prototypeIsInsertedOnceAndCopiedForTheOthers() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		final Mediator m = mediator();
		final TemplateSpec spec = JsimgtParser.parse(ModelBuilderTest.class.getResourceAsStream("/jsimgraph/jsimgt/examples/Parallel.jsimgt"));
		final ExpandedGraph g = Expander.expand(spec, ExpanderTest.v("n", "3"));
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				ModelBuilder b = new ModelBuilder(m, spec);
				b.prototype("q.srv");
				b.build(g, Layout.compute(g));
			}
		});
		assertEquals(5, m.getModel().getStationKeys().size());
	}

	@Test
	public void closingTheWindowDiscardsEditedPrototypes() throws Exception {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
		final Mediator m = mediator();
		final TemplateSpec spec = JsimgtParser.parse(ModelBuilderTest.class.getResourceAsStream("/jsimgraph/jsimgt/examples/Parallel.jsimgt"));
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				javax.swing.JDialog d = new javax.swing.JDialog();
				JsimgtWizardPanel panel = new JsimgtWizardPanel(m, spec);
				d.add(panel);
				d.pack();
				panel.builder().prototype("q.srv");
				d.dispose(); // what the window's X button ends up doing
			}
		});
		SwingUtilities.invokeAndWait(new Runnable() { // window events are delivered asynchronously
			public void run() {
			}
		});
		assertEquals(0, m.getModel().getStationKeys().size());
	}
}
