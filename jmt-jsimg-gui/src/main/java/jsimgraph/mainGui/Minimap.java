package jsimgraph.mainGui;

import java.awt.BasicStroke;
import java.awt.Color;
import javax.swing.UIManager;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.NoninvertibleTransformException;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;

import javax.swing.JComponent;
import javax.swing.JViewport;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import jmt.framework.gui.components.Theme;
import org.jgraph.JGraph;
import org.jgraph.event.GraphLayoutCacheEvent;
import org.jgraph.event.GraphLayoutCacheListener;
import org.jgraph.event.GraphModelEvent;
import org.jgraph.event.GraphModelListener;
import org.jgraph.graph.DefaultPort;

import jsimgraph.JGraphMod.BlockingRegion;
import jsimgraph.JGraphMod.JmtCell;
import jsimgraph.JGraphMod.JmtEdge;

/** Simplified overview of the model with the visible area; click or drag to move the view. */
public class Minimap extends JComponent {

	private static final long serialVersionUID = 1L;

	// colours kept together; chosen once, as the theme cannot change while JMT runs
	private final boolean dark = Theme.isDark();
	private final Color BACKGROUND = dark ? UIManager.getColor("Table.background") : new Color(0xF5F5F5);
	private final Color BORDER = dark ? Theme.faint(0.25) : new Color(0x969696);
	private final Color STATION = dark ? Theme.faint(0.6) : new Color(0x4A5C8C);
	private final Color CONNECTION = dark ? Theme.faint(0.45) : new Color(0x828282);
	private final Color REGION = new Color(0xC87828);
	private final Color VIEW = dark ? Theme.blue() : new Color(0x286EDC);
	private final Color VIEW_FILL = new Color(VIEW.getRed(), VIEW.getGreen(), VIEW.getBlue(), 35);

	private final JGraph graph;
	private final JViewport viewport;
	/** Mapping frozen while dragging, so the map does not move under the pointer. */
	private AffineTransform dragMapping;

	private final GraphModelListener modelListener = new GraphModelListener() {
		public void graphChanged(GraphModelEvent e) {
			repaint();
		}
	};
	private final GraphLayoutCacheListener layoutListener = new GraphLayoutCacheListener() {
		public void graphLayoutCacheChanged(GraphLayoutCacheEvent e) {
			repaint();
		}
	};
	private final ChangeListener viewListener = new ChangeListener() {
		public void stateChanged(ChangeEvent e) {
			repaint();
		}
	};
	private final PropertyChangeListener scaleListener = new PropertyChangeListener() {
		public void propertyChange(PropertyChangeEvent e) {
			repaint();
		}
	};

	public Minimap(JGraph graph, JViewport viewport) {
		this.graph = graph;
		this.viewport = viewport;
		setOpaque(true);
		setPreferredSize(new Dimension(200, 150));
		graph.getModel().addGraphModelListener(modelListener);
		graph.getGraphLayoutCache().addGraphLayoutCacheListener(layoutListener);
		graph.addPropertyChangeListener(JGraph.SCALE_PROPERTY, scaleListener);
		viewport.addChangeListener(viewListener);
		MouseAdapter mouse = new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				dragMapping = mapping();
				centerOn(e.getPoint());
			}

