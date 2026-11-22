package jmt.fx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import jmt.fx.DiagramLayout.Label;
import jmt.fx.DiagramLayout.Path;

class DiagramLayoutTest {

	/** The Swing screen runs at 1.25; its diagram panel is 440 * 1.25 wide. */
	private static final DiagramLayout L = new DiagramLayout(550, 1.25, 1.25);

	@Test
	void hasTheFourDiamondsTwoDotsAndFifteenLabelsOfTheSwingDiagram() {
		assertEquals(List.of("Methods", "Solution", "Model\nDefinition", "Model\nDefinition"),
				L.diamonds.stream().map(DiagramLayout.Diamond::text).toList());
		assertEquals(2, L.dots.size());
		assertEquals(15, L.labels.size());
	}

	@Test
	void sixConnectorsEndAtTheToolButtons() {
		// one arrow per tool: JSIMwiz, JSIMgraph, JMVA, JMCH, JABA, JWAT
		long atButtons = L.paths.stream().filter(p -> last(p).x() == L.endX).count();
		assertEquals(6, atButtons);
	}

	@Test
	void everyConnectorIsOrthogonal() {
		for (Path p : L.paths) {
			for (int i = 0; i + 1 < p.points().size(); i++) {
				var a = p.points().get(i);
				var b = p.points().get(i + 1);
				assertTrue(a.x() == b.x() || a.y() == b.y(), "diagonal segment " + a + " -> " + b);
			}
		}
	}

	@Test
	void arrowsEndAtTheScaledRightEdge() {
		assertEquals(550 - (int) (15 * 1.25), L.endX);
	}

	@Test
	void labelTextsMatchTheSwingScreen() {
		Set<String> texts = L.labels.stream().map(Label::text).collect(Collectors.toSet());
		assertTrue(texts.containsAll(Set.of("Models", "Workload", "Analysis", "Simulation", "Analytical", "MVA", "exact", "approximate",
				"Textual", "Graphical", "Classroom", "Helper", "Asymptotic", "bounds")));
	}

	@Test
	void smallLabelsAreExactApproximateAndBounds() {
		assertEquals(Set.of("exact", "approximate", "bounds"),
				L.labels.stream().filter(Label::small).map(Label::text).collect(Collectors.toSet()));
	}

	@Test
	void fontSizesFollowTheScale() {
		assertEquals(17, L.mainFontSize); // 14 * 1.25
		assertEquals(12, L.smallFontSize); // 10 * 1.25
		assertEquals(14, new DiagramLayout(440, 1.0, 1.0).mainFontSize);
		assertEquals(10, new DiagramLayout(440, 1.0, 1.0).smallFontSize);
		assertEquals(12, new DiagramLayout(440, 0.5, 0.5).mainFontSize); // never below 12
		assertEquals(9, new DiagramLayout(440, 0.5, 0.5).smallFontSize); // never below 9
	}

	private static DiagramLayout.P last(Path p) {
		return p.points().get(p.points().size() - 1);
	}
}
