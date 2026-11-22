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
		javafx.scene.control.Button export = new javafx.scene.control.Button("Export CSV...");
		export.setId("export-csv");
		Stage stage = new Stage();
		export.setOnAction(e -> {
			javafx.stage.FileChooser fc = new javafx.stage.FileChooser();
			fc.setInitialFileName("results.csv");
			java.io.File f = fc.showSaveDialog(stage);
			if (f != null) {
				try {
					java.nio.file.Files.writeString(f.toPath(), toCsv(measures));
				} catch (java.io.IOException ex) {
					new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.ERROR, "Cannot write " + f.getName() + ": " + ex.getMessage()).showAndWait();
				}
			}
		});
		stage.initOwner(owner);
		stage.setTitle("JSIMgraph - simulation results (" + measures.size() + " indices)");
		stage.setScene(new Scene(new javafx.scene.layout.BorderPane(table, null, null, new javafx.scene.layout.HBox(8, export), null), 900, 430));
		stage.show();
		return stage;
	}

	private static TableColumn<Measure, String> column(String title, double width, Function<Measure, String> value) {
		TableColumn<Measure, String> c = new TableColumn<>(title);
		c.setPrefWidth(width);
		c.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
		return c;
	}

	static String toCsv(List<Measure> measures) {
		StringBuilder b = new StringBuilder("index,station,class,mean,lower,upper,reached\n");
		for (Measure m : measures) {
			b.append(csv(m.type())).append(',').append(csv(m.station())).append(',').append(csv(m.className())).append(',')
					.append(m.mean()).append(',').append(m.lower()).append(',').append(m.upper()).append(',').append(m.successful()).append('\n');
		}
		return b.toString();
	}

	private static String csv(String s) {
		return s.contains(",") || s.contains("\"") ? '"' + s.replace("\"", "\"\"") + '"' : s;
	}

	static String format(double v) {
		return Double.isNaN(v) || Double.isInfinite(v) ? "-" : String.format("%.6g", v);
	}
}
