package jmt.fx.editor;

import java.util.List;
import java.util.function.Function;

import javafx.beans.property.SimpleStringProperty;
import javafx.scene.Scene;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.control.TableView;
import javafx.stage.Stage;

import jmt.fx.editor.SimulationService.Measure;

/** The performance indices of a simulation run, one row each, with their confidence intervals. */
final class ResultsWindow {

	private ResultsWindow() {
	}

	static Stage show(Stage owner, List<Measure> measures) {
		return show(owner, measures, Double.NaN);
	}

	/** A tab per performance index with its description and a table of stations and classes, and a status bar, as in Swing. */
	static Stage show(Stage owner, List<Measure> measures, double elapsedSeconds) {
		TabPane tabs = new TabPane();
		tabs.setId("results");
		tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
		measures.stream().collect(java.util.stream.Collectors.groupingBy(Measure::type, java.util.LinkedHashMap::new, java.util.stream.Collectors.toList()))
				.forEach((type, rows) -> tabs.getTabs().add(tab(type, rows)));
		Button export = new Button("Export CSV...");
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
		Label status = new Label(Double.isNaN(elapsedSeconds) ? "Simulation Complete" : String.format("Simulation Complete (Time Elapsed: %.1fs)", elapsedSeconds));
		status.setId("results-status");
		status.setTextFill(Color.WHITE);
		status.setMaxWidth(Double.MAX_VALUE);
		status.setAlignment(Pos.CENTER);
		HBox.setHgrow(status, Priority.ALWAYS);
		HBox bar = new HBox(8, status, export);
		bar.setStyle("-fx-background-color: #0000ff; -fx-padding: 4;");
		stage.initOwner(owner);
		stage.setTitle("JSIMgraph - simulation results (" + measures.size() + " indices)");
		stage.setScene(new Scene(new BorderPane(tabs, null, null, bar, null), 900, 480));
		stage.show();
		return stage;
	}

	private static Tab tab(String type, List<Measure> rows) {
		Label title = new Label(type);
		title.setStyle("-fx-font-size: 16; -fx-font-weight: bold;");
		Label description = new Label(describe(type));
		description.setWrapText(true);
		TableView<Measure> table = new TableView<>();
		table.getColumns().add(column("Station", 150, Measure::station));
		table.getColumns().add(column("Class", 100, Measure::className));
		table.getColumns().add(column("Average value", 120, m -> format(m.mean())));
		table.getColumns().add(column("Conf.Int. half width", 130, m -> format((m.upper() - m.lower()) / 2)));
		table.getColumns().add(column("Lower limit", 110, m -> format(m.lower())));
		table.getColumns().add(column("Upper limit", 110, m -> format(m.upper())));
		table.getColumns().add(column("Conf.Int. / Max Rel.Err.", 150, m -> Double.isNaN(m.alfa()) ? "-" : format(1 - m.alfa()) + " / " + format(m.precision())));
		table.getColumns().add(column("Analyzed samples", 120, m -> m.samples() == 0 ? "-" : String.valueOf(m.samples())));
		table.getColumns().add(column("Reached", 70, m -> m.successful() ? "yes" : "no"));
		table.getItems().addAll(rows);
		VBox.setVgrow(table, Priority.ALWAYS);
		VBox box = new VBox(6, title, description, table);
		box.setPadding(new Insets(6));
		Tab t = new Tab(type, box);
		t.setClosable(false);
		return t;
	}

	/** The one-line explanations of the Swing results window; unknown indices get none. */
	static String describe(String type) {
		return switch (type) {
			case "Number of Customers" -> "Average number of customers in each selected station, for each selected class.";
			case "Queue Length" -> "Average number of customers waiting in the queue of each selected station, for each selected class.";
			case "Response Time" -> "Average time a customer spends at each selected station, queueing and in service.";
			case "Residence Time" -> "Average total time a customer spends at each selected station during one cycle, over all its visits.";
			case "Waiting Time" -> "Average time a customer waits in the queue of each selected station before service.";
			case "Utilization" -> "Average utilization for each selected class at each selected station. For multi-server stations this is the average utilization of each server.";
			case "Throughput" -> "Average rate of customers leaving each selected station, for each selected class.";
			case "Arrival Rate" -> "Average rate of customers arriving at each selected station, for each selected class.";
			case "Drop Rate" -> "Average rate of customers rejected by each selected station because it is full.";
			default -> "";
		};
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
