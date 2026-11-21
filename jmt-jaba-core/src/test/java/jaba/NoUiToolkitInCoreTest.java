package jaba;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** The core module must stay free of UI toolkit classes so the view layer can change. */
class NoUiToolkitInCoreTest {

	private static final Pattern UI_IMPORT = Pattern.compile("^import\\s+(static\\s+)?(javax\\.swing|java\\.awt(?!\\.geom\\.|\\.Point;|\\.Rectangle;))\\.", Pattern.MULTILINE);

	@Test
	void sourcesOnlyUseHeadlessAwtGeometry() throws IOException {
		List<Path> offenders;
		try (Stream<Path> files = Files.walk(Paths.get("src/main/java"))) {
			offenders = files.filter(p -> p.toString().endsWith(".java")).filter(p -> {
				try {
					return UI_IMPORT.matcher(new String(Files.readAllBytes(p), "UTF-8")).find();
				} catch (IOException e) {
					throw new RuntimeException(e);
				}
			}).collect(Collectors.toList());
		}
		assertTrue(offenders.isEmpty(), "UI-toolkit imports in core (java.awt.geom, Point, Rectangle are allowed): " + offenders);
	}
}
