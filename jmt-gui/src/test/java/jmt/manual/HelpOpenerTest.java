package jmt.manual;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.junit.After;
import org.junit.Test;

public class HelpOpenerTest {

	@After
	public void restoreBrowser() {
		HelpOpener.setLauncher(null);
		HelpOpener.setLinkDisplay(null);
	}

	@Test
	public void everyToolHasItsOwnManualPage() {
		assertEquals("https://java-modelling-tools.github.io/manual/jsimgraph.html", HelpOpener.url(ChapterIdentifier.JSIMgraph));
		assertEquals("https://java-modelling-tools.github.io/manual/introduction.html", HelpOpener.url(ChapterIdentifier.INTRO));
		List<String> urls = new ArrayList<String>();
		for (ChapterIdentifier chapter : ChapterIdentifier.values()) {
			String url = HelpOpener.url(chapter);
			assertTrue(url, url.startsWith(HelpOpener.BASE_URL) && url.endsWith(".html"));
			assertTrue("each chapter has a page of its own: " + url, !urls.contains(url));
			urls.add(url);
		}
	}

	@Test
	public void helpOpensThePageOfTheToolInTheBrowser() {
		final List<String> opened = new ArrayList<String>();
		HelpOpener.setLauncher(url -> opened.add(url));
		HelpOpener.open(ChapterIdentifier.JSIMgraph);
		assertEquals(1, opened.size());
		assertEquals(HelpOpener.url(ChapterIdentifier.JSIMgraph), opened.get(0));
	}

	@Test
	public void withoutABrowserTheLinkIsShownNotLost() {
		final List<String> shown = new ArrayList<String>();
		HelpOpener.setLauncher(url -> false);
		HelpOpener.setLinkDisplay(url -> shown.add(url));
		HelpOpener.open(ChapterIdentifier.JWAT);
		assertEquals(1, shown.size());
		assertEquals(HelpOpener.url(ChapterIdentifier.JWAT), shown.get(0));
	}
}
