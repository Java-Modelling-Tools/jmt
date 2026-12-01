package jsimgraph.controller;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

import common.definitions.CommonModel;

/** The classes ticked in the legend and the paths computed for them, kept for the canvas to draw. */
public class ClassHighlight {

	private final CommonModel model;
	private final Set<Object> selected = new LinkedHashSet<Object>();
	private ClassPaths paths;

	public ClassHighlight(CommonModel model) {
		this.model = model;
		this.paths = ClassPaths.compute(model, new ArrayList<Object>());
	}

	public void setSelected(Collection<Object> classKeys) {
		selected.clear();
		selected.addAll(classKeys);
		recompute();
	}

	public Set<Object> getSelected() {
		return new LinkedHashSet<Object>(selected);
	}

	/** Reads the model again; classes that no longer exist are dropped from the selection. */
	public void recompute() {
		selected.retainAll(model.getClassKeys());
		paths = ClassPaths.compute(model, new ArrayList<Object>(selected));
	}

	public ClassPaths paths() {
		return paths;
	}

	public float edgeWidth(double weight) {
		return 1.5f + 4f * (float) weight;
	}
}
