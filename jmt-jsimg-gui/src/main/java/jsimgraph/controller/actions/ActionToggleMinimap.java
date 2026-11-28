package jsimgraph.controller.actions;

import java.awt.event.ActionEvent;

import jsimgraph.controller.Mediator;

public class ActionToggleMinimap extends AbstractJmodelAction {

	private static final long serialVersionUID = 1L;

	public ActionToggleMinimap(Mediator mediator) {
		super("Show minimap", "Minimap", mediator);
		putValue(SHORT_DESCRIPTION, "Show or hide the minimap");
		setSelectable(true);
		setEnabled(false);
	}

	public void actionPerformed(ActionEvent e) {
		mediator.toggleMinimap();
	}
}
