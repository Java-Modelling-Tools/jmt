package jmt.fx;

import java.util.ArrayList;
import java.util.List;

/**
 * Geometry of the start-screen flowchart (models -> methods -> solution -> tools), a straight port of the
 * Swing {@code DiagramPanel}: same constants, same integer arithmetic. No drawing happens here.
 */
public final class DiagramLayout {

	public record P(int x, int y) {
	}

	/** Orthogonal connector; the last point carries an arrowhead. */
	public record Path(List<P> points) {
	}

	public record Diamond(int cx, int cy, int w, int h, String text) {
	}

	/** The black start dot, or the white split dot ({@code start == false}). */
	public record Dot(int x, int y, boolean start) {
	}

	public record Label(String text, int x, int y, boolean small) {
	}

	public static final int BUTTON_SIZE = 25;
	/** Y of each tool button's top, in order: JSIMwiz, JSIMgraph, JMVA, JMCH, JABA, JWAT (unscaled). */
	public static final int[] BASE_BUTTON_Y = { 5, 107, 205, 310, 410, 510 };

	private static final int OFFSET_START_X = 430, OFFSET_SPLIT_X = 380, OFFSET_METHODS_X = 280, OFFSET_SOLUTION_X = 180,
			OFFSET_DEF_X = 100;
	private static final int BASE_MAIN_LINE_Y = 285, BASE_METHODS_Y = 170, BASE_DEFTOP_Y = 70, BASE_DEFMID_Y = 150;
	private static final int TURN_DEF_OUT = 55, TURN_SOLUTION_OUT = 60;
	private static final int DIAMOND_W = 90, DIAMOND_H = 60;

	public final List<Path> paths = new ArrayList<>();
	public final List<Diamond> diamonds = new ArrayList<>();
	public final List<Dot> dots = new ArrayList<>();
	public final List<Label> labels = new ArrayList<>();
	/** Font size of the main labels (the small ones are 10 scaled, at least 9). */
	public final int mainFontSize, smallFontSize;
	public final int endX;

	private static int sc(int base, double scale) {
		return (int) (base * scale);
	}

	private void path(int... xy) {
		List<P> pts = new ArrayList<>();
		for (int i = 0; i < xy.length; i += 2) {
			pts.add(new P(xy[i], xy[i + 1]));
		}
		paths.add(new Path(pts));
	}

