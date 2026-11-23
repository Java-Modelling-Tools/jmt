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

	static final ButtonType DONE = new ButtonType("Done", javafx.scene.control.ButtonBar.ButtonData.OK_DONE);

	/** The Swing dialogs end with a Done button; Cancel stays only so that the window can be closed with the X. */
	static void done(Dialog<ButtonType> d) {
		d.getDialogPane().getButtonTypes().addAll(DONE, ButtonType.CANCEL);
		d.getDialogPane().lookupButton(ButtonType.CANCEL).setVisible(false);
		d.getDialogPane().lookupButton(ButtonType.CANCEL).setManaged(false);
	}

	private static javafx.scene.control.Tab section(String title, GridPane content) {
		content.setPadding(new javafx.geometry.Insets(12));
		return new javafx.scene.control.Tab(title, content);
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

	private static int nonNegativeInt(String text, String what) {
		try {
			int v = Integer.parseInt(text.trim());
			if (v >= 0) {
				return v;
			}
		} catch (NumberFormatException e) {
			// falls through to the message
		}
		throw new IllegalArgumentException(what + " must be an integer, 0 or more.");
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
		GridPane queueGrid = grid(), serviceGrid = grid(), routingGrid = grid();
		int qr = 0, sr = 0, rr = 0;
		TextField name = new TextField(s.name());
		name.setId("param-name");
		name.setPrefColumnCount(40);
		TextField servers = p.servers() == null ? null : field(serviceGrid, sr++, "Number of servers", String.valueOf(p.servers()), "param-servers");
		TextField cap = p.capacity() == null ? null : field(queueGrid, qr++, "Max no. customers, queue + service (-1 = infinite)", String.valueOf(p.capacity()), "param-capacity");
		ChoiceBox<String> policy = null;
		if (p.policy() != null) {
			policy = new ChoiceBox<>(FXCollections.observableArrayList(GraphDocument.QUEUE_POLICIES));
			policy.setValue(p.policy());
			policy.setId("param-policy");
			queueGrid.addRow(qr++, new Label("Station queue policy"), policy);
		}
		ChoiceBox<String> scheduling = null;
		java.util.Map<String, ChoiceBox<String>> classPolicy = new java.util.LinkedHashMap<>();
		java.util.Map<String, TextField> priority = new java.util.LinkedHashMap<>();
		if (!doc.schedulingPolicies(s.key()).isEmpty() && doc.schedulingPolicy(s.key()) != null) {
			scheduling = new ChoiceBox<>(FXCollections.observableArrayList(doc.schedulingPolicies(s.key())));
			scheduling.setValue(doc.schedulingPolicy(s.key()));
			scheduling.setId("param-scheduling");
			policy = null; // the per-class policies below replace the plain FCFS/LCFS/RAND choice
			queueGrid.getChildren().clear();
			qr = 0;
			if (cap != null) {
				queueGrid.addRow(qr++, new Label("Max no. customers, queue + service (-1 = infinite)"), cap);
			}
			queueGrid.addRow(qr++, new Label("Station queue policy"), scheduling);
			for (GraphDocument.ClassMean m : p.service()) {
				ChoiceBox<String> cp = new ChoiceBox<>();
				cp.setId("param-classpolicy-" + m.className());
				classPolicy.put(m.className(), cp);
				TextField pr = new TextField(String.valueOf(doc.classPriority(m.className())));
				pr.setId("param-priority-" + m.className());
				pr.setPrefColumnCount(4);
				priority.put(m.className(), pr);
				queueGrid.addRow(qr++, new Label("Queue policy, " + m.className()), cp, new Label("Priority"), pr);
			}
			final ChoiceBox<String> sched = scheduling;
			Runnable refill = () -> {
				for (var e : classPolicy.entrySet()) {
					List<String> allowed = doc.classPolicies(s.key(), sched.getValue());
					String keep = e.getValue().getValue() != null ? e.getValue().getValue() : doc.classPolicy(s.key(), e.getKey());
					e.getValue().setItems(FXCollections.observableArrayList(allowed));
					e.getValue().setValue(allowed.contains(keep) ? keep : allowed.get(0));
				}
				priority.values().forEach(f -> f.setDisable(!sched.getValue().endsWith("(Priority)")));
			};
			sched.valueProperty().addListener((o, a, b) -> refill.run());
			refill.run();
		}
		List<TextField> means = new ArrayList<>();
		java.util.Map<String, GraphDocument.Dist> pendingService = new java.util.HashMap<>();
		for (GraphDocument.ClassMean m : p.service()) {
			TextField mean = field(serviceGrid, sr, "Mean service time, " + m.className(), String.valueOf(m.mean()), "param-service-" + m.className());
			means.add(mean);
			GraphDocument.Dist current = doc.serviceDistribution(s.key(), m.className());
			if (current != null && !doc.distributionKinds().isEmpty()) {
				Button b = new Button(current.summary() + "...");
				b.setId("param-dist-" + m.className());
				mean.setDisable(!current.kind().equals("Exponential"));
				b.setOnAction(e -> DistributionDialog.edit("Service time of " + m.className(), doc, pendingService.getOrDefault(m.className(), current), doc::checkDistribution)
						.ifPresent(nd -> {
							pendingService.put(m.className(), nd);
							b.setText(nd.summary() + "...");
							mean.setDisable(true);
						}));
				serviceGrid.add(b, 2, sr);
			}
			sr++;
		}
		ChoiceBox<String> strategy = null;
		// one routing per class; the "all classes" entry edits every class at once
		String all = "(all classes)";
		java.util.Map<String, GraphDocument.Routing> routes = new java.util.LinkedHashMap<>();
		List<TextField> probs = new ArrayList<>();
		Runnable[] commitRoute = new Runnable[1];
		if (routing != null && !routing.targets().isEmpty()) {
			for (String cn : doc.classNames()) {
				routes.put(cn, doc.routing(s.key(), cn));
			}
			strategy = new ChoiceBox<>(FXCollections.observableArrayList(GraphDocument.ROUTING_STRATEGIES));
			strategy.setId("param-routing");
			ChoiceBox<String> routeClass = new ChoiceBox<>(FXCollections.observableArrayList(
					java.util.stream.Stream.concat(java.util.stream.Stream.of(all), doc.classNames().stream()).toList()));
			routeClass.setId("param-routing-class");
			routeClass.setValue(all);
			routingGrid.addRow(rr++, new Label("Class"), routeClass);
			routingGrid.addRow(rr++, new Label("Routing strategy"), strategy);
			GridPane probGrid = grid();
			routingGrid.add(probGrid, 0, rr++, 2, 1);
			final ChoiceBox<String> st = strategy;
			java.util.function.Consumer<String> load = which -> {
				GraphDocument.Routing r = routes.get(which.equals(all) ? doc.classNames().get(0) : which);
				st.setValue(r.strategy());
				probs.clear();
				probGrid.getChildren().clear();
				int row = 0;
				for (GraphDocument.RoutingTarget t : r.targets()) {
					TextField f = field(probGrid, row++, "  probability to " + t.name(), String.valueOf(t.probability()), "param-prob-" + t.name());
					f.disableProperty().bind(st.valueProperty().isNotEqualTo("Probabilities"));
					probs.add(f);
				}
			};
			// writes the widgets back into the routing of the class (or of every class) being shown
			java.util.function.Consumer<String> commit = which -> {
				GraphDocument.Routing base = routes.get(which.equals(all) ? doc.classNames().get(0) : which);
				List<GraphDocument.RoutingTarget> targets = new ArrayList<>();
				for (int i = 0; i < probs.size(); i++) {
					GraphDocument.RoutingTarget t = base.targets().get(i);
					double v = t.probability();
					if (st.getValue().equals("Probabilities")) {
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
				GraphDocument.Routing nr = new GraphDocument.Routing(st.getValue(), targets);
				if (which.equals(all)) {
					routes.replaceAll((k, v) -> nr);
				} else {
					routes.put(which, nr);
				}
			};
			load.accept(all);
			routeClass.getSelectionModel().selectedItemProperty().addListener((o, old, now) -> {
				try {
					commit.accept(old);
				} catch (IllegalArgumentException e) {
					error(e.getMessage());
				}
				load.accept(now);
			});
			commitRoute[0] = () -> commit.accept(routeClass.getValue());
		}
		// the sections of the Swing station dialog, for the parts this document has
		javafx.scene.control.TabPane sections = new javafx.scene.control.TabPane();
		sections.setTabClosingPolicy(javafx.scene.control.TabPane.TabClosingPolicy.UNAVAILABLE);
		if (qr > 0) {
			sections.getTabs().add(section("Queue Section", queueGrid));
		}
		if (sr > 0) {
			sections.getTabs().add(section("Service Section", serviceGrid));
		}
		if (rr > 0) {
			sections.getTabs().add(section("Routing Section", routingGrid));
		}
		// settings of the station types that have no queue, service or routing section
		java.util.Map<String, javafx.scene.Node> extraInputs = new java.util.LinkedHashMap<>();
		for (GraphDocument.PropSheet sheet : doc.extraParams(s.key())) {
			GridPane eg = grid();
			int er = 0;
			for (GraphDocument.Prop pr : sheet.props()) {
				javafx.scene.Node input;
				if (pr.kind().equals("bool")) {
					CheckBox cb = new CheckBox();
					cb.setSelected(Boolean.parseBoolean(pr.value()));
					input = cb;
				} else if (pr.kind().startsWith("choice:")) {
					ChoiceBox<String> cb = new ChoiceBox<>(FXCollections.observableArrayList(pr.kind().substring(7).split("\\|")));
					cb.setValue(pr.value());
					input = cb;
				} else {
					input = new TextField(pr.value());
				}
				input.setId("extra-" + pr.id());
				eg.addRow(er++, new Label(pr.label()), input);
				extraInputs.put(pr.id(), input);
			}
			javafx.scene.control.ScrollPane scroll = new javafx.scene.control.ScrollPane(eg);
			scroll.setPrefHeight(300);
			javafx.scene.control.Tab tab = new javafx.scene.control.Tab(sheet.title(), scroll);
			tab.setClosable(false);
			sections.getTabs().add(tab);
		}
		javafx.scene.layout.HBox nameRow = new javafx.scene.layout.HBox(8, new Label("Station Name:"), name);
		nameRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);
		javafx.scene.layout.VBox g = new javafx.scene.layout.VBox(10, nameRow, new Label(s.name() + " Parameters Definition"));
		if (!sections.getTabs().isEmpty()) {
			g.getChildren().add(sections);
		}
		g.setPrefWidth(620);
		Dialog<ButtonType> d = new Dialog<>();
		d.setTitle(s.type() + " parameters");
		d.getDialogPane().setContent(g);
		done(d);
		Optional<ButtonType> r = d.showAndWait();
		if (r.isEmpty() || r.get() != DONE) {
			return;
		}
		try {
			List<GraphDocument.ClassMean> service = new ArrayList<>();
			for (int i = 0; i < means.size(); i++) {
				service.add(new GraphDocument.ClassMean(p.service().get(i).className(), positive(means.get(i).getText(), "The service time")));
			}
			StationParams np = new StationParams(servers == null ? null : positiveInt(servers.getText(), "The number of servers"),
					cap == null ? null : capacity(cap.getText()), policy == null ? null : policy.getValue(), service);
			if (commitRoute[0] != null) {
				commitRoute[0].run();
			}
			state.rename(s.key(), name.getText());
			doc.setStationParams(s.key(), np);
			pendingService.forEach((c, nd) -> doc.setServiceDistribution(s.key(), c, nd));
			if (scheduling != null) {
				doc.setSchedulingPolicy(s.key(), scheduling.getValue());
				classPolicy.forEach((c, cb) -> doc.setClassPolicy(s.key(), c, cb.getValue()));
				if (scheduling.getValue().endsWith("(Priority)")) {
					priority.forEach((c, f) -> doc.setClassPriority(c, nonNegativeInt(f.getText(), "The priority")));
				}
			}
			routes.forEach((cn, rt) -> doc.setRouting(s.key(), cn, rt));
			if (!extraInputs.isEmpty()) {
				java.util.Map<String, String> values = new java.util.LinkedHashMap<>();
				extraInputs.forEach((id, n) -> values.put(id, n instanceof CheckBox cb ? String.valueOf(cb.isSelected()) : n instanceof ChoiceBox<?> ch ? String.valueOf(ch.getValue()) : ((TextField) n).getText()));
				doc.setExtraParams(s.key(), values);
			}
		} catch (IllegalArgumentException e) {
			error(e.getMessage());
		}
	}

	/** The "Classes Characteristics" dialog: one row per class, with Add Class. */
	static void chooseClass(GraphDocument doc) {
		classesDialog(doc);
	}

	static void classesDialog(GraphDocument doc) {
		List<ClassParams> rows = new ArrayList<>(doc.classes());
		javafx.scene.control.TableView<Integer> t = new javafx.scene.control.TableView<>();
		t.setEditable(true);
		t.setId("classes-table");
		t.setPrefHeight(260);
		java.util.function.Supplier<Void> refill = () -> {
			t.getItems().clear();
			for (int i = 0; i < rows.size(); i++) {
				t.getItems().add(i);
			}
			return null;
		};
		refill.get();
		t.getColumns().add(col("*", 40, i -> String.valueOf(i + 1), null));
		t.getColumns().add(col("Name", 160, i -> rows.get(i).name(), (i, v) -> {
			if (v.isBlank()) {
				throw new IllegalArgumentException("The name cannot be empty.");
			}
			ClassParams c = rows.get(i);
			rows.set(i, new ClassParams(v.trim(), c.open(), c.rate(), c.population()));
		}));
		javafx.scene.control.TableColumn<Integer, String> type = col("Type", 100, i -> rows.get(i).open() ? "Open" : "Closed", (i, v) -> {
			ClassParams c = rows.get(i);
			rows.set(i, new ClassParams(c.name(), v.equals("Open"), c.rate(), c.population()));
		});
		type.setCellFactory(javafx.scene.control.cell.ChoiceBoxTableCell.forTableColumn("Open", "Closed"));
		t.getColumns().add(type);
		t.getColumns().add(col("Population", 100, i -> rows.get(i).open() ? "" : String.valueOf(rows.get(i).population()), (i, v) -> {
			ClassParams c = rows.get(i);
			if (!c.open()) {
				rows.set(i, new ClassParams(c.name(), false, c.rate(), positiveInt(v, "The population")));
			}
		}));
		t.getColumns().add(col("Arrival rate (exponential)", 170, i -> rows.get(i).open() ? String.valueOf(rows.get(i).rate()) : "", (i, v) -> {
			ClassParams c = rows.get(i);
			if (c.open()) {
				rows.set(i, new ClassParams(c.name(), true, positive(v, "The arrival rate"), c.population()));
			}
		}));
		Button add = new Button("Add Class");
		add.setId("add-class");
		add.setOnAction(e -> {
			rows.add(new ClassParams("Class" + (rows.size() + 1), true, 1.0, 1));
			refill.get();
		});
		java.util.Map<Integer, GraphDocument.Dist> pendingArrival = new java.util.HashMap<>();
		List<ClassParams> before0 = doc.classes();
		Button distribution = new Button("Interarrival distribution...");
		distribution.setId("class-distribution");
		distribution.disableProperty().bind(t.getSelectionModel().selectedItemProperty().isNull().or(javafx.beans.binding.Bindings.createBooleanBinding(
				() -> t.getSelectionModel().getSelectedItem() == null || !rows.get(t.getSelectionModel().getSelectedItem()).open() || doc.distributionKinds().isEmpty(),
				t.getSelectionModel().selectedItemProperty())));
		distribution.setOnAction(e -> {
			int i = t.getSelectionModel().getSelectedItem();
			GraphDocument.Dist cur = pendingArrival.get(i);
			if (cur == null && i < before0.size()) {
				cur = doc.arrivalDistribution(before0.get(i).name());
			}
			if (cur == null) {
				cur = doc.newDistribution("Exponential");
			}
			DistributionDialog.edit("Interarrival time of " + rows.get(i).name(), doc, cur, doc::checkDistribution).ifPresent(nd -> pendingArrival.put(i, nd));
		});
		Label title = new Label("Classes Characteristics");
		title.setStyle("-fx-font-weight: bold; -fx-font-size: 14px;");
		Label hint = new Label("Define type (Open or Closed), name and parameters for each customer class. Double-click a cell to edit it.");
		hint.setWrapText(true);
		javafx.scene.layout.VBox box = new javafx.scene.layout.VBox(8, title, hint, t,
				new javafx.scene.layout.HBox(8, add, distribution));
		box.setPrefWidth(640);
		Dialog<ButtonType> d = new Dialog<>();
		d.setTitle("Classes");
		d.getDialogPane().setContent(box);
		done(d);
		Optional<ButtonType> r = d.showAndWait();
		if (r.isEmpty() || r.get() != DONE) {
			return;
		}
		List<ClassParams> before = doc.classes();
		for (int i = 0; i < rows.size(); i++) {
			if (i >= before.size()) {
				doc.addOpenClass(rows.get(i).name(), rows.get(i).rate());
			} else if (!rows.get(i).equals(before.get(i))) {
				doc.setClass(i, rows.get(i));
			}
		}
		try {
			pendingArrival.forEach((i, nd) -> doc.setArrivalDistribution(rows.get(i).name(), nd));
		} catch (IllegalArgumentException e) {
			error(e.getMessage());
		}
	}

	private static javafx.scene.control.TableColumn<Integer, String> col(String title, double width, java.util.function.Function<Integer, String> get,
			java.util.function.BiConsumer<Integer, String> set) {
		javafx.scene.control.TableColumn<Integer, String> c = new javafx.scene.control.TableColumn<>(title);
		c.setPrefWidth(width);
		c.setSortable(false);
		c.setCellValueFactory(cell -> new javafx.beans.property.SimpleStringProperty(get.apply(cell.getValue())));
		if (set != null) {
			c.setCellFactory(javafx.scene.control.cell.TextFieldTableCell.forTableColumn());
			c.setOnEditCommit(e -> {
				try {
					set.accept(e.getRowValue(), e.getNewValue());
				} catch (IllegalArgumentException ex) {
					error(ex.getMessage());
				}
				e.getTableView().refresh();
			});
		}
		return c;
	}

	/** Lets the user pick a class, then edit it (kept for the single-class dialog). */
	static void chooseOneClass(GraphDocument doc) {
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
