package jmt.framework.gui.report;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.io.File;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Function;

import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import common.Defaults;
import log.JSimLogger;

/** Where a report starts: a failing run, a crash or the Help menu. JMT itself sends nothing. */
public final class BugReporter {

	public static final String MENU_ITEM = "Report a bug…";

	private static final Set<String> OFFERED = new HashSet<String>();
	private static final String MARK = "JMT session " + UUID.randomUUID();
	private static long logStart;
	private static boolean installed;
	private static boolean open;
	private static boolean asking;

	private BugReporter() {
	}

	/** Remembers where this session's log begins and offers a report on an unexpected error. */
	public static synchronized void install() {
		if (installed) {
			return;
		}
		installed = true;
		logStart = logFile().length();
		JSimLogger.getRootLogger().info(MARK);
		Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
			public void uncaughtException(Thread thread, final Throwable fault) {
				System.err.print("Exception in thread \"" + thread.getName() + "\" ");
				fault.printStackTrace();
				if (!GraphicsEnvironment.isHeadless()) {
					SwingUtilities.invokeLater(new Runnable() {
						public void run() {
							offer(fault);
						}
					});
				}
			}
		});
	}

	/** Asks once about each fault, and one question at a time; to be called on the event thread. */
	static void offer(Throwable fault) {
		// not counted as asked while another question is on screen, so that it comes back later
		if (asking || open || !firstTime(fault)) {
			return;
		}
		Component window = activeWindow();
		BugReportSource source = sourceOf(window);
		if (source == null) {
			source = onlySource(Window.getWindows());
		}
		showError(window, "JMT ran into an unexpected error:\n" + fault, "Unexpected error", source, fault);
	}

	/** @return the one open window that has a model, or null if there is none or there are several */
	static BugReportSource onlySource(Window[] windows) {
		BugReportSource only = null;
		for (Window window : windows) {
			if (window.isShowing() && window instanceof BugReportSource) {
				if (only != null) {
					return null;
				}
				only = (BugReportSource) window;
			}
		}
		return only;
	}

	/** @return false for a fault, the same kind from the same place, that was offered before */
	static synchronized boolean firstTime(Throwable fault) {
		StackTraceElement[] trace = fault.getStackTrace();
		return OFFERED.add(fault.getClass().getName() + (trace.length > 0 ? " at " + trace[0] : ""));
	}

	/** Shows an error as before, with the choice to report it. */
	public static void showError(final Component parent, final String message, final String title,
			final BugReportSource source, final Throwable cause) {
		if (GraphicsEnvironment.isHeadless()) {
			System.err.println(title + ": " + message);
			return;
		}
		if (!SwingUtilities.isEventDispatchThread()) {
			try {
				SwingUtilities.invokeAndWait(new Runnable() {
					public void run() {
						showError(parent, message, title, source, cause);
					}
				});
			} catch (Exception e) {
				e.printStackTrace();
			}
			return;
		}
		final String text = message != null ? message : String.valueOf(cause);
		Object[] options = { "OK", MENU_ITEM };
		int chosen;
		boolean wasAsking = asking;
		asking = true;
		try {
			chosen = JOptionPane.showOptionDialog(parent, text, title, JOptionPane.DEFAULT_OPTION,
					JOptionPane.ERROR_MESSAGE, null, options, options[0]);
		} finally {
			asking = wasAsking;
		}
		if (chosen == 1) {
			report(parent, source, text, cause);
		}
	}

	/** Opens the report window. */
	public static void report(final Component parent, final BugReportSource source, final String message,
			final Throwable cause) {
		onlyOne(new Runnable() {
			public void run() {
				final ReportConfig config = ReportConfig.load();
				final File settings = new File(Defaults.getWorkingPath(), "defaults.conf");
				ReportDialog.show(parent, config, new Callable<Scrubber>() {
					public Scrubber call() {
						return Scrubber.forThisComputer();
					}
				}, new Function<Scrubber, Diagnostics>() {
					public Diagnostics apply(Scrubber scrubber) {
						return new DiagnosticCollector(scrubber, config).source(source).failure(message, cause)
								.log(logFile(), logStart, MARK).settings(settings).collect();
					}
				});
			}
		});
	}

	static void onlyOne(Runnable window) {
		if (open) {
			return;
		}
		open = true;
		try {
			window.run();
		} finally {
			open = false;
		}
	}

	/** @return the component or the nearest of its owners that can hand over a model, or null */
	public static BugReportSource sourceOf(Component component) {
		for (Component c = component; c != null; c = c.getParent()) {
			if (c instanceof BugReportSource) {
				return (BugReportSource) c;
			}
		}
		return null;
	}

	public static Component activeWindow() {
		return KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
	}

	/** @return the item for a Help menu */
	public static JMenuItem menuItem() {
		// an action with a description, like every other item: JWAT reads it from all of them
		Action action = new AbstractAction(MENU_ITEM) {
			public void actionPerformed(ActionEvent e) {
				// the window that owns the menu, not the popup the item sits in
				Component window = activeWindow();
				report(window, sourceOf(window), null, null);
			}
		};
		action.putValue(Action.SHORT_DESCRIPTION, "Send what is needed to reproduce a problem");
		return new JMenuItem(action);
	}

	private static File logFile() {
		return new File(Defaults.getWorkingPath(), "JSIM.log");
	}
}
