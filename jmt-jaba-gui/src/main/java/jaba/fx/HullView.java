package jaba.fx;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Vector;
import java.util.function.BiConsumer;

import jaba.DPoint;
import jaba.JabaModel;
import jaba.JabaResults;
import jaba.convexHull3d.HullFace;
import jaba.convexHull3d.HullVertex;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.PerspectiveCamera;
import javafx.scene.SceneAntialiasing;
import javafx.scene.SubScene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.PhongMaterial;
import javafx.scene.shape.CullFace;
import javafx.scene.shape.DrawMode;
import javafx.scene.shape.MeshView;
import javafx.scene.shape.Sphere;
import javafx.scene.shape.TriangleMesh;
import javafx.scene.transform.Rotate;

/** The convex hull of the stations' service demands: a 2D chart for two classes, a rotatable solid for three. */
final class HullView {
	private HullView() {
	}

	// ---- two classes

	/** @param move called with (station index, {x, y}) when the user drags a station to new demands */
	static Node hull2D(JabaModel m, BiConsumer<Integer, double[]> move) {
		return hull2D(m, move, 760, 420);
	}

	static Node hull2D(JabaModel m, BiConsumer<Integer, double[]> move, double w, double h) {
		JabaResults r = m.getResults();
		CheckBox onlyBottlenecks = new CheckBox("Show only the potential bottleneck stations");
		onlyBottlenecks.setId("only-bottlenecks");
		Canvas canvas = new Canvas(w, h);
		canvas.setId("hull2d");
		boolean[] hidden = new boolean[r.getPoints().size()];
		Hull2D view = new Hull2D(canvas, m, r, hidden, onlyBottlenecks, move);
		onlyBottlenecks.setOnAction(e -> view.draw());
		view.draw();
		Label help = new Label("Drag a station to change its demands and solve again. Drag a box on empty space (left button) to hide the labels "
				+ "inside it, with the right button to show them again.");
		help.setWrapText(true);
		return new VBox(6, onlyBottlenecks, ChartMenu.wrap(canvas), help);
	}

	private static final class Hull2D {
		static final double LEFT = 60, BOTTOM = 30, RIGHT = 200, TOP = 20;
		final Canvas c;
		final JabaModel m;
		final JabaResults r;
		final boolean[] hidden;
		final CheckBox only;
		final BiConsumer<Integer, double[]> move;
		double xMax, yMax, sx, sy;
		int dragged = -1;
		double[] ghost;
		double[] box;
		boolean boxShow;

		Hull2D(Canvas c, JabaModel m, JabaResults r, boolean[] hidden, CheckBox only, BiConsumer<Integer, double[]> move) {
			this.c = c;
			this.m = m;
			this.r = r;
			this.hidden = hidden;
			this.only = only;
			this.move = move;
			for (Object o : r.getAllDominants()) {
				Point2D p = (Point2D) o;
				xMax = Math.max(xMax, p.getX());
				yMax = Math.max(yMax, p.getY());
			}
			xMax = Math.max(xMax, 1e-9);
			yMax = Math.max(yMax, 1e-9);
			sx = (c.getWidth() - LEFT - RIGHT) / xMax;
			sy = (c.getHeight() - TOP - BOTTOM) / yMax;
			c.setOnMousePressed(e -> {
				dragged = pick(e.getX(), e.getY());
				if (dragged < 0) {
					box = new double[] { e.getX(), e.getY(), e.getX(), e.getY() };
					boxShow = e.isSecondaryButtonDown();
				}
			});
			c.setOnMouseDragged(e -> {
				if (dragged >= 0) {
					ghost = new double[] { Math.max(0.01, (e.getX() - LEFT) / sx), Math.max(0.01, (c.getHeight() - BOTTOM - e.getY()) / sy) };
				} else if (box != null) {
					box[2] = e.getX();
					box[3] = e.getY();
				}
				draw();
			});
			c.setOnMouseReleased(e -> {
				if (dragged >= 0 && ghost != null) {
					int s = dragged;
					double[] g = ghost;
					dragged = -1;
					ghost = null;
					move.accept(s, g);
					return;
				}
				if (box != null) {
					List<Point2D> pts = new ArrayList<>(r.getPoints());
					for (int i = 0; i < pts.size(); i++) {
						double x = X(pts.get(i).getX()), y = Y(pts.get(i).getY());
						if (x >= Math.min(box[0], box[2]) && x <= Math.max(box[0], box[2]) && y >= Math.min(box[1], box[3])
								&& y <= Math.max(box[1], box[3])) {
							hidden[i] = !boxShow;
						}
					}
				}
				dragged = -1;
				ghost = null;
				box = null;
				draw();
			});
		}

