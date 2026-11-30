package jmt.framework.gui.report;

import java.net.InetAddress;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Takes personal data out of the texts that go into a bug report. */
public class Scrubber {

	/** Names that are also ordinary words in a model or a log: replacing them would spoil the report. */
	private static final java.util.List<String> WORDS = Arrays.asList("root", "admin", "user", "node", "server",
			"model", "jmt", "sim", "test", "default");

	/** One separator, as written in a path, a Java string or a properties file. */
	private static final String SEPARATOR = "[\\\\/]+";
	private static final String DRIVE = "[A-Za-z](?:\\\\)?:";

	// a name may contain spaces on Windows, but then a separator has to follow it
	private static final Pattern ANY_HOME = Pattern.compile("(?:" + DRIVE + SEPARATOR + "Users" + SEPARATOR
			+ "(?:[^\\\\/\"'<>\\r\\n]+(?=[\\\\/])|[^\\\\/\"'<>\\s]+)" + "|/(?:home|Users)/[^\\\\/\"'<>\\s]+)");
	private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

	private final Pattern home;
	private final String user;
	private final String host;

	public Scrubber(String home, String user, String host) {
		this.home = homePattern(home);
		this.user = user;
		this.host = host;
	}

	public static Scrubber forThisComputer() {
		String host = System.getenv("COMPUTERNAME");
		if (host == null) {
			try {
				host = InetAddress.getLocalHost().getHostName();
			} catch (Exception e) {
				host = System.getenv("HOSTNAME");
			}
		}
		return new Scrubber(System.getProperty("user.home"), System.getProperty("user.name"), host);
	}

	/** For logs, settings and descriptions: paths, addresses and the user and computer names. */
	public String text(String text) {
		return word(word(model(text), host, "_host_"), user, "_user_");
	}

	/**
	 * For a model file: paths and addresses only. A name elsewhere in a model is one the user chose,
	 * and replacing words there could stop it from loading.
	 */
	public String model(String text) {
		if (text == null) {
			return "";
		}
		String clean = text;
		if (home != null) {
			clean = home.matcher(clean).replaceAll("~");
		}
		clean = ANY_HOME.matcher(clean).replaceAll("~");
		return EMAIL.matcher(clean).replaceAll("_email_");
	}

	private static Pattern homePattern(String home) {
		if (home == null || home.replaceAll("[\\\\/:]", "").length() < 2) {
			return null;
		}
		StringBuilder regex = new StringBuilder();
		for (String part : home.split("[\\\\/]+", -1)) {
			if (regex.length() > 0 || home.startsWith("/")) {
				regex.append(SEPARATOR);
			}
			if (part.endsWith(":")) {
				regex.append(DRIVE);
			} else if (!part.isEmpty()) {
				regex.append(Pattern.quote(part));
			}
		}
		// not the start of a longer name: /home/jane is not /home/janet
		return Pattern.compile(regex.toString().replace(SEPARATOR + SEPARATOR, SEPARATOR) + "(?![A-Za-z0-9_-])",
				Pattern.CASE_INSENSITIVE);
	}

	private static String word(String text, String name, String placeholder) {
		if (name == null || name.length() < 3 || WORDS.contains(name.toLowerCase())) {
			return text;
		}
		Pattern pattern = Pattern.compile("(?<![A-Za-z0-9])" + Pattern.quote(name) + "(?![A-Za-z0-9])",
				Pattern.CASE_INSENSITIVE);
		return pattern.matcher(text).replaceAll(Matcher.quoteReplacement(placeholder));
	}
}
