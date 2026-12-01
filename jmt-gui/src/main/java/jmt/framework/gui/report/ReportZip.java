package jmt.framework.gui.report;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * The zip the user attaches: the report, the model, the session's log and JMT's settings, and no
 * other file. A missing part does not stop it.
 */
public final class ReportZip {

	private static final Pattern ENCODING = Pattern.compile("encoding=[\"']([A-Za-z0-9._-]+)");
	/** Files a model reads or writes, found in its attribute values and element texts. */
	private static final Pattern EXTERNAL = Pattern.compile("[\">]([^\"<>\\r\\n]+\\.(?:txt|csv|dat|log))[\"<]",
			Pattern.CASE_INSENSITIVE);

	private ReportZip() {
	}

	/** Writes the model, so it is to be called on the event thread. */
	static void write(File zip, Diagnostics d, String report, Scrubber scrubber) throws IOException {
		String model = null;
		Charset encoding = StandardCharsets.UTF_8;
		String note = "";
		if (d.source != null && d.source.modelExtension() != null) {
			try {
				byte[] bytes = readModel(d.source);
				encoding = encodingOf(bytes);
				model = scrubber.model(new String(bytes, encoding));
				Set<String> external = new LinkedHashSet<String>();
				Matcher matcher = EXTERNAL.matcher(model);
				while (matcher.find()) {
					external.add(matcher.group(1));
				}
				if (!external.isEmpty()) {
					note = "\nFiles the model refers to, not included: " + String.join(", ", external) + "\n";
				}
			} catch (Exception e) {
				e.printStackTrace();
				note = "\nThe model could not be written: " + scrubber.text(String.valueOf(e)) + "\n";
			}
		}

		// the temp folder is shared with other users of the computer
		zip.createNewFile();
		zip.setReadable(false, false);
		zip.setReadable(true, true);
		try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zip))) {
			put(out, "bug.md", scrubber.text(report) + note, StandardCharsets.UTF_8);
			if (model != null) {
				put(out, "model." + d.source.modelExtension(), model, encoding);
			}
			if (d.log != null) {
				put(out, "jmt.log", d.log, StandardCharsets.UTF_8);
			}
			if (d.settings != null) {
				put(out, "defaults.conf", d.settings, StandardCharsets.UTF_8);
			}
		}
	}

	/** A folder of its own, because a writer may leave further, unscrubbed, copies beside the file. */
	private static byte[] readModel(BugReportSource source) throws Exception {
		File folder = Files.createTempDirectory("jmt-report").toFile();
		try {
			File temp = new File(folder, "model." + source.modelExtension());
			source.writeModel(temp);
			byte[] model = Files.readAllBytes(temp.toPath());
			if (model.length == 0) {
				throw new IOException("nothing was written");
			}
			return model;
		} finally {
			File[] left = folder.listFiles();
			if (left != null) {
				for (File file : left) {
					file.delete();
				}
			}
			folder.delete();
		}
	}

	/** The encoding the XML declares: JSIM models are Latin-1, the others UTF-8. */
	private static Charset encodingOf(byte[] model) {
		Matcher declared = ENCODING.matcher(new String(model, 0, Math.min(model.length, 200), StandardCharsets.ISO_8859_1));
		return declared.find() && Charset.isSupported(declared.group(1)) ? Charset.forName(declared.group(1))
				: StandardCharsets.UTF_8;
	}

	private static void put(ZipOutputStream out, String name, String content, Charset encoding) throws IOException {
		out.putNextEntry(new ZipEntry(name));
		out.write(content.getBytes(encoding));
		out.closeEntry();
	}
}
