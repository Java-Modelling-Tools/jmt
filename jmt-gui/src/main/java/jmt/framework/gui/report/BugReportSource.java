package jmt.framework.gui.report;

import java.io.File;

/** A window that can say which tool it is and hand over the model it is working on. */
public interface BugReportSource {

	String toolName();

	/** @return the model's file extension, or null if the tool has no model */
	String modelExtension();

	/** Writes the model as it is now, without marking it saved. */
	void writeModel(File file) throws Exception;
}
