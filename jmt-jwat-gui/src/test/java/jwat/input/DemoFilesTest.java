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
}
