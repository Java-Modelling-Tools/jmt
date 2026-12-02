package jsimgraph.controller;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Supplier;

import common.definitions.CommonModel;

/** The classes ticked in the legend and the paths computed for them, kept for the canvas to draw. */
public class ClassHighlight {

	/** The model is looked up each time: the editor swaps it when a file is opened. */
	private final Supplier<? extends CommonModel> model;
	private final Set<Object> selected = new LinkedHashSet<Object>();
	private ClassPaths paths;

	public ClassHighlight(Supplier<? extends CommonModel> model) {
		this.model = model;
		this.paths = ClassPaths.compute(model.get(), new ArrayList<Object>());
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
		selected.retainAll(model.get().getClassKeys());
		paths = ClassPaths.compute(model.get(), new ArrayList<Object>(selected));
	}

	public ClassPaths paths() {
		return paths;
	}

	public float edgeWidth(double weight) {
		return 1.5f + 4f * (float) weight;
	}
}