		double X(double v) {
			return LEFT + v * sx;
		}

		double Y(double v) {
			return c.getHeight() - BOTTOM - v * sy;
		}

		/** index in getAllPoints of the station under the mouse, -1 when none */
		int pick(double mx, double my) {
			Vector<Point2D> all = r.getAllPoints();
			for (int i = 0; i < all.size(); i++) {
				if (Math.hypot(X(all.get(i).getX()) - mx, Y(all.get(i).getY()) - my) < 7) {
					return i;
				}
			}
			return -1;
		}

		void poly(GraphicsContext g, Vector<Point2D> hull, Color fill) {
			int n = hull.size();
			double[] xs = new double[n + 3], ys = new double[n + 3];
			xs[0] = X(0);
			ys[0] = Y(0);
			xs[1] = X(xMax);
			ys[1] = Y(0);
			for (int i = 0; i < n; i++) {
				xs[i + 2] = X(hull.get(i).getX());
				ys[i + 2] = Y(hull.get(i).getY());
			}
			xs[n + 2] = X(0);
			ys[n + 2] = Y(yMax);
			if (fill != null) {
				g.setFill(fill);
				g.fillPolygon(xs, ys, n + 3);
			}
			g.setStroke(Color.GRAY);
			g.setLineWidth(1);
			g.strokePolygon(xs, ys, n + 3);
		}

		void dots(GraphicsContext g, Vector<Point2D> pts, Color col, double size) {
			g.setFill(col);
			for (Point2D p : pts) {
				g.fillOval(X(p.getX()) - size / 2, Y(p.getY()) - size / 2, size, size);
			}
		}

		void draw() {
			GraphicsContext g = c.getGraphicsContext2D();
			double w = c.getWidth(), h = c.getHeight();
			g.setFill(Color.WHITE);
			g.fillRect(0, 0, w, h);
			poly(g, r.getAllConvex(), Color.ORANGE);
			for (Point2D p : r.getDominants()) {
				g.setFill(Color.rgb(255, 250, 120));
				g.fillRect(X(0), Y(p.getY()), X(p.getX()) - X(0), Y(0) - Y(p.getY()));
			}
			poly(g, r.getAllConvex(), null);
			if (!only.isSelected()) {
				dots(g, r.getDominants(), Color.BLUE, 8);
				dots(g, r.getDominates(), Color.rgb(15, 185, 100), 8);
				dots(g, r.getFiltDominants(), Color.BLACK, 8);
				dots(g, r.getFiltDominates(), Color.GRAY, 8);
				dots(g, r.getFiltConvex(), Color.BLACK, 8);
			}
			dots(g, r.getConvex(), Color.RED, 10);
			g.setFill(Color.BLACK);
			Vector<Point2D> labelled = only.isSelected() ? r.getConvex() : r.getPoints();
			for (int i = 0; i < labelled.size(); i++) {
				if (!only.isSelected() && hidden[i]) {
					continue;
				}
				DPoint p = (DPoint) labelled.get(i);
				g.fillText(p.getLabel(), X(p.getX()) - 15, Y(p.getY()) - 8);
			}
			g.setStroke(Color.BLACK);
			g.strokeLine(X(0), Y(0), X(xMax) + 10, Y(0));
			g.strokeLine(X(0), Y(0), X(0), Y(yMax) - 10);
			g.setFill(Color.BLACK);
			int ticks = Math.max(2, Math.min(10, (int) ((c.getWidth() - LEFT - RIGHT) / 60)));
			for (int i = 0; i <= ticks; i++) {
				g.fillText(String.format("%.2f", i * xMax / ticks), X(i * xMax / ticks) - 12, Y(0) + 15);
			}
			for (int i = 1; i <= 5; i++) {
				g.fillText(String.format("%.2f", i * yMax / 5), 8, Y(i * yMax / 5) + 4);
			}
			g.setFill(Color.GRAY);
			g.fillText(m.getClassNames()[0], X(xMax) - 20, Y(0) + 28);
			g.fillText(m.getClassNames()[1], X(0) + 6, Y(yMax) - 12);
			if (ghost != null) {
				g.setStroke(Color.GRAY);
				g.strokeOval(X(ghost[0]) - 5, Y(ghost[1]) - 5, 10, 10);
				g.setFill(Color.BLACK);
				g.fillText(String.format("(%.3f, %.3f)", ghost[0], ghost[1]), X(ghost[0]) - 30, Y(ghost[1]) - 10);
			}
			if (box != null) {
				g.setFill(boxShow ? Color.rgb(255, 0, 0, 0.3) : Color.rgb(0, 0, 255, 0.3));
				g.fillRect(Math.min(box[0], box[2]), Math.min(box[1], box[3]), Math.abs(box[2] - box[0]), Math.abs(box[3] - box[1]));
			}
			legend(g, w - RIGHT + 20);
		}

