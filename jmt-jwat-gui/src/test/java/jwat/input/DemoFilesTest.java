package jwat.input;

import static org.junit.Assert.assertTrue;

import java.io.File;

import org.junit.Test;

public class DemoFilesTest {

	@Test
	public void demosLoadWhateverTheWorkingFolder() throws Exception {
		// the build runs in a module folder with no examples folder, so these come from the jar's resources
		for (String name : new String[] { "Demo_WA", "Demo_FittingPareto" }) {
			File folder = DemoFiles.folder(name);
			assertTrue(name, DemoFiles.data(name, folder).isFile());
			Loader.loadParameter(folder, name);
		}
	}

	@Test
	public void everyLineOfTheFittingDemosMatchesTheFormatNumberPattern() throws Exception {
		for (String name : new String[] { "Demo_FittingExponential", "Demo_FittingPareto" }) {
			File folder = DemoFiles.folder(name);
			String pattern = null;
			for (String line : java.nio.file.Files.readAllLines(new File(folder, name + "Format.jwatformat").toPath())) {
				if (line.contains("\\d")) {
					pattern = line;
				}
			}
			assertTrue(name + " has a pattern", pattern != null);
			int row = 0;
			for (String line : java.nio.file.Files.readAllLines(DemoFiles.data(name, folder).toPath())) {
				row++;
				// numbers such as 5.4E-4 are in the data; a pattern without an exponent leaves "E-4" over and the row is rejected
				assertTrue(name + " row " + row + ": " + line, java.util.regex.Pattern.matches(pattern, line.trim()));
			}
		}
	}
}
