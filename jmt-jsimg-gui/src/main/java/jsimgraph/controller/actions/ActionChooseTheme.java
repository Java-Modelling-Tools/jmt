package jsimgraph.controller.actions;

import java.awt.event.ActionEvent;

import jsimgraph.controller.Mediator;

public class ActionChooseTheme extends AbstractJmodelAction {

	private static final long serialVersionUID = 1L;

	public ActionChooseTheme(Mediator mediator) {
		super("Theme...", mediator);
		putValue(SHORT_DESCRIPTION, "Choose the light or a dark theme, from the next start");
	}

	public void actionPerformed(ActionEvent e) {
		mediator.chooseTheme();
	}
}
