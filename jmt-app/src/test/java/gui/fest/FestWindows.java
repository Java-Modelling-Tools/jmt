package gui.fest;

import java.awt.Window;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import org.fest.swing.timing.Condition;
import org.fest.swing.timing.Pause;
import org.fest.swing.timing.Timeout;

/** Window lookup for the FEST tests. */
final class FestWindows {

	private FestWindows() {
	}

	/**
	 * Waits for a showing window of the given type. The tools build and show their windows themselves,
	 * and FEST's window finder does not always see them, so the windows are taken from AWT. Use the
	 * window where it shows itself: moving or packing it, as FrameFixture.show() does, races with the
	 * X server when there is no window manager (xvfb), and a click can then land where a component was.
	 */
	static <T extends Window> T showing(final Class<T> type) {
		final List<T> found = new CopyOnWriteArrayList<T>();
		Pause.pause(new Condition(type.getSimpleName() + " to show") {
			@Override
			public boolean test() {
				for (Window w : Window.getWindows()) {
					if (type.isInstance(w) && w.isShowing()) {
						found.add(type.cast(w));
						return true;
					}
				}
				return false;
			}
		}, Timeout.timeout(20, TimeUnit.SECONDS));
		return found.get(0);
	}
}
