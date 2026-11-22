package jmt.fx.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javafx.collections.FXCollections;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

import jmt.fx.editor.GraphDocument.Dist;
import jmt.fx.editor.GraphDocument.DistParam;

/** Picks a distribution kind and edits its parameters, as the Swing distribution panel does. */
final class DistributionDialog {

	private DistributionDialog() {
	}

	/** @param validate returns null when the distribution is acceptable, else a message shown to the user and the dialog stays open */
	static Optional<Dist> edit(String title, GraphDocument doc, Dist current, java.util.function.Function<Dist, String> validate) {
		ChoiceBox<String> kind = new ChoiceBox<>(FXCollections.observableArrayList(doc.distributionKinds()));
		kind.setId("dist-kind");
		kind.setValue(current.kind());
		GridPane grid = new GridPane();
		grid.setHgap(8);
		grid.setVgap(8);
		List<TextField> fields = new ArrayList<>();
		List<DistParam> shown = new ArrayList<>();
		Runnable fill = () -> {
			Dist d = kind.getValue().equals(current.kind()) ? current : doc.newDistribution(kind.getValue());
			grid.getChildren().clear();
			fields.clear();
			shown.clear();
			for (int i = 0; i < d.params().size(); i++) {
				DistParam p = d.params().get(i);
				TextField f = new TextField(p.value());
				f.setId("dist-" + p.name());
				grid.addRow(i, new Label(p.label() + " (" + p.name() + ")"), f);
				fields.add(f);
				shown.add(p);
			}
		};
		kind.valueProperty().addListener((o, a, b) -> fill.run());
		fill.run();
		Dialog<ButtonType> d = new Dialog<>();
		d.setTitle(title);
		d.getDialogPane().setContent(new VBox(10, new Label("Distribution:"), kind, grid));
		d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
		javafx.scene.control.Button ok = (javafx.scene.control.Button) d.getDialogPane().lookupButton(ButtonType.OK);
		Dist[] result = new Dist[1];
		ok.addEventFilter(javafx.event.ActionEvent.ACTION, e -> {
			List<DistParam> ps = new ArrayList<>();
			for (int i = 0; i < shown.size(); i++) {
				ps.add(new DistParam(shown.get(i).name(), shown.get(i).label(), fields.get(i).getText()));
			}
			Dist candidate = new Dist(kind.getValue(), ps);
			String problem = validate.apply(candidate);
			if (problem != null) {
				new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR, problem).showAndWait();
				e.consume();
			} else {
				result[0] = candidate;
			}
		});
		d.showAndWait();
		return Optional.ofNullable(result[0]);
	}
}