		void legend(GraphicsContext g, double x) {
			String[][] rows = { { "Potential bottleneck" }, { "Masked-off station" }, { "Dominated station" }, { "Masked-off area" }, { "Dominated area" } };
			Color[] cols = { Color.RED, Color.BLUE, Color.rgb(15, 185, 100), Color.ORANGE, Color.rgb(255, 250, 120) };
			for (int i = 0; i < rows.length; i++) {
				g.setFill(cols[i]);
				if (i < 3) {
					g.fillOval(x, 30 + i * 22 - 5, 9, 9);
				} else {
					g.fillRect(x, 30 + i * 22 - 7, 10, 10);
				}
				g.setFill(Color.BLACK);
				g.fillText(rows[i][0], x + 16, 30 + i * 22 + 3);
			}
		}
	}

	// ---- three classes

	static Node hull3D(JabaModel m) {
		return hull3D(m, 520, 420);
	}

	static Node hull3D(JabaModel m, double w, double h) {
		JabaResults r = m.getResults();
		List<HullFace> faces = r.getFaces();
		Map<HullVertex, Integer> index = new LinkedHashMap<>();
		for (HullFace f : faces) {
			for (HullVertex v : f.getVertices()) {
				index.putIfAbsent(v, index.size());
			}
		}
		double[] lo = { Double.MAX_VALUE, Double.MAX_VALUE, Double.MAX_VALUE }, hi = { -Double.MAX_VALUE, -Double.MAX_VALUE, -Double.MAX_VALUE };
		for (HullVertex v : index.keySet()) {
			double[] p = { v.x(), v.y(), v.z() };
			for (int k = 0; k < 3; k++) {
				lo[k] = Math.min(lo[k], p[k]);
				hi[k] = Math.max(hi[k], p[k]);
			}
		}
		lo[0] = Math.min(lo[0], 0);
		lo[1] = Math.min(lo[1], 0);
		lo[2] = Math.min(lo[2], 0);
		double span = Math.max(1e-9, Math.max(hi[0] - lo[0], Math.max(hi[1] - lo[1], hi[2] - lo[2])));
		double size = Math.min(w, h) * 0.7, k = size / span;
		double[] mid = { (lo[0] + hi[0]) / 2, (lo[1] + hi[1]) / 2, (lo[2] + hi[2]) / 2 };

		Group solid = new Group();
		List<MeshView> meshes = new ArrayList<>();
		for (HullFace f : faces) {
			TriangleMesh t = new TriangleMesh();
			HullVertex[] vs = f.getVertices();
			for (HullVertex v : vs) {
				t.getPoints().addAll((float) ((v.x() - mid[0]) * k), (float) (-(v.y() - mid[1]) * k), (float) ((v.z() - mid[2]) * k));
			}
			t.getTexCoords().addAll(0, 0);
			t.getFaces().addAll(0, 0, 1, 0, 2, 0, 0, 0, 2, 0, 1, 0);
			MeshView mv = new MeshView(t);
			mv.setCullFace(CullFace.NONE);
			mv.setMaterial(new PhongMaterial(Color.rgb((f.getRgb() >> 16) & 255, (f.getRgb() >> 8) & 255, f.getRgb() & 255)));
			meshes.add(mv);
			solid.getChildren().add(mv);
		}
		Group points = new Group();
		Map<Sphere, HullVertex> spheres = new LinkedHashMap<>();
		Sphere[] selected = { null };
		java.util.function.BiConsumer<HullVertex, Boolean> addPoint = (v, inside) -> {
			Sphere s = new Sphere(inside ? 3 : 4.5);
			s.setMaterial(new PhongMaterial(inside ? Color.BLUE : Color.RED));
			s.setTranslateX((v.x() - mid[0]) * k);
			s.setTranslateY(-(v.y() - mid[1]) * k);
			s.setTranslateZ((v.z() - mid[2]) * k);
			spheres.put(s, v);
			points.getChildren().add(s);
		};
		for (HullVertex v : index.keySet()) {
			if (v.getID() >= 0) {
				addPoint.accept(v, false);
			}
		}
		List<Sphere> insidePoints = new ArrayList<>();
		for (HullVertex v : m.getHullVertices()) {
			if (v.getID() >= 0 && !index.containsKey(v)) {
				addPoint.accept(v, true);
				insidePoints.add((Sphere) points.getChildren().get(points.getChildren().size() - 1));
			}
		}
		Group axes = new Group();
		axes.getChildren().addAll(axis(size, 0, 0, Color.DARKRED, mid, k, lo), axis(0, size, 0, Color.DARKGREEN, mid, k, lo),
				axis(0, 0, size, Color.DARKBLUE, mid, k, lo));

		Group world = new Group(axes, solid, points);
		Rotate rx = new Rotate(-25, Rotate.X_AXIS), ry = new Rotate(35, Rotate.Y_AXIS);
		world.getTransforms().addAll(rx, ry);
		double[] zoom = { 1 };
		Group root = new Group(world);
		SubScene sub = new SubScene(root, w, h, true, SceneAntialiasing.BALANCED);
		sub.setId("hull3d");
		sub.setFill(Color.WHITE);
		PerspectiveCamera cam = new PerspectiveCamera(true);
		cam.setNearClip(1);
		cam.setFarClip(5000);
		// 784 = half the height over tan(15 degrees): the plane z=0 is drawn at scale 1
		double dist = (h / 2) / Math.tan(Math.toRadians(15));
		cam.setTranslateX(w / 2);
		cam.setTranslateY(h / 2);
		cam.setTranslateZ(-dist);
		world.setTranslateX(w / 2);
		world.setTranslateY(h / 2);
		sub.setCamera(cam);
		Pane labels = new Pane();
		labels.setMouseTransparent(true);
		Map<Label, Sphere> tags = new LinkedHashMap<>();
		for (Map.Entry<Sphere, HullVertex> e : spheres.entrySet()) {
			Label l = new Label(e.getValue().getName());
			l.setStyle("-fx-font-size: 10px;");
			tags.put(l, e.getKey());
			labels.getChildren().add(l);
		}
		Pane stack = new Pane(sub, labels);
		stack.setMinSize(w, h);
		stack.setPrefSize(w, h);
		stack.setMaxSize(w, h);
		labels.setPrefSize(w, h);
		CheckBox showLabels = new CheckBox("View labels");
		showLabels.setSelected(true);
		CheckBox onlyBottlenecks = new CheckBox("Show only bottlenecks");
		onlyBottlenecks.setSelected(true);
		ChoiceBox<String> mode = new ChoiceBox<>(FXCollections.observableArrayList("Solid", "Wireframe", "Points"));
		mode.setValue("Solid");
		ChoiceBox<String> station = new ChoiceBox<>();
		station.getItems().add("(none)");
		station.getItems().addAll(m.getStationNames());
		station.setValue("(none)");
		Runnable refresh = () -> {
			solid.setVisible(!"Points".equals(mode.getValue()));
			for (MeshView mv : meshes) {
				mv.setDrawMode("Wireframe".equals(mode.getValue()) ? DrawMode.LINE : DrawMode.FILL);
			}
			for (Sphere s : insidePoints) {
				s.setVisible(!onlyBottlenecks.isSelected());
			}
			for (Map.Entry<Sphere, HullVertex> e : spheres.entrySet()) {
				boolean sel = e.getValue().getName() != null && e.getValue().getName().equals(station.getValue());
				((PhongMaterial) e.getKey().getMaterial()).setDiffuseColor(sel ? Color.LIMEGREEN : insidePoints.contains(e.getKey()) ? Color.BLUE : Color.RED);
				e.getKey().setRadius(sel ? 7 : insidePoints.contains(e.getKey()) ? 3 : 4.5);
			}
			for (Map.Entry<Label, Sphere> e : tags.entrySet()) {
				javafx.geometry.Point3D sc = e.getValue().localToScene(javafx.geometry.Point3D.ZERO);
				double d = -cam.getTranslateZ(), f = d / (d + sc.getZ());
				javafx.geometry.Point2D p = new javafx.geometry.Point2D(w / 2 + (sc.getX() - w / 2) * f, h / 2 + (sc.getY() - h / 2) * f);
				e.getKey().setVisible(showLabels.isSelected() && e.getValue().isVisible() && p != null);
				if (p != null) {
					e.getKey().setLayoutX(p.getX() + 6);
					e.getKey().setLayoutY(p.getY() - 8);
				}
			}
		};
		double[] last = new double[2];
		sub.setOnMousePressed(e -> {
			last[0] = e.getX();
			last[1] = e.getY();
		});
		sub.setOnMouseDragged(e -> {
			ry.setAngle(ry.getAngle() + (e.getX() - last[0]) * 0.5);
			rx.setAngle(rx.getAngle() - (e.getY() - last[1]) * 0.5);
			last[0] = e.getX();
			last[1] = e.getY();
			refresh.run();
		});
		sub.setOnScroll(e -> {
			zoom[0] = Math.max(0.3, Math.min(4, zoom[0] * (e.getDeltaY() > 0 ? 1.1 : 0.9)));
			cam.setTranslateZ(-dist / zoom[0]);
			refresh.run();
		});
		mode.setOnAction(e -> refresh.run());
		showLabels.setOnAction(e -> refresh.run());
		onlyBottlenecks.setOnAction(e -> refresh.run());
		station.setOnAction(e -> refresh.run());
		javafx.application.Platform.runLater(refresh);
		VBox options = new VBox(8, new Label("Render mode"), mode, showLabels, onlyBottlenecks, new Label("Select a station"), station,
				new Label("Red: potential bottleneck stations.\nBlue: stations inside the hull.\nAxes: " + m.getClassNames()[0] + " (red), "
						+ m.getClassNames()[1] + " (green), " + m.getClassNames()[2] + " (blue).\nDrag to rotate, scroll to zoom."));
		options.setPadding(new Insets(8));
		options.setPrefWidth(230);
		((Label) options.getChildren().get(options.getChildren().size() - 1)).setWrapText(true);
		stack.setOnContextMenuRequested(e -> {
			javafx.scene.control.MenuItem save = new javafx.scene.control.MenuItem("Save as...");
			save.setOnAction(a -> ChartMenu.save(stack));
			new javafx.scene.control.ContextMenu(save).show(stack, e.getScreenX(), e.getScreenY());
		});
		return new HBox(8, stack, options);
	}

	private static Node axis(double x, double y, double z, Color color, double[] mid, double k, double[] lo) {
		javafx.scene.shape.Cylinder c = new javafx.scene.shape.Cylinder(1, Math.max(x, Math.max(y, z)));
		c.setMaterial(new PhongMaterial(color));
		double len = Math.max(x, Math.max(y, z));
		double ox = -mid[0] * k, oy = mid[1] * k, oz = -mid[2] * k;
		if (x > 0) {
			c.setRotationAxis(Rotate.Z_AXIS);
			c.setRotate(90);
			c.setTranslateX(ox + len / 2);
			c.setTranslateY(oy);
			c.setTranslateZ(oz);
		} else if (y > 0) {
			c.setTranslateX(ox);
			c.setTranslateY(oy - len / 2);
			c.setTranslateZ(oz);
		} else {
			c.setRotationAxis(Rotate.X_AXIS);
			c.setRotate(90);
			c.setTranslateX(ox);
			c.setTranslateY(oy);
			c.setTranslateZ(oz + len / 2);
		}
		return c;
	}
}
