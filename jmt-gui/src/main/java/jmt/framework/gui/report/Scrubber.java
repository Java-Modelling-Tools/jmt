package jmt.framework.gui.report;

import java.io.File;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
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

	// a name may hold spaces: then a separator, or the end of an XML value, has to follow it
	private static final String PERSON = "(?:[^\\\\/\"'<>\\s]+(?: [^\\\\/\"'<>\\s]+){1,2}(?=[\\\\/\"<])|[^\\\\/\"'<>\\s]+)";
	private static final Pattern ANY_HOME = Pattern.compile(
			"(?:" + DRIVE + SEPARATOR + "(?i:Users)" + SEPARATOR + "|/(?:home|Users)/)" + PERSON);
	private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");

	/** Cannot be anything but a credential, so they are removed even from a model. */
	private static final Pattern KNOWN_TOKEN = Pattern
			.compile("\\b(?:gh[pousr]_[A-Za-z0-9]{20,}|github_pat_[A-Za-z0-9_]{20,}|AKIA[0-9A-Z]{16})\\b");
	private static final Pattern URL_LOGIN = Pattern.compile("(?<=://)[^/\\s\"'<>@]+:[^/\\s\"'<>@]+(?=@)");
	/** "password=x", "api_key": "x", "Authorization: Bearer x"; not "tokens: 5", which Petri nets write. */
	private static final Pattern NAMED_SECRET = Pattern.compile(
			"(?i)((?:password|passwd|pwd|secret|token|api[_.-]?key|access[_.-]?key|authorization)[\"']?\\s*[=:]\\s*[\"']?"
					+ "(?:(?:bearer|basic)\\s+)?)[^\\s\"',;<>&]+");

	private final Pattern home;
	private final String user;
	private final String host;

	public Scrubber(String home, String user, String host) {
		this.home = homePattern(home);
		this.user = user;
		this.host = host;
	}

	public static Scrubber forThisComputer() {
		return new Scrubber(System.getProperty("user.home"), System.getProperty("user.name"), computerName());
	}

	/** Asked of this computer only: looking the name up could stall, and would use the network. */
	static String computerName() {
		for (String variable : new String[] { "COMPUTERNAME", "HOSTNAME" }) {
			String name = System.getenv(variable);
			if (name != null && !name.trim().isEmpty()) {
				return name.trim();
			}
		}
		try {
			File file = new File("/etc/hostname");
			if (file.isFile()) {
				String name = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8).trim();
				if (!name.isEmpty()) {
					return name;
				}
			}
			Process process = new ProcessBuilder("hostname").start();
			if (process.waitFor(2, TimeUnit.SECONDS)) {
				try (BufferedReader out = new BufferedReader(
						new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
					String name = out.readLine();
					return name == null ? null : name.trim();
				}
			}
			process.destroy();
		} catch (Exception e) {
			e.printStackTrace();
		}
		return null;
	}

	/** For logs, settings and descriptions: paths, addresses and the user and computer names. */
	public String text(String text) {
		String clean = NAMED_SECRET.matcher(model(text)).replaceAll("$1_removed_");
		return word(word(clean, host, "_host_"), user, "_user_");
	}

	/**
	 * For a model file: paths and addresses only. A name elsewhere in a model is one the user chose,
	 * and replacing words there could stop it from loading.
	 */
	public String model(String text) {
		if (text == null) {
			return "";
		}
		String clean = KNOWN_TOKEN.matcher(text).replaceAll("_removed_");
		// before the email addresses: a login in a URL looks like one
		clean = URL_LOGIN.matcher(clean).replaceAll("_removed_");
		if (home != null) {
			clean = home.matcher(clean).replaceAll("~");
		}
		clean = ANY_HOME.matcher(clean).replaceAll("~");
		clean = EMAIL.matcher(clean).replaceAll("_email_");
		// a folder named after the user, on a share or another drive
		if (isTelling(user)) {
			clean = Pattern.compile("(?<=[\\\\/])" + Pattern.quote(user) + "(?=[\\\\/])", Pattern.CASE_INSENSITIVE)
					.matcher(clean).replaceAll("_user_");
		}
		return clean;
	}

	/** @return true if the name is long and unusual enough to be replaced */
	private static boolean isTelling(String name) {
		return name != null && name.length() >= 3 && !WORDS.contains(name.toLowerCase());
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
		if (!isTelling(name)) {
			return text;
		}
		Pattern pattern = Pattern.compile("(?<![A-Za-z0-9])" + Pattern.quote(name) + "(?![A-Za-z0-9])",
				Pattern.CASE_INSENSITIVE);
		return pattern.matcher(text).replaceAll(Matcher.quoteReplacement(placeholder));
	}
}
