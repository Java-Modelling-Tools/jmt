package jsimgraph.jsimgt;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;

import org.junit.Test;

import common.xml.TemplateFileOperation;
import jsimgraph.template.TemplateData;

public class TemplateInstallTest {

	@Test
	public void bundledTemplatesAreInstalledOnceAndListed() throws Exception {
		File dir = Files.createTempDirectory("tpl").toFile();
		TemplateFileOperation.installBundledTemplates(dir.getAbsolutePath());
		File parallel = new File(dir, "Parallel.jsimgt");
		assertTrue(parallel.exists());
		Files.write(parallel.toPath(), "user edit".getBytes("UTF-8"));
		TemplateFileOperation.installBundledTemplates(dir.getAbsolutePath()); // must not overwrite
		assertEquals("user edit", new String(Files.readAllBytes(parallel.toPath()), "UTF-8"));
		Files.delete(parallel.toPath());
		TemplateData[] listed = TemplateFileOperation.readTemplates(dir.getAbsolutePath());
		assertEquals(3, listed.length); // the broken/removed one is skipped, the other three are listed
	}
}
