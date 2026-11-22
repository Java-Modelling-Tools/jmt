package common.startScreen;

import java.util.List;

import javax.swing.SwingUtilities;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import common.panels.AboutDialogFactory;
import common.panels.UpdatePanel;
import jaba.JabaWizard;
import jmt.common.GlobalSettings;
import jmt.framework.net.BrowserLauncher;
import jmt.fx.StartScreenView;
import jmt.fx.StartScreenView.Entry;
import jmt.jmch.wizard.MainWizard;
import jmt.manual.ChapterIdentifier;
import jmt.manual.PDFViewer;
import jmva.JMVAWizard;
import jsimgraph.mainGui.JSIMGraphMain;
import jsimwiz.JSIMWizMain;
import jwat.MainJwatWizard;

/** JavaFX landing window; same entries as {@link GraphStartScreen}. The three links reuse the Swing dialogs; the logos, diagram and queue animation are not ported yet. */
public class FxStartScreen extends Application {

	private static final String[] NO_ARGS = null;

	@Override
	public void start(Stage stage) {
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
		stage.setTitle("JMT - Java Modelling Tools v." + version);
		stage.setScene(new Scene(StartScreenView.create("JMT - Java Modelling Tools v." + version, links, tools)));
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