	/** @param width width of the diagram area; {@code wScale}, {@code hScale} the GUI scaling factors */
	public DiagramLayout(int width, double wScale, double hScale) {
		int btnHeight = (int) (BUTTON_SIZE * 2.0 * hScale);
		int jsimwizY = sc(BASE_BUTTON_Y[0], hScale), jsimgraphY = sc(BASE_BUTTON_Y[1], hScale), jmvaY = sc(BASE_BUTTON_Y[2], hScale),
				jmchY = sc(BASE_BUTTON_Y[3], hScale), jabaY = sc(BASE_BUTTON_Y[4], hScale), jwatY = sc(BASE_BUTTON_Y[5], hScale);

		int baseRight = width - (int) (15 * wScale);
		endX = baseRight;

		int startX = baseRight - sc(OFFSET_START_X, wScale);
		int splitX = baseRight - sc(OFFSET_SPLIT_X, wScale);
		int mainLineY = sc(BASE_MAIN_LINE_Y, hScale);
		int methodsX = baseRight - sc(OFFSET_METHODS_X, wScale);
		int methodsY = sc(BASE_METHODS_Y, hScale);
		int solutionX = baseRight - sc(OFFSET_SOLUTION_X, wScale);
		int solutionY = jmchY - (btnHeight / 2) - sc(12, hScale);
		int defX = baseRight - sc(OFFSET_DEF_X, wScale);
		int defTopY = sc(BASE_DEFTOP_Y, hScale);
		int defMidY = sc(BASE_DEFMID_Y, hScale);
		int turnDefOutX = defX + sc(TURN_DEF_OUT, wScale);
		int turnSolutionOutX = solutionX + sc(TURN_SOLUTION_OUT, wScale);

		int dW = sc(DIAMOND_W, wScale), dH = sc(DIAMOND_H, hScale), dx = dW / 2, dy = dH / 2;

		path(startX, mainLineY, splitX - sc(4, wScale), mainLineY);
		path(splitX, mainLineY, splitX, jwatY - sc(75, hScale), endX, jwatY - sc(75, hScale));
		path(splitX, mainLineY, splitX, methodsY, methodsX - dx, methodsY);
		path(methodsX, methodsY - dy, methodsX, defTopY, defX - dx, defTopY);
		path(methodsX, methodsY + dy, methodsX, solutionY, solutionX - dx, solutionY);
		path(defX, defTopY - dy, defX, jsimwizY + btnHeight / 2, endX, jsimwizY + btnHeight / 2);
		path(defX, defTopY + dy, defX, jsimgraphY + sc(7, hScale), endX, jsimgraphY + sc(7, hScale));
		path(defX, defMidY, defX, jmvaY - sc(20, hScale), endX, jmvaY - sc(20, hScale));
		path(solutionX + dx, solutionY, endX, solutionY);
		path(solutionX, solutionY + dy, solutionX, jabaY - (btnHeight / 2) - sc(32, hScale), endX, jabaY - (btnHeight / 2) - sc(32, hScale));
		path(solutionX, solutionY - dy, solutionX, defMidY, defX - dx, defMidY);

		dots.add(new Dot(startX, mainLineY, true));
		dots.add(new Dot(splitX, mainLineY, false));

		diamonds.add(new Diamond(methodsX, methodsY, dW, dH, "Methods"));
		diamonds.add(new Diamond(solutionX, solutionY, dW, dH, "Solution"));
		diamonds.add(new Diamond(defX, defTopY, dW, dH, "Model\nDefinition"));
		diamonds.add(new Diamond(defX, defMidY, dW, dH, "Model\nDefinition"));

		mainFontSize = (int) Math.max(12, 14 * wScale);
		smallFontSize = (int) Math.max(9, 10 * wScale);

		int modelsX = splitX - sc(20, wScale), modelsY = mainLineY - sc(50, hScale);
		int workloadX = modelsX - sc(5, wScale), workloadY1 = mainLineY + sc(55, hScale), workloadY2 = workloadY1 + sc(15, hScale);
		int simulationX = methodsX - sc(25, wScale), simulationY = methodsY - sc(60, hScale);
		int analyticalX = methodsX - sc(30, wScale), analyticalY = methodsY + sc(70, hScale);
		int mvaX = turnSolutionOutX - sc(75, wScale), mvaY = solutionY - sc(70, hScale), exactY = mvaY + sc(12, hScale),
				approxY = exactY + sc(12, hScale);
		int textualTopX = turnDefOutX - sc(25, wScale), textualTopY = jsimwizY + (btnHeight / 2) + sc(5, hScale);
		int graphicalX = turnDefOutX - sc(30, wScale), graphicalY = jsimgraphY + sc(10, hScale);
		int textualMidX = turnDefOutX - sc(30, wScale), textualMidY = jmvaY - sc(15, hScale);
		int markovX = turnSolutionOutX + sc(30, wScale), markovY1 = solutionY - sc(5, hScale), markovY2 = markovY1 + sc(15, hScale);
		int asymptoticX = solutionX - sc(30, wScale), asymptoticY1 = jabaY - (btnHeight / 2) - sc(70, hScale),
				asymptoticY2 = asymptoticY1 + sc(15, hScale);

		labels.add(new Label("Models", modelsX, modelsY, false));
		labels.add(new Label("Workload", workloadX, workloadY1, false));
		labels.add(new Label("Analysis", workloadX, workloadY2, false));
		labels.add(new Label("Simulation", simulationX, simulationY, false));
		labels.add(new Label("Analytical", analyticalX, analyticalY, false));
		labels.add(new Label("MVA", mvaX, mvaY, false));
		labels.add(new Label("exact", mvaX + sc(2, wScale), exactY, true));
		labels.add(new Label("approximate", mvaX - sc(15, wScale), approxY, true));
		labels.add(new Label("Textual", textualTopX, textualTopY, false));
		labels.add(new Label("Graphical", graphicalX, graphicalY, false));
		labels.add(new Label("Textual", textualMidX, textualMidY, false));
		labels.add(new Label("Classroom", markovX - sc(15, wScale), markovY1, false));
		labels.add(new Label("Helper", markovX + sc(3, wScale), markovY2, false));
		labels.add(new Label("Asymptotic", asymptoticX, asymptoticY1, false));
		labels.add(new Label("bounds", asymptoticX + sc(15, wScale), asymptoticY2, true));
	}
}
