package gui.fest;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import common.update.UpdateChecker;
import common.update.UpdateDownloader;

/** Replaces the SourceForge feed and downloads in GUI tests: scripted answers, no network. */
class StubUpdateDownloader extends UpdateDownloader {

	enum Download { SUCCEED, FAIL, WAIT_FOR_CANCEL }

	private final String latest;
	private final IOException feedFailure;
	private final String notes;
	Download download = Download.SUCCEED;
	final AtomicInteger feedReads = new AtomicInteger();

	StubUpdateDownloader(String latest, IOException feedFailure, String notes) {
		super("1.5.1", "http://stub.invalid/rss", "http://stub.invalid/files/");
		this.latest = latest;
		this.feedFailure = feedFailure;
		this.notes = notes;
	}

	@Override
	public Optional<String> latestVersion() throws IOException {
		feedReads.incrementAndGet();
		if (feedFailure != null) {
			throw feedFailure;
		}
		return Optional.ofNullable(latest);
	}

	@Override
	public String releaseNotes(String version) {
		return notes;
	}

	@Override
	public Path download(String version, UpdateChecker.InstallKind kind, Path targetDir, ProgressListener listener) throws IOException {
		switch (download) {
		case FAIL:
			throw new IOException("server sent an HTML page");
		case WAIT_FOR_CANCEL:
			for (int i = 0; i < 1000; i++) { // at most 20 s
				if (!listener.progress(i, 1000)) {
					throw new InterruptedIOException("cancelled");
				}
				try {
					Thread.sleep(20);
				} catch (InterruptedException e) {
					throw new InterruptedIOException("interrupted");
				}
			}
			throw new IOException("never cancelled");
		default:
			listener.progress(50, 100);
			listener.progress(100, 100);
			return targetDir.resolve(fileName(version, kind));
		}
	}
}
