package jmt.fx.editor;

import javafx.scene.paint.Color;

/** Size and colour of a station on the canvas, by station type (sizes follow the Swing cells where known). */
final class StationShapes {

	private StationShapes() {
	}

	static double width(String type) {
		switch (type) {
			case "Source": return 66;
			case "Sink": return 48;
			case "Server": return 90;
			default: return 70;
		}
	}

	static double height(String type) {
		return "Server".equals(type) ? 59 : 52;
	}

	static Color fill(String type) {
		switch (type) {
			case "Source": return Color.rgb(198, 232, 198);
			case "Sink": return Color.rgb(240, 200, 200);
			case "Server": return Color.rgb(200, 215, 240);
			case "Delay": return Color.rgb(240, 230, 190);
			case "Router": case "ClassSwitch": return Color.rgb(225, 210, 240);
			case "Fork": case "Join": return Color.rgb(205, 235, 235);
			case "Place": case "Transition": return Color.rgb(235, 235, 235);
			default: return Color.rgb(232, 238, 247);
		}
	}
}
