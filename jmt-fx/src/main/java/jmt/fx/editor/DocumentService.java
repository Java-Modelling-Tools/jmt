package jmt.fx.editor;

import java.io.File;
import java.io.IOException;

/** Creates, loads and stores {@link GraphDocument}s; the editor window stays ignorant of file formats. */
public interface DocumentService {

	/** File name extension used when the user types a name without one, with the dot. */
	String extension();

	GraphDocument create();

	/** @throws IOException with a message the user can read, when the file cannot be loaded */
	GraphDocument open(File file) throws IOException;

	/** Writes the document and makes {@code file} its file; it is no longer dirty afterwards. */
	void save(GraphDocument document, File file) throws IOException;
}