			@Override
			public void mouseDragged(MouseEvent e) {
				centerOn(e.getPoint());
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				dragMapping = null;
				repaint();
			}
		};
		addMouseListener(mouse);
		addMouseMotionListener(mouse);
	}

	/** Removes the listeners added to the graph and the viewport. */
	public void dispose() {
		graph.getModel().removeGraphModelListener(modelListener);
		graph.getGraphLayoutCache().removeGraphLayoutCacheListener(layoutListener);
		graph.removePropertyChangeListener(JGraph.SCALE_PROPERTY, scaleListener);
		viewport.removeChangeListener(viewListener);
	}

	/** Uniform scaling that shows the whole world, centred in a map of the given size. */
	public static AffineTransform modelToMap(Rectangle2D world, Dimension map) {
		double scale = Math.min(map.width / world.getWidth(), map.height / world.getHeight());
		AffineTransform t = AffineTransform.getTranslateInstance((map.width - world.getWidth() * scale) / 2,
				(map.height - world.getHeight() * scale) / 2);
		t.scale(scale, scale);
		t.translate(-world.getX(), -world.getY());
		return t;
	}

	private Rectangle2D visibleModelArea() {
		Rectangle2D r = viewport.getViewRect();
		double s = graph.getScale();
		return new Rectangle2D.Double(r.getX() / s, r.getY() / s, Math.max(1, r.getWidth() / s),
				Math.max(1, r.getHeight() / s));
	}

	private AffineTransform mapping() {
		if (dragMapping != null) {
			return dragMapping;
		}
		Rectangle2D world = visibleModelArea();
		Rectangle2D content = graph.getCellBounds(graph.getRoots());
		if (content != null) {
			world = world.createUnion(content);
		}
		return modelToMap(world, getSize());
	}

	/** Where a model point is drawn on the map. */
	Point2D toMap(Point2D model) {
		return mapping().transform(model, null);
	}

	/** Scrolls the canvas so that the clicked place is in the middle, as far as scrolling allows. */
	public void centerOn(Point mapPoint) {
		Point2D model;
		try {
			model = mapping().inverseTransform(mapPoint, null);
		} catch (NoninvertibleTransformException e) {
			return; // the map has no size yet
		}
		Dimension extent = viewport.getExtentSize();
		Dimension view = viewport.getViewSize();
		int x = (int) (model.getX() * graph.getScale() - extent.width / 2.0);
		int y = (int) (model.getY() * graph.getScale() - extent.height / 2.0);
		viewport.setViewPosition(new Point(Math.max(0, Math.min(x, view.width - extent.width)),
				Math.max(0, Math.min(y, view.height - extent.height))));
	}

	@Override
	protected void paintComponent(Graphics g) {
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setColor(BACKGROUND);
		g2.fillRect(0, 0, getWidth(), getHeight());
		AffineTransform t = mapping();
		Object[] cells = graph.getDescendants(graph.getRoots());
		for (Object cell : cells) {
			if (cell instanceof JmtEdge) {
				Rectangle2D from = endBounds(((JmtEdge) cell).getSource());
				Rectangle2D to = endBounds(((JmtEdge) cell).getTarget());
				if (from != null && to != null) {
					g2.setColor(CONNECTION);
					g2.draw(t.createTransformedShape(new Line2D.Double(from.getCenterX(), from.getCenterY(),
							to.getCenterX(), to.getCenterY())));
				}
			}
		}
		for (Object cell : cells) {
			if (cell instanceof JmtCell || cell instanceof BlockingRegion) {
				Rectangle2D bounds = graph.getCellBounds(cell);
				if (bounds == null) {
					continue;
				}
				Shape shape = t.createTransformedShape(bounds);
				if (cell instanceof JmtCell) {
					g2.setColor(STATION);
					g2.fill(shape);
					g2.draw(shape); // keeps very small stations visible
				} else {
					g2.setColor(REGION);
					g2.draw(shape);
				}
			}
		}
		Shape view = t.createTransformedShape(visibleModelArea());
		g2.setColor(VIEW_FILL);
		g2.fill(view);
		g2.setColor(VIEW);
		g2.setStroke(new BasicStroke(1.5f));
		g2.draw(view);
		g2.setColor(BORDER);
		g2.setStroke(new BasicStroke(1f));
		g2.drawRect(0, 0, getWidth() - 1, getHeight() - 1);
		g2.dispose();
	}

	private Rectangle2D endBounds(Object port) {
		return port instanceof DefaultPort ? graph.getCellBounds(((DefaultPort) port).getParent()) : null;
	}
}
