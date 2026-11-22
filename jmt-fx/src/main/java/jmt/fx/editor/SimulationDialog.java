package jmt.fx.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javafx.collections.FXCollections;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import jmt.fx.editor.GraphDocument.Index;
import jmt.fx.editor.GraphDocument.SimSettings;

/** Simulation settings (seed, time cap) and the list of performance indices to estimate. */
final class SimulationDialog {

	private SimulationDialog() {
	}

	/** @return the new time cap in seconds, or the current one if cancelled */
	static int show(GraphDocument doc, int maxSeconds) {
		SimSettings s = doc.simSettings();
		CheckBox random = new CheckBox("Random seed");
		random.setSelected(s.randomSeed());
		random.setId("sim-random");
		TextField seed = new TextField(String.valueOf(s.seed()));
		seed.setId("sim-seed");
		seed.disableProperty().bind(random.selectedProperty());
		TextField cap = new TextField(String.valueOf(maxSeconds));
		cap.setId("sim-maxtime");
		GridPane g = new GridPane();
		g.setHgap(8);
		g.setVgap(8);
		g.add(random, 1, 0);
		g.addRow(1, new Label("Seed"), seed);
		g.addRow(2, new Label("Stop after (seconds)"), cap);

		ListView<Index> list = new ListView<>(FXCollections.observableArrayList(doc.indices()));
		list.setId("sim-indices");
		list.setPrefHeight(160);
		ChoiceBox<String> type = new ChoiceBox<>(FXCollections.observableArrayList(GraphDocument.INDEX_TYPES));
		type.setValue(GraphDocument.INDEX_TYPES.get(0));
		type.setId("sim-type");
		List<String> stations = new ArrayList<>(List.of(""));
		doc.stations().forEach(st -> stations.add(st.name()));
		ChoiceBox<String> station = new ChoiceBox<>(FXCollections.observableArrayList(stations));
		station.setValue("");
		station.setId("sim-station");
		List<String> classes = new ArrayList<>(List.of(""));
		classes.addAll(doc.classNames());
		ChoiceBox<String> cls = new ChoiceBox<>(FXCollections.observableArrayList(classes));
		cls.setValue("");
		cls.setId("sim-class");
		Button add = new Button("Add");
		add.setOnAction(e -> {
			boolean system = type.getValue().startsWith("System");
			list.getItems().add(new Index(type.getValue(), system ? "" : station.getValue(), cls.getValue()));
		});
		Button remove = new Button("Remove selected");
		remove.setOnAction(e -> list.getItems().remove(list.getSelectionModel().getSelectedItem()));
		VBox box = new VBox(8, g, new Label("Performance indices (station and class empty = all; system indices ignore the station)"),
				list, new HBox(6, type, station, cls, add), remove);

		Dialog<ButtonType> d = new Dialog<>();
		d.setTitle("Simulation settings");
		d.getDialogPane().setContent(box);
		d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
		Optional<ButtonType> r = d.showAndWait();
		if (r.isEmpty() || r.get() != ButtonType.OK) {
			return maxSeconds;
		}
		try {
			int secs = Integer.parseInt(cap.getText().trim());
			long sd = random.isSelected() ? s.seed() : Long.parseLong(seed.getText().trim());
			if (secs <= 0) {
				throw new NumberFormatException();
			}
			doc.setSimSettings(new SimSettings(random.isSelected(), sd));
			doc.setIndices(new ArrayList<>(list.getItems()));
			return secs;
		} catch (NumberFormatException e) {
			new Alert(Alert.AlertType.ERROR, "The seed and the time limit must be whole numbers; the time limit must be positive.").showAndWait();
			return maxSeconds;
		}
	}
}
