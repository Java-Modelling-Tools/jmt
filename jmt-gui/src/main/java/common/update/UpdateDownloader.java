package common.update;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InterruptedIOException;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Optional;

/**
 * Network side of the update check: the SourceForge release feed, the release notes of a version
 * and the download of the new jar.
 */
public class UpdateDownloader {

	/** Receives download progress; returning false cancels the download. */
	public interface ProgressListener {
		/** @param total the size in bytes, or -1 when unknown */
		boolean progress(long done, long total);
	}

	static final String RSS_URL = "https://sourceforge.net/projects/jmt/rss";
	static final String FILES_BASE_URL = "https://sourceforge.net/projects/jmt/files/jmt/";
	static final String NOTES_FILE = "README.textile";

	private static final int CONNECT_TIMEOUT_MS = 5000;
	private static final int READ_TIMEOUT_MS = 10000;
	private static final int MAX_REDIRECTS = 5;
	private static final byte[] ZIP_MAGIC = { 'P', 'K', 3, 4 };

	private final String runningVersion;
	private final String rssUrl;
	private final String filesBaseUrl;

	public UpdateDownloader(String runningVersion) {
		this(runningVersion, RSS_URL, FILES_BASE_URL);
	}

	public UpdateDownloader(String runningVersion, String rssUrl, String filesBaseUrl) {
		this.runningVersion = runningVersion;
		this.rssUrl = rssUrl;
		this.filesBaseUrl = filesBaseUrl;
	}

	public Optional<String> latestVersion() throws IOException {
		HttpURLConnection c = open(rssUrl);
		try (InputStream in = c.getInputStream()) {
			return UpdateChecker.parseLatestVersion(in);
		} finally {
			c.disconnect();
		}
	}

	/** The README.textile of a release, or "" if it is missing or cannot be read. */
	public String releaseNotes(String version) {
		try {
			HttpURLConnection c = open(fileUrl(version, NOTES_FILE));
			try (InputStream in = c.getInputStream()) {
				ByteArrayOutputStream out = new ByteArrayOutputStream();
				copy(in, out, -1, null);
				return new String(out.toByteArray(), StandardCharsets.UTF_8);
			} finally {
				c.disconnect();
			}
		} catch (IOException e) {
			return "";
		}
	}

	public String fileUrl(String version, String fileName) {
		return filesBaseUrl + "JMT-" + version + "/" + fileName + "/download";
	}

	public String folderUrl(String version) {
		return filesBaseUrl + "JMT-" + version + "/";
	}

	public static String fileName(String version, UpdateChecker.InstallKind kind) {
		switch (kind) {
		case SINGLEJAR:
			return "JMT-singlejar-" + version + ".jar";
		case INSTALLED:
			return "JMT-installer-" + version + ".jar";
		default:
			throw new IllegalArgumentException("Nothing to download for " + kind);
		}
	}

	/** Where the download goes: next to a singlejar when possible, the temp folder for the installer. */
	public static Path targetDir(UpdateChecker.InstallKind kind, Path runningJar) {
		if (kind == UpdateChecker.InstallKind.SINGLEJAR) {
			Path dir = runningJar == null ? null : runningJar.toAbsolutePath().getParent();
			if (dir != null && Files.isWritable(dir)) {
				return dir;
			}
			Path home = Paths.get(System.getProperty("user.home"));
			Path downloads = home.resolve("Downloads");
			return Files.isDirectory(downloads) ? downloads : home;
		}
		return Paths.get(System.getProperty("java.io.tmpdir"));
	}

	/**
	 * Downloads the file for this install kind into targetDir, through a .part file that is renamed
	 * only once complete and checked to be a jar.
	 * @throws InterruptedIOException if the listener cancelled
	 * @throws IOException on network errors or when the server did not send a jar
	 */
	public Path download(String version, UpdateChecker.InstallKind kind, Path targetDir, ProgressListener listener)
			throws IOException {
		String name = fileName(version, kind);
		Path part = targetDir.resolve(name + ".part");
		Path target = targetDir.resolve(name);
		HttpURLConnection c = open(fileUrl(version, name));
		boolean done = false;
		try (InputStream in = c.getInputStream(); OutputStream out = Files.newOutputStream(part)) {
			copy(in, out, c.getContentLengthLong(), listener);
			done = true;
		} finally {
			c.disconnect();
			if (!done) {
				Files.deleteIfExists(part);
			}
		}
		if (!startsWithZipMagic(part)) {
			Files.delete(part);
			throw new IOException("not a JMT jar");
		}
		return Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
	}

	private static boolean startsWithZipMagic(Path file) throws IOException {
		byte[] head = new byte[ZIP_MAGIC.length];
		try (InputStream in = Files.newInputStream(file)) {
			int n = 0;
			for (int r; n < head.length && (r = in.read(head, n, head.length - n)) > 0;) {
				n += r;
			}
			return n == head.length && java.util.Arrays.equals(head, ZIP_MAGIC);
		}
	}

	private static void copy(InputStream in, OutputStream out, long total, ProgressListener listener) throws IOException {
		byte[] buf = new byte[64 * 1024];
		long done = 0;
		for (int r; (r = in.read(buf)) > 0;) {
			out.write(buf, 0, r);
			done += r;
			if (listener != null && !listener.progress(done, total)) {
				throw new InterruptedIOException("Download cancelled");
			}
		}
	}

	/** Opens a GET connection, following redirects across hosts and schemes (HttpURLConnection does not). */
	private HttpURLConnection open(String url) throws IOException {
		URL current = new URL(url);
		for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
			HttpURLConnection c = (HttpURLConnection) current.openConnection();
			c.setInstanceFollowRedirects(false);
			c.setConnectTimeout(CONNECT_TIMEOUT_MS);
			c.setReadTimeout(READ_TIMEOUT_MS);
			c.setRequestProperty("User-Agent", "JMT/" + runningVersion);
			int status = c.getResponseCode();
			if (status >= 300 && status < 400 && status != 304 && c.getHeaderField("Location") != null) {
				current = new URL(current, c.getHeaderField("Location"));
				c.disconnect();
				continue;
			}
			if (status == HttpURLConnection.HTTP_NOT_FOUND) {
				c.disconnect();
				throw new FileNotFoundException(current.toString());
			}
			if (status != HttpURLConnection.HTTP_OK) {
				c.disconnect();
				throw new IOException("HTTP " + status + " for " + current);
			}
			return c;
		}
		throw new IOException("Too many redirects for " + url);
	}
}
