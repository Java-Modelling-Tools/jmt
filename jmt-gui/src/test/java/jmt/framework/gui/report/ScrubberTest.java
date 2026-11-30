package jmt.framework.gui.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import javax.xml.parsers.DocumentBuilderFactory;

import org.junit.Test;

public class ScrubberTest {

	private final Scrubber jane = new Scrubber("/home/jane", "jane", "janes-pc");

	@Test
	public void hidesTheHomeFolder() {
		assertEquals("open ~/m/a.jsimg now", jane.text("open /home/jane/m/a.jsimg now"));
		Scrubber windows = new Scrubber("C:\\Users\\Jane Doe", "Jane Doe", "PC");
		assertEquals("~\\a", windows.text("C:\\Users\\Jane Doe\\a"));
		assertEquals("~/a", windows.text("C:/Users/Jane Doe/a"));
		// the way java.util.Properties writes it
		assertEquals("p=~\\\\a", windows.text("p=C\\:\\\\Users\\\\Jane Doe\\\\a"));
		assertEquals("~/x", new Scrubber("/srv/people/jane", "jane", "pc").text("/srv/people/jane/x"));
	}

	@Test
	public void hidesOtherPeoplesHomeFolders() {
		for (String path : new String[] { "/home/bob/x", "/Users/bob/x", "D:\\Users\\bob\\x", "D:/Users/Bob Roe/x",
				"D\\:\\\\Users\\\\bob\\\\x" }) {
			String clean = jane.text(path);
			assertTrue(path + " -> " + clean, clean.startsWith("~"));
			assertFalse(path + " -> " + clean, clean.toLowerCase().contains("bob"));
		}
	}

	@Test
	public void hidesNamesAndAddresses() {
		assertEquals("run by _user_ on _host_, mail _email_ janet",
				jane.text("run by jane on janes-pc, mail a.b+c@uni.example janet"));
	}

	@Test
	public void leavesShortAndCommonNamesAsWords() {
		for (String name : new String[] { "node", "root", "server", "al" }) {
			Scrubber scrubber = new Scrubber("/home/" + name, name, name);
			assertEquals("the " + name + " in ~/f", scrubber.text("the " + name + " in /home/" + name + "/f"));
		}
	}

	@Test
	public void hidesBothHalvesOfANameWithASpace() {
		assertEquals("<v>~</v> a=\"~\"", jane.model("<v>C:\\Users\\Bob Smith</v> a=\"/Users/Bob Smith\""));
		assertEquals("~/x and ~\\y", jane.model("/Users/Bob Smith/x and c:\\users\\bob\\y"));
		assertEquals("open ~ and /tmp/z", jane.text("open /home/bob and /tmp/z"));
	}

	@Test
	public void hidesTheUserFolderInOtherPathsOfAModel() {
		assertEquals("<v>\\\\fs01\\share\\_user_\\t.txt</v><n>jane</n>",
				jane.model("<v>\\\\fs01\\share\\jane\\t.txt</v><n>jane</n>"));
	}

	@Test
	public void keepsTheModelWellFormed() throws Exception {
		String clean = jane.model("<node name=\"jane\" path=\"/home/jane/t.csv\" by=\"x@y.org\"><v>/home/bob/u.txt</v></node>");
		assertEquals("<node name=\"jane\" path=\"~/t.csv\" by=\"_email_\"><v>~/u.txt</v></node>", clean);
		DocumentBuilderFactory.newInstance().newDocumentBuilder()
				.parse(new ByteArrayInputStream(clean.getBytes(StandardCharsets.UTF_8)));
	}
}
