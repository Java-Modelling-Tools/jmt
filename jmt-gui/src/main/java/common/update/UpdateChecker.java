package common.update;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;
import java.util.prefs.Preferences;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;

/**
 * Swing-free logic of the update check: which release is the newest, whether it is newer than the
 * running one, which version the user chose to skip, and how this copy of JMT was installed.
 */
public class UpdateChecker {

	/** How the running JMT was obtained, which decides what "Download" fetches. */
	public enum InstallKind {
		/** A JMT-singlejar-x.y.z.jar run directly. */
		SINGLEJAR,
		/** JMT.jar inside a folder created by the installer. */
		INSTALLED,
		/** Classes folder, IDE run or renamed jar: only the download page can be offered. */
		OTHER
	}

	static final String SKIPPED_VERSION_KEY = "skippedVersion";

	private static final Pattern VERSION = Pattern.compile("(\\d+)\\.(\\d+)\\.(\\d+)(?:-BETA(\\d+))?");
	private static final Pattern FOLDER_VERSION = Pattern.compile("/JMT-(\\d+\\.\\d+\\.\\d+(?:-BETA\\d+)?)/");

	private final Preferences prefs;

	public UpdateChecker(Preferences prefs) {
		this.prefs = prefs;
	}

	/**
	 * Reads the SourceForge RSS feed and returns the highest version among the items stored in a
	 * JMT-x.y.z folder (not the newest item: an upload into an old folder must not hide a release).
	 * @throws IOException if the feed cannot be read or parsed
	 */
	public static Optional<String> parseLatestVersion(InputStream rss) throws IOException {
		Document doc;
		try {
			DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
			dbf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
			dbf.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
			doc = dbf.newDocumentBuilder().parse(rss);
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			throw new IOException("Cannot parse the release feed", e);
		}
		String best = null;
		NodeList items = doc.getElementsByTagName("item");
		for (int i = 0; i < items.getLength(); i++) {
			NodeList titles = ((org.w3c.dom.Element) items.item(i)).getElementsByTagName("title");
			if (titles.getLength() == 0) {
				continue;
			}
			Matcher m = FOLDER_VERSION.matcher(titles.item(0).getTextContent());
			if (m.find() && (best == null || compareVersions(m.group(1), best) > 0)) {
				best = m.group(1);
			}
		}
		return Optional.ofNullable(best);
	}

	/**
	 * Orders two versions: numeric parts first, then a release is newer than a beta of the same
	 * number, then beta numbers.
	 * @throws IllegalArgumentException if a version is not x.y.z or x.y.z-BETAn
	 */
	public static int compareVersions(String a, String b) {
		long[] va = parse(a);
		long[] vb = parse(b);
		for (int i = 0; i < va.length; i++) {
			if (va[i] != vb[i]) {
				return va[i] < vb[i] ? -1 : 1;
			}
		}
		return 0;
	}

	/** Parses to {major, minor, patch, beta}, with beta = Long.MAX_VALUE for a release. */
	private static long[] parse(String v) {
		Matcher m = v == null ? null : VERSION.matcher(v.trim());
		if (m == null || !m.matches()) {
			throw new IllegalArgumentException("Not a JMT version: " + v);
		}
		long beta = m.group(4) == null ? Long.MAX_VALUE : Long.parseLong(m.group(4));
		return new long[] { Long.parseLong(m.group(1)), Long.parseLong(m.group(2)), Long.parseLong(m.group(3)), beta };
	}

	/** True if latest is newer than running; false when either cannot be parsed. */
	public static boolean isNewer(String latest, String running) {
		try {
			return compareVersions(latest, running) > 0;
		} catch (IllegalArgumentException e) {
			return false;
		}
	}

	/** Install kind from the path of the jar or folder the JMT classes are loaded from. */
	public static InstallKind installKind(String codeSourcePath) {
		String name = new File(codeSourcePath).getName();
		if (name.startsWith("JMT-singlejar-") && name.endsWith(".jar")) {
			return InstallKind.SINGLEJAR;
		}
		if (name.equals("JMT.jar")) {
			return InstallKind.INSTALLED;
		}
		return InstallKind.OTHER;
	}

	/** Install kind of the running JMT, OTHER when its location cannot be found. */
	public static InstallKind detectInstallKind() {
		File jar = runningLocation();
		return jar == null ? InstallKind.OTHER : installKind(jar.getPath());
	}

	/** The jar (or classes folder) the JMT classes are loaded from, or null if unknown. */
	public static File runningLocation() {
		try {
			return new File(UpdateChecker.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		} catch (Exception e) {
			return null;
		}
	}

	/** The version the user chose to skip, or null. */
	public String skippedVersion() {
		return prefs.get(SKIPPED_VERSION_KEY, null);
	}

	/** Remembers that the user does not want to hear about this version again. */
	public void skip(String version) {
		prefs.put(SKIPPED_VERSION_KEY, version);
	}

	/** True if the startup check should show a notice for latest. */
	public boolean shouldNotifyAtStartup(String latest, String running) {
		return isNewer(latest, running) && !latest.trim().equals(skippedVersion());
	}
}
