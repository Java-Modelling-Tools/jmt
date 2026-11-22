package jmt.fx.editor;

import java.util.List;
import java.util.function.Function;

import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Scene;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.stage.Stage;

import jmt.fx.editor.SimulationService.Measure;

/** The performance indices of a simulation run, one row each, with their confidence intervals. */
final class ResultsWindow {

	private ResultsWindow() {
	}

	static Stage show(Stage owner, List<Measure> measures) {
		TableView<Measure> table = new TableView<>();
		table.setId("results");
		table.getColumns().add(column("Performance index", 220, Measure::type));
		table.getColumns().add(column("Station", 150, Measure::station));
		table.getColumns().add(column("Class", 100, Measure::className));
		table.getColumns().add(column("Mean", 110, m -> format(m.mean())));
		table.getColumns().add(column("Lower limit", 110, m -> format(m.lower())));
		table.getColumns().add(column("Upper limit", 110, m -> format(m.upper())));
		table.getColumns().add(column("Reached", 70, m -> m.successful() ? "yes" : "no"));
		table.getItems().addAll(measures);
		Stage stage = new Stage();
		stage.initOwner(owner);
		stage.setTitle("JSIMgraph - simulation results (" + measures.size() + " indices)");
		stage.setScene(new Scene(table, 900, 400));
		stage.show();
		return stage;
	}

	private static TableColumn<Measure, String> column(String title, double width, Function<Measure, String> value) {
		TableColumn<Measure, String> c = new TableColumn<>(title);
		c.setPrefWidth(width);
		c.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
		return c;
	}

	static String format(double v) {
		return Double.isNaN(v) || Double.isInfinite(v) ? "-" : String.format("%.6g", v);
	}
}
