package jsimgraph.fx;

import java.io.File;
import java.io.IOException;

import common.xml.HeadlessModelFileView;
import common.xml.ModelLoader;
import jmt.fx.editor.DocumentService;
import jmt.fx.editor.GraphDocument;
import jsimgraph.definitions.JSimGraphModel;

/** Loads and saves JSIMgraph models for the JavaFX editor, with the same reader and writer as the Swing editor. */
public final class ModelDocumentService implements DocumentService {

	@Override
	public String extension() {
		return ".jsimg";
	}

	@Override
	public GraphDocument create() {
		return new ModelGraphDocument(new JSimGraphModel(null), null);
	}

	@Override
	public GraphDocument open(File file) throws IOException {
		JSimGraphModel model = new JSimGraphModel(null);
		ModelLoader loader = new ModelLoader(ModelLoader.JMODEL, ModelLoader.JMODEL_SAVE, new HeadlessModelFileView());
		int state = loader.loadModel(model, null, file);
		if (state != ModelLoader.SUCCESS && state != ModelLoader.WARNING) {
			throw new IOException(loader.getFailureMotivation() != null ? loader.getFailureMotivation() : "The file could not be loaded");
		}
		return new ModelGraphDocument(model, file);
	}

	@Override
	public void save(GraphDocument document, File file) throws IOException {
		ModelGraphDocument d = (ModelGraphDocument) document;
		ModelLoader loader = new ModelLoader(ModelLoader.JMODEL, ModelLoader.JMODEL_SAVE, new HeadlessModelFileView());
		if (loader.saveModel(d.model, null, file) != ModelLoader.SUCCESS) {
			throw new IOException(loader.getFailureMotivation());
		}
		d.saved(file);
	}
}
