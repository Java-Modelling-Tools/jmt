package jmt.framework.gui.components;

import javax.imageio.ImageIO;

import org.freehep.graphicsbase.util.export.ExportDialog;
import org.freehep.graphicsbase.util.export.ExportFileType;
import org.freehep.graphicsio.emf.EMFExportFileType;
import org.freehep.graphicsio.exportchooser.ImageExportFileType;
import org.freehep.graphicsio.gif.GIFExportFileType;
import org.freehep.graphicsio.java.JAVAExportFileType;
import org.freehep.graphicsio.pdf.PDFExportFileType;
import org.freehep.graphicsio.ppm.PPMExportFileType;
import org.freehep.graphicsio.ps.EPSExportFileType;
import org.freehep.graphicsio.ps.PSExportFileType;
import org.freehep.graphicsio.raw.RawExportFileType;
import org.freehep.graphicsio.svg.SVGExportFileType;
import org.freehep.graphicsio.swf.SWFExportFileType;

/**
 * Builds the "export as image" dialog. FreeHEP's own constructor looks its formats up in a
 * registry that Java 9 and later reject, so they are listed here instead.
 */
public final class ExportDialogs {

	private ExportDialogs() {
	}

	public static ExportDialog create(String creator) {
		ExportDialog dialog = new ExportDialog(creator, false);
		// vector formats first: FreeHEP always preselects the second entry
		for (ExportFileType type : new ExportFileType[] {
				new PDFExportFileType(), new EPSExportFileType(), new SVGExportFileType(), new PSExportFileType(),
				new EMFExportFileType(), image("png"), image("jpg"), image("bmp"), new GIFExportFileType(),
				new SWFExportFileType(), new JAVAExportFileType(), new PPMExportFileType(), new RawExportFileType() }) {
			dialog.addExportFileType(type);
		}
		return dialog;
	}

	private static ExportFileType image(String format) {
		return new ImageExportFileType(ImageIO.getImageWritersByFormatName(format).next().getOriginatingProvider());
	}
}
