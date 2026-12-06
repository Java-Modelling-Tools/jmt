package jwat.input;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import common.Defaults;
import jwat.JWATConstants;

/**
 * Finds the files of a JWAT demo. They are read from the examples folder when it exists (the
 * installed JMT, or a JMT started from its own folder), and otherwise from the copy inside the jar,
 * so that the single jar also works when it is started anywhere.
 */
public final class DemoFiles {

	private DemoFiles() {
	}

	/**
	 * @param name demo name, such as Demo_WA
	 * @return a folder holding name + "Data.jwat" and name + "Format.jwatformat"
	 * @throws IOException if the demo is neither on disk nor in the jar
	 */
	public static File folder(String name) throws IOException {
		File[] candidates = { new File(Defaults.getWorkingPath(), JWATConstants.EXAMPLE_PATH), new File(".", JWATConstants.EXAMPLE_PATH) };
		for (File dir : candidates) {
			if (hasDemo(dir, name)) {
				return dir;
			}
		}
		File temp = new File(System.getProperty("java.io.tmpdir"), "jmt-jwat-demo");
		temp.mkdirs();
		for (String file : new String[] { data(name), format(name) }) {
			// shortcut: copied at every use, 3 MB at most; keep a copy per run if this gets slow
			try (InputStream in = DemoFiles.class.getResourceAsStream("/examples/jwat/" + file)) {
				if (in == null) {
					throw new IOException("Demo file " + file + " is neither in the examples folder nor in the jar");
				}
				Files.copy(in, new File(temp, file).toPath(), StandardCopyOption.REPLACE_EXISTING);
			}
		}
		return temp;
	}

	public static File data(String name, File folder) {
		return new File(folder, data(name));
	}

	private static boolean hasDemo(File dir, String name) {
		return new File(dir, data(name)).isFile() && new File(dir, format(name)).isFile();
	}

	private static String data(String name) {
		return name + "Data.jwat";
	}

	private static String format(String name) {
		return name + "Format.jwatformat";
	}
}
