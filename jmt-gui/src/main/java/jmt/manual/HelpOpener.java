package jmt.manual;

import java.awt.GraphicsEnvironment;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;

import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.BoxLayout;

import jmt.framework.net.BrowserLauncher;

/**
 * Opens the online manual in the browser, on the page of a tool. When no browser can be started, it shows the
 * link, which can be selected and copied.
 */
public final class HelpOpener {

	/** The online manual; one page per tool, named by {@link ChapterIdentifier#getPage()}. */
	public static final String BASE_URL = "https://java-modelling-tools.github.io/manual/";

	/** Starts a browser on an address and tells whether it could. Tests replace it, so that no browser starts. */
	private static Predicate<String> launcher = BrowserLauncher::browse;

	/** Shows the address when there is no browser. Tests replace it, so that no dialog waits for a click. */
	private static Consumer<String> linkDisplay = HelpOpener::showLink;

	private HelpOpener() {
	}

	/** For tests: replaces the dialog that shows the link; null restores it. */
	public static void setLinkDisplay(Consumer<String> replacement) {
		linkDisplay = replacement != null ? replacement : HelpOpener::showLink;
	}

	/** For tests: replaces the browser launcher; null restores the system browser. */
	public static void setLauncher(Predicate<String> replacement) {
		launcher = replacement != null ? replacement : BrowserLauncher::browse;
	}

	/** @return the address of the manual page of a chapter, for instance .../manual/jsimgraph.html */
	public static String url(ChapterIdentifier chapter) {
		return BASE_URL + chapter.getPage() + ".html";
	}

	/** Opens the page of a chapter in the browser, or shows its address if there is no browser. */
	public static void open(ChapterIdentifier chapter) {
		String url = url(chapter);
		if (launcher.test(url)) {
			return;
		}
		linkDisplay.accept(url);
	}

	private static void showLink(String url) {
		if (GraphicsEnvironment.isHeadless()) {
			System.err.println("JMT manual: " + url);
			return;
		}
		JTextField field = new JTextField(url, Math.min(url.length() + 2, 60));
		field.setEditable(false);
		field.selectAll();
		JPanel panel = new JPanel();
		panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
		panel.add(new JLabel("JMT could not start a browser. Open this address to read the manual:"));
		panel.add(field);
		Object[] options = { "Copy link", "Close" };
		int choice = JOptionPane.showOptionDialog(null, panel, "JMT manual", JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE, null,
				options, options[0]);
		if (choice == 0) {
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(url), null);
		}
	}
}
