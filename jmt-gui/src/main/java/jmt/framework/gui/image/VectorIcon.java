package jmt.framework.gui.image;

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.net.URL;

import javax.swing.ImageIcon;

import com.github.weisj.jsvg.SVGDocument;
import com.github.weisj.jsvg.parser.SVGLoader;
import com.github.weisj.jsvg.view.ViewBox;

/**
 * An icon drawn from an SVG file, sharp at any scale, optionally mirrored and rotated. It is an
 * <code>ImageIcon</code> so that code asking for a bitmap still gets one, at the drawing's size.
 * The size does not follow screen or font scaling: diagrams are laid out around it.
 */
public class VectorIcon extends ImageIcon {

	private static final long serialVersionUID = 1L;

	private final URL svg;
	private final boolean mirrored;
	private final double angle;
	/** Size of the transformed drawing; the same as the bitmap ImageIcon reports */
	private final int width;
	private final int height;
	/** Parsed on first use; not serialized, as cell attributes may be copied through streams */
	private transient SVGDocument document;

	public VectorIcon(URL svg) {
		this(svg, false, 0);
	}

	public VectorIcon(VectorIcon base, boolean mirrored, double angleDegrees) {
		this(base.svg, mirrored, angleDegrees);
		document = base.document();
	}

	private VectorIcon(URL svg, boolean mirrored, double angleDegrees) {
		this.svg = svg;
		this.mirrored = mirrored;
		this.angle = Math.toRadians(angleDegrees);
		double w = document().size().width;
		double h = document().size().height;
		// Same rounding as ImageLoader.rotate, so rotated stations keep their size
		width = (int) Math.ceil(w * Math.abs(Math.cos(angle)) + h * Math.abs(Math.sin(angle)));
		height = (int) Math.ceil(w * Math.abs(Math.sin(angle)) + h * Math.abs(Math.cos(angle)));

		BufferedImage bitmap = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = bitmap.createGraphics();
		paintIcon(null, g, 0, 0);
		g.dispose();
		setImage(bitmap);
	}

	@Override
	public void paintIcon(Component c, Graphics graphics, int x, int y) {
		float w = document().size().width;
		float h = document().size().height;
		Graphics2D g = (Graphics2D) graphics.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		g.translate(x + (width - w) / 2.0, y + (height - h) / 2.0);
		g.rotate(angle, w / 2.0, h / 2.0);
		if (mirrored) {
			g.translate(w, 0);
			g.scale(-1, 1);
		}
		document().render(c, g, new ViewBox(0, 0, w, h));
		g.dispose();
	}

	private SVGDocument document() {
		if (document == null) {
			document = new SVGLoader().load(svg);
			if (document == null) {
				throw new IllegalArgumentException("Not a readable SVG file: " + svg);
			}
		}
		return document;
	}
}
