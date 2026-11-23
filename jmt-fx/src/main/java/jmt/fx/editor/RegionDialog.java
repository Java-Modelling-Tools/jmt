package jmt.fx.editor;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import jmt.fx.editor.GraphDocument.ClassRegion;
import jmt.fx.editor.GraphDocument.Region;

/** The blocking region dialog: its name, how many jobs it admits in all, and per class how many and whether the others are dropped. */
final class RegionDialog {

	private RegionDialog() {
	}

	/** Edits the region; returns true when it was changed or deleted. */
	static boolean edit(GraphDocument doc, Region region) {
		TextField name = new TextField(region.name());
		name.setId("region-name");
		TextField max = new TextField(String.valueOf(region.maxJobs()));
		max.setId("region-max");
		GridPane g = new GridPane();
		g.setHgap(8);
		g.setVgap(8);
		g.addRow(0, new Label("Name"), name);
		g.addRow(1, new Label("Max jobs in the region (-1 = no limit)"), max);
		List<TextField> limits = new ArrayList<>();
		List<CheckBox> drops = new ArrayList<>();
		int row = 2;
		for (ClassRegion c : region.classes()) {
			TextField f = new TextField(String.valueOf(c.maxJobs()));
			f.setId("region-max-" + c.className());
			CheckBox d = new CheckBox("Drop the jobs that do not fit");
			d.setSelected(c.drop());
			d.setId("region-drop-" + c.className());
			g.addRow(row++, new Label("Max jobs, " + c.className() + " (-1 = no limit)"), f, d);
			limits.add(f);
			drops.add(d);
		}
		Label stations = new Label("Stations: " + doc.stations().stream().filter(s -> region.stations().contains(s.key())).map(GraphDocument.Station::name)
				.collect(java.util.stream.Collectors.joining(", ")));
		stations.setWrapText(true);
		Button delete = new Button("Delete region");
		delete.setId("region-delete");
		boolean[] deleted = new boolean[1];
		Dialog<javafx.scene.control.ButtonType> d = new Dialog<>();
		d.setTitle("Blocking region");
		d.getDialogPane().setContent(new VBox(10, stations, g, delete));
		delete.setOnAction(e -> {
			deleted[0] = true;
			d.setResult(ParamDialogs.DONE);
			d.close();
		});
		ParamDialogs.done(d);
		var r = d.showAndWait();
		if (deleted[0]) {
			doc.deleteRegion(region.key());
			return true;
		}
		if (r.isEmpty() || r.get() != ParamDialogs.DONE) {
			return false;
		}
		try {
			List<ClassRegion> classes = new ArrayList<>();
			for (int i = 0; i < region.classes().size(); i++) {
				classes.add(new ClassRegion(region.classes().get(i).className(), integer(limits.get(i).getText()), drops.get(i).isSelected()));
			}
			doc.setRegion(new Region(region.key(), name.getText(), region.stations(), integer(max.getText()), classes));
			return true;
		} catch (IllegalArgumentException e) {
			new Alert(Alert.AlertType.ERROR, e.getMessage()).showAndWait();
			return false;
		}
	}

	private static int integer(String text) {
		try {
			return Integer.parseInt(text.trim());
		} catch (NumberFormatException e) {
			throw new IllegalArgumentException("Limits must be whole numbers (-1 for no limit).");
		}
	}
}
