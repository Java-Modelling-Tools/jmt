package jmt.fx.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javafx.collections.FXCollections;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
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

	private static int capacity(String text) {
		try {
			int v = Integer.parseInt(text.trim());
			if (v == -1 || v > 0) {
				return v;
			}
		} catch (NumberFormatException e) {
			// falls through to the message
		}
		throw new IllegalArgumentException("The queue capacity must be a positive whole number, or -1 for unbounded.");
	}

	static void station(GraphDocument doc, EditorState state, Station s) {
		StationParams p = doc.stationParams(s.key());
		GraphDocument.Routing routing = doc.routing(s.key());
		GridPane g = grid();
		int row = 0;
		TextField name = field(g, row++, "Name", s.name(), "param-name");
		TextField servers = p.servers() == null ? null : field(g, row++, "Number of servers", String.valueOf(p.servers()), "param-servers");
		TextField cap = p.capacity() == null ? null : field(g, row++, "Queue capacity (-1 = unbounded)", String.valueOf(p.capacity()), "param-capacity");
		ChoiceBox<String> policy = null;
		if (p.policy() != null) {
			policy = new ChoiceBox<>(FXCollections.observableArrayList(GraphDocument.QUEUE_POLICIES));
			policy.setValue(p.policy());
			policy.setId("param-policy");
			g.addRow(row++, new Label("Queue policy"), policy);
		}
		List<TextField> means = new ArrayList<>();
		for (GraphDocument.ClassMean m : p.service()) {
			means.add(field(g, row++, "Mean service time, " + m.className() + " (exponential)", String.valueOf(m.mean()), "param-service-" + m.className()));
		}
		ChoiceBox<String> strategy = null;
		List<TextField> probs = new ArrayList<>();
		if (routing != null && !routing.targets().isEmpty()) {
			strategy = new ChoiceBox<>(FXCollections.observableArrayList(GraphDocument.ROUTING_STRATEGIES));
			strategy.setValue(routing.strategy());
			strategy.setId("param-routing");
			g.addRow(row++, new Label("Routing"), strategy);
			for (GraphDocument.RoutingTarget t : routing.targets()) {
				TextField f = field(g, row++, "  probability to " + t.name(), String.valueOf(t.probability()), "param-prob-" + t.name());
				f.disableProperty().bind(strategy.valueProperty().isNotEqualTo("Probabilities"));
				probs.add(f);
			}
		}
		Dialog<ButtonType> d = new Dialog<>();
		d.setTitle(s.type() + " parameters");
		d.getDialogPane().setContent(g);
		d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
		Optional<ButtonType> r = d.showAndWait();
		if (r.isEmpty() || r.get() != ButtonType.OK) {
			return;
		}
		try {
			List<GraphDocument.ClassMean> service = new ArrayList<>();
			for (int i = 0; i < means.size(); i++) {
				service.add(new GraphDocument.ClassMean(p.service().get(i).className(), positive(means.get(i).getText(), "The service time")));
			}
			StationParams np = new StationParams(servers == null ? null : positiveInt(servers.getText(), "The number of servers"),
					cap == null ? null : capacity(cap.getText()), policy == null ? null : policy.getValue(), service);
			GraphDocument.Routing nr = null;
			if (strategy != null) {
				List<GraphDocument.RoutingTarget> targets = new ArrayList<>();
				for (int i = 0; i < probs.size(); i++) {
					GraphDocument.RoutingTarget t = routing.targets().get(i);
					double v = t.probability();
					if (strategy.getValue().equals("Probabilities")) {
						try {
							v = Double.parseDouble(probs.get(i).getText().trim());
						} catch (NumberFormatException e) {
							v = -1;
						}
						if (v < 0) {
							throw new IllegalArgumentException("Routing probabilities must be numbers that are not negative.");
						}
					}
					targets.add(new GraphDocument.RoutingTarget(t.key(), t.name(), v));
				}
				nr = new GraphDocument.Routing(strategy.getValue(), targets);
			}
			state.rename(s.key(), name.getText());
			doc.setStationParams(s.key(), np);
			if (nr != null) {
				doc.setRouting(s.key(), nr);
			}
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
