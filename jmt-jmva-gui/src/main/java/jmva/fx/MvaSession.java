package jmva.fx;

import java.io.File;
import java.io.IOException;

import analytical.ExactModel;
import jmt.common.exception.InputDataException;
import jmt.common.exception.SolverException;
import jmt.framework.xml.XMLUtils;
import solvers.dispatchers.SolverDispatcher;

/** A JMVA model being edited by the JavaFX window: the {@link ExactModel} plus its file, with load, save and solve. */
public final class MvaSession {

	private final ExactModel model;
	private File file;

	private MvaSession(ExactModel model, File file) {
		this.model = model;
		this.file = file;
	}

	public static MvaSession create() {
		return new MvaSession(new ExactModel(), null);
	}

	/** A session on a model built elsewhere, for example converted from a simulation model; it has no file yet. */
	public static MvaSession of(ExactModel model) {
		return new MvaSession(model, null);
	}

	public static MvaSession open(File f) throws IOException {
		ExactModel m = new ExactModel();
		try {
			if (!m.loadDocument(new XMLUtils().loadXML(f))) {
				throw new IOException("The file is not a valid JMVA model");
			}
		} catch (org.xml.sax.SAXException e) {
			throw new IOException("The file is not valid XML: " + e.getMessage(), e);
		}
		m.resetChanged();
		return new MvaSession(m, f);
	}

	public ExactModel model() {
		return model;
	}

	public File file() {
		return file;
	}

	public boolean isDirty() {
		return model.isChanged();
	}

	public void save(File f) throws IOException {
		try {
			if (!new XMLUtils().saveXML(model.createDocument(), f)) {
				throw new IOException("The model could not be written");
			}
		} catch (IOException e) {
			throw e;
		} catch (Exception e) {
			throw new IOException("The model could not be written: " + e.getMessage(), e);
		}
		file = f;
		model.resetChanged();
	}

	/** Solves with the algorithm set on the model and stores the results in it. Blocking: call off the UI thread. */
	public void solve() throws Exception {
		XMLUtils xml = new XMLUtils();
		File temp = File.createTempFile("jmt-mva", ".xml");
		try {
			if (!xml.saveXML(model.createDocument(), temp)) {
				throw new IOException("The model could not be written");
			}
			new SolverDispatcher().solve(temp);
			boolean changed = model.isChanged();
			if (!model.loadDocument(xml.loadXML(temp))) {
				throw new IOException("The solution could not be read back");
			}
			if (!changed) {
				model.resetChanged();
			}
		} catch (InputDataException | SolverException e) {
			throw new IllegalStateException(e.getMessage() != null ? e.getMessage() : e.toString(), e);
		} finally {
			temp.delete();
		}
	}
}
