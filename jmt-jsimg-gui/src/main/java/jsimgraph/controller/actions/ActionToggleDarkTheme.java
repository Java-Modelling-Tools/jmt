package jsimgraph.controller.actions;

import java.awt.event.ActionEvent;

import jsimgraph.controller.Mediator;

public class ActionToggleDarkTheme extends AbstractJmodelAction {

	private static final long serialVersionUID = 1L;

	public ActionToggleDarkTheme(Mediator mediator) {
		super("Dark theme", mediator);
		putValue(SHORT_DESCRIPTION, "Use the dark theme from the next start");
		setSelectable(true);
	}

	public void actionPerformed(ActionEvent e) {
		mediator.toggleDarkTheme();
	}
}
