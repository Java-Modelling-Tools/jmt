package common.xml;

import java.io.File;
import java.io.FilenameFilter;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import jmt.common.MD5Checksum;
import jsimgraph.template.TemplateData;

/**
 * File operations on the local JSIMgraph model templates (.jsimgt files).
 */
public class TemplateFileOperation {

	private static final String[] BUNDLED = { "Parallel", "ThreeTierIntranet", "Ceph", "RAID" };

	/** Present once the folder has been set up: from then on its content is the user's, even when empty. */
	private static final String SET_UP = ".bundled";

	/** Puts the official templates into a new templates folder, the first time only. */
	public static void installBundledTemplates(String dir) {
		File folder = new File(dir);
		folder.mkdirs();
		File marker = new File(folder, SET_UP);
		if (marker.exists()) {
			return;
		}
		try {
			marker.createNewFile();
		} catch (IOException e) {
			e.printStackTrace();
		}
		String[] present = folder.list(new FilenameFilter() {
			public boolean accept(File d, String name) {
				return name.toLowerCase().endsWith(".jsimgt");
			}
		});
		if (present != null && present.length > 0) {
			return;
		}
		for (String n : BUNDLED) {
			try (InputStream in = TemplateFileOperation.class.getResourceAsStream("/jsimgraph/jsimgt/examples/" + n + ".jsimgt")) {
				if (in != null) {
					java.nio.file.Files.copy(in, new File(folder, n + ".jsimgt").toPath());
				}
			} catch (IOException e) {
				e.printStackTrace();
			}
		}
	}

	// find all available local templates
	public static File[] findTemplateFiles(String dir) {
		File folder = new File(dir);
		if (!folder.exists()) {
			folder.mkdir();
		}
		File[] listOfFiles = folder.listFiles(new FilenameFilter() {
			@Override
			public boolean accept(File dir, String name) {
				return name.toLowerCase().endsWith(".jsimgt");
			}

		});
		return listOfFiles;
	}

	/** @deprecated jar templates are no longer supported; templates are .jsimgt files. */

	public static TemplateData[] readTemplates(String dir) {
		File[] files = findTemplateFiles(dir);
		int tempNum = files.length;
		List<TemplateData> found = new ArrayList<>();

		for (int i = 0; i < tempNum; i++) {
			TemplateData temp = new TemplateData();
			try {
				File tempFile = files[i];
				temp.setFile(tempFile);

				java.io.InputStream in = new java.io.FileInputStream(tempFile);
				jsimgraph.jsimgt.TemplateSpec.Meta meta;
				try {
					meta = jsimgraph.jsimgt.JsimgtParser.parse(in).meta();
				} finally {
					in.close();
				}
				temp.setName(meta.name);
				temp.setFileName(tempFile.getName());
				temp.setAuthor(meta.author);
				temp.setVersion(meta.version);
				temp.setDate(meta.date);
				temp.setShortDescription(meta.description);
				temp.setToolTip(meta.tooltip);
				temp.setUpdateAddress("");
				temp.setDescriptionAddress("");
				temp.setMd5(MD5Checksum.getMD5Checksum(tempFile
						.getAbsolutePath()));
			} catch (Exception e) {
				continue;
			}
			found.add(temp);
		}

		return found.toArray(new TemplateData[found.size()]);
	}

}
