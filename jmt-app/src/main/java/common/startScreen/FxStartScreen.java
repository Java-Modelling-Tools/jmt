package common.startScreen;

import java.util.List;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;

import jaba.JabaWizard;
import jmt.common.GlobalSettings;
import jmt.framework.net.BrowserLauncher;
import jmt.fx.StartScreenView;
import jmt.fx.StartScreenView.Entry;
import jmt.jmch.wizard.MainWizard;
import jmva.JMVAWizard;
import jsimgraph.mainGui.JSIMGraphMain;
import jsimwiz.JSIMWizMain;
import jwat.MainJwatWizard;

/** JavaFX landing window; same entries as {@link GraphStartScreen}. Intro PDF, credits and upgrade are not ported yet. */
public class FxStartScreen extends Application {

	private static final String[] NO_ARGS = null;

	@Override
	public void start(Stage stage) {
		String version = GlobalSettings.getSetting(GlobalSettings.VERSION);
		List<Entry> links = List.of(
				new Entry("onlineDoc", "Online Documentation", "Open the online documentation",
						() -> BrowserLauncher.openURL("http://jmt.sf.net/Documentation.html")));
		List<Entry> tools = List.of(
				new Entry("jsimw", "JSIMwiz", GraphStartScreen.JSIM_SHORT_DESCRIPTION, () -> JSIMWizMain.main(NO_ARGS)),
				new Entry("jsimg", "JSIMgraph", GraphStartScreen.JMODEL_SHORT_DESCRIPTION, () -> JSIMGraphMain.main(NO_ARGS)),
				new Entry("jmva", "JMVA", GraphStartScreen.JMVA_SHORT_DESCRIPTION, () -> new JMVAWizard()),
				new Entry("jmch", "JMCH", GraphStartScreen.JMCH_SHORT_DESCRIPTION, () -> MainWizard.main(NO_ARGS)),
				new Entry("jaba", "JABA", GraphStartScreen.JABA_SHORT_DESCRIPTION, () -> JabaWizard.main(NO_ARGS)),
				new Entry("jwat", "JWAT", GraphStartScreen.JWAT_SHORT_DESCRIPTION, () -> MainJwatWizard.main(NO_ARGS)));
		stage.setTitle("JMT - Java Modelling Tools v." + version);
		stage.setScene(new Scene(StartScreenView.create("JMT - Java Modelling Tools v." + version, links, tools)));
		stage.show();
	}

	public static void main(String[] args) {
		launch(args);
	}
}
