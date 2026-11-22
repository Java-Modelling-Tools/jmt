package jmt.fx.editor;

import java.util.List;
import java.util.Optional;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

import jmt.fx.editor.GraphDocument.ClassParams;
import jmt.fx.editor.GraphDocument.Station;
import jmt.fx.editor.GraphDocument.StationParams;

/** Parameter dialogs for stations and classes. Each applies its edits to the document only on OK, as one undoable change. */
final class ParamDialogs {

	private ParamDialogs() {
	}

	private static GridPane grid() {
		GridPane g = new GridPane();
		g.setHgap(8);
		g.setVgap(8);
		return g;
	}

	private static TextField field(GridPane g, int row, String label, String value, String id) {
		TextField f = new TextField(value);
		f.setId(id);
		g.addRow(row, new Label(label), f);
		return f;
	}

	private static void error(String message) {
		new Alert(Alert.AlertType.ERROR, message).showAndWait();
	}

	private static double positive(String text, String what) {
		try {
			double v = Double.parseDouble(text.trim());
			if (v > 0) {
				return v;
			}
		} catch (NumberFormatException e) {
			// falls through to the message
		}
		throw new IllegalArgumentException(what + " must be a positive number.");
	}

	private static int positiveInt(String text, String what) {
		try {
			int v = Integer.parseInt(text.trim());
			if (v > 0) {
				return v;
			}
		} catch (NumberFormatException e) {
			// falls through to the message
		}
		throw new IllegalArgumentException(what + " must be a positive whole number.");
	}

	static void station(GraphDocument doc, EditorState state, Station s) {
		StationParams p = doc.stationParams(s.key());
		GridPane g = grid();
		TextField name = field(g, 0, "Name", s.name(), "param-name");
		TextField servers = p.servers() == null ? null : field(g, 1, "Number of servers", String.valueOf(p.servers()), "param-servers");
		TextField mean = p.serviceMean() == null ? null
				: field(g, 2, "Mean service time (exponential, all classes)", String.valueOf(p.serviceMean()), "param-service");
		Dialog<ButtonType> d = new Dialog<>();
		d.setTitle(s.type() + " parameters");
		d.getDialogPane().setContent(g);
		d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
		Optional<ButtonType> r = d.showAndWait();
		if (r.isEmpty() || r.get() != ButtonType.OK) {
			return;
		}
		try {
			StationParams np = new StationParams(servers == null ? null : positiveInt(servers.getText(), "The number of servers"),
					mean == null ? null : positive(mean.getText(), "The service time"));
			state.rename(s.key(), name.getText());
			doc.setStationParams(s.key(), np);
		} catch (IllegalArgumentException e) {
			error(e.getMessage());
		}
	}

	/** Lets the user pick a class, then edit it. */
	static void chooseClass(GraphDocument doc) {
		List<String> names = doc.classNames();
		if (names.isEmpty()) {
			error("The model has no class yet. Use Model > Add open class.");
			return;
		}
		ChoiceDialog<String> pick = new ChoiceDialog<>(names.get(0), names);
		pick.setTitle("Edit class");
		pick.setHeaderText(null);
		pick.setContentText("Class:");
		pick.showAndWait().ifPresent(n -> classDialog(doc, names.indexOf(n)));
	}

	static void classDialog(GraphDocument doc, int index) {
		ClassParams c = doc.classes().get(index);
		GridPane g = grid();
		TextField name = field(g, 0, "Name", c.name(), "param-name");
		CheckBox open = new CheckBox("Open class (otherwise closed)");
		open.setSelected(c.open());
		open.setId("param-open");
		g.add(open, 1, 1);
		TextField rate = field(g, 2, "Arrival rate (open, exponential)", String.valueOf(c.rate()), "param-rate");
		TextField pop = field(g, 3, "Population (closed)", String.valueOf(c.population()), "param-population");
		rate.disableProperty().bind(open.selectedProperty().not());
		pop.disableProperty().bind(open.selectedProperty());
		Dialog<ButtonType> d = new Dialog<>();
		d.setTitle("Class parameters");
		d.getDialogPane().setContent(g);
		d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
		Optional<ButtonType> r = d.showAndWait();
		if (r.isEmpty() || r.get() != ButtonType.OK) {
			return;
		}
		try {
			if (name.getText().isBlank()) {
				throw new IllegalArgumentException("The name cannot be empty.");
			}
			boolean o = open.isSelected();
			doc.setClass(index, new ClassParams(name.getText().trim(), o, o ? positive(rate.getText(), "The arrival rate") : c.rate(),
					o ? c.population() : positiveInt(pop.getText(), "The population")));
		} catch (IllegalArgumentException e) {
			error(e.getMessage());
		}
	}
}
