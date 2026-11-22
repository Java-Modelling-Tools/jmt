package common.startScreen;

import java.util.List;

import javax.swing.SwingUtilities;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import common.CommonConstants;
import common.panels.AboutDialogFactory;
import common.panels.UpdatePanel;
import jaba.JabaWizard;
import jmt.common.GlobalSettings;
import jmt.framework.net.BrowserLauncher;
import jmt.fx.StartScreenView;
import jmt.fx.editor.GraphEditorWindow;
import jmt.fx.StartScreenView.Entry;
import jmt.fx.StartScreenView.Logo;
import jmt.jmch.wizard.MainWizard;
import jmt.manual.ChapterIdentifier;
import jmt.manual.PDFViewer;
import jmva.JMVAWizard;
import jsimgraph.fx.ModelDocumentService;
import jsimgraph.mainGui.JSIMGraphMain;
import jsimwiz.JSIMWizMain;
import jwat.MainJwatWizard;

/** JavaFX landing window; same entries as {@link GraphStartScreen}. The three links reuse the Swing dialogs. */
public class FxStartScreen extends Application {

	private static final String[] NO_ARGS = null;

	@Override
	public void start(Stage stage) {
		// the Swing tools started from here report errors through this, as GraphStartScreen.main sets up
		jmt.common.ErrorReporters.set(new jmt.framework.gui.SwingErrorReporter());
		String version = GlobalSettings.getSetting(GlobalSettings.VERSION);
		List<Entry> links = List.of(
				new Entry("introEng", "Introduction to JMT", "Open the introduction (PDF)",
						onSwing(() -> {
							try {
								new PDFViewer("Introduction to JMT", ChapterIdentifier.INTRO);
							} catch (Exception e) {
								e.printStackTrace();
							}
						})),
				new Entry("jsimgFx", "JSIMgraph (JavaFX preview)", "Open the JavaFX editor: open, edit the structure, save",
						() -> GraphEditorWindow.show(new ModelDocumentService(), new jsimgraph.fx.ModelSimulationService())),
				new Entry("jmvaFx", "JMVA (JavaFX preview)", "Open the JavaFX JMVA: edit a product-form network and solve it",
						() -> jmva.fx.JmvaWindow.show()),
				new Entry("jabaFx", "JABA (JavaFX preview)", "Open the JavaFX JABA: find the bottleneck regions of a closed network",
						() -> jaba.fx.JabaWindow.show()),
				new Entry("jmchFx", "JMCH (JavaFX preview)", "Open the JavaFX JMCH: animated scheduling and routing policies, Markov chains",
						() -> jmt.jmch.fx.JmchWindow.show()),
				new Entry("onlineDoc", "Online Documentation", "Open the online documentation",
						() -> BrowserLauncher.openURL("http://jmt.sf.net/Documentation.html")),
				new Entry("about", "Credits", "About JMT", onSwing(() -> AboutDialogFactory.showJMT(null))),
				new Entry("upgrade", "Upgrade", "Check for a newer version", onSwing(() -> UpdatePanel.checkForUpdates(version))));
		List<Entry> tools = List.of(
				tool("jsimw", "JSIMwiz", GraphStartScreen.JSIM_SHORT_DESCRIPTION, "JSIMIcon", () -> JSIMWizMain.main(NO_ARGS)),
				tool("jsimg", "JSIMgraph", GraphStartScreen.JMODEL_SHORT_DESCRIPTION, "JMODELIcon", () -> JSIMGraphMain.main(NO_ARGS)),
				tool("jmva", "JMVA", GraphStartScreen.JMVA_SHORT_DESCRIPTION, "JMVAIcon", () -> new JMVAWizard()),
				tool("jmch", "JMCH", GraphStartScreen.JMCH_SHORT_DESCRIPTION, "JMCHIcon", () -> MainWizard.main(NO_ARGS)),
				tool("jaba", "JABA", GraphStartScreen.JABA_SHORT_DESCRIPTION, "JABAIcon", () -> JabaWizard.main(NO_ARGS)),
				tool("jwat", "JWAT", GraphStartScreen.JWAT_SHORT_DESCRIPTION, "JWATIcon", () -> MainJwatWizard.main(NO_ARGS)));
				List<Logo> logos = List.of(
				new Logo("DEIB - Politecnico di Milano", GraphStartScreen.class.getResource("/common/logo.gif")),
				new Logo("DISIM - Universita dell'Aquila", GraphStartScreen.class.getResource("/common/logo_spencer.png")));
		String title = "JMT - Java Modelling Tools v." + version;
		stage.setTitle(title);
		stage.setScene(new Scene(StartScreenView.create(title, links, tools, logos, CommonConstants.widthScaling,
				CommonConstants.heightScaling)));
		stage.show();
	}

	/** The Swing tools must be built on the Swing event thread, as the Swing screen's button actions do. */
	private static Runnable onSwing(Runnable r) {
		return () -> SwingUtilities.invokeLater(r);
	}

	private static Entry tool(String id, String label, String description, String icon, Runnable launch) {
		return new Entry(id, label, description, onSwing(launch), GraphStartScreen.class.getResource("/common/" + icon + ".gif"));
	}
}
