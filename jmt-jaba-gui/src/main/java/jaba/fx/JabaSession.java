package jaba.fx;

import java.io.File;
import java.io.IOException;

import jaba.JabaModel;
import jaba.JabaResults;
import jaba.link.SolverDispatcher;
import jmt.framework.xml.XMLUtils;

/** A JABA model being edited by the JavaFX window: the {@link JabaModel} plus its file, with load, save and solve. */
public final class JabaSession {

	private final JabaModel model;
	private File file;

	private JabaSession(JabaModel model, File file) {
		this.model = model;
		this.file = file;
	}

	/** A new model: JABA works on two or three classes, so start with two classes and two stations. */
	public static JabaSession create() {
		JabaModel m = new JabaModel();
		m.resize(2, 2);
		m.setClassNames(new String[] { "Class1", "Class2" });
		m.setStationNames(new String[] { "Station1", "Station2" });
		m.setServiceTimes(new double[][][] { { { 2.0 }, { 1.0 } }, { { 1.0 }, { 2.0 } } });
		m.resetChanged();
		return new JabaSession(m, null);
	}

	public static JabaSession open(File f) throws IOException {
		JabaModel m = new JabaModel();
		try {
			if (!m.loadDocument(new XMLUtils().loadXML(f))) {
				throw new IOException("The file is not a valid JABA model");
			}
		} catch (org.xml.sax.SAXException e) {
			throw new IOException("The file is not valid XML: " + e.getMessage(), e);
		}
		m.resetChanged();
		return new JabaSession(m, f);
	}

	public JabaModel model() {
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

	/** Computes the saturation sectors and convex hull; JABA handles models of exactly two or three classes. */
	public JabaResults solve() throws Exception {
		if (model.getClasses() < 2 || model.getClasses() > 3) {
			throw new IllegalStateException("JABA needs two or three classes; this model has " + model.getClasses() + ".");
		}
		boolean changed = model.isChanged();
		try {
			JabaResults r = new SolverDispatcher().solve(model);
			model.setResults(r);
			return r;
		} catch (jmt.common.exception.InputDataException | jmt.common.exception.SolverException e) {
			throw new IllegalStateException(e.getMessage() != null ? e.getMessage() : e.toString(), e);
		} finally {
			if (!changed) {
				model.resetChanged();
			}
		}
	}
}
