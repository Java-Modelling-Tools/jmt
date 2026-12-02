package jsimgraph.controller.actions;

import java.awt.event.ActionEvent;

import jsimgraph.controller.Mediator;

public class ActionToggleClassLegend extends AbstractJmodelAction {

	private static final long serialVersionUID = 1L;

	public ActionToggleClassLegend(Mediator mediator) {
		super("Show class legend", "ClassLegend", mediator);
		putValue(SHORT_DESCRIPTION, "Show or hide the legend of the job classes");
		setSelectable(true);
		setEnabled(false);
	}

	public void actionPerformed(ActionEvent e) {
		mediator.toggleClassLegend();
	}
}
