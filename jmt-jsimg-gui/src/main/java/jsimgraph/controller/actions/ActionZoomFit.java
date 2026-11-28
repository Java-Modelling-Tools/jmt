package jsimgraph.controller.actions;

import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

import jsimgraph.controller.Mediator;

public class ActionZoomFit extends AbstractJmodelAction {

	private static final long serialVersionUID = 1L;

	public ActionZoomFit(Mediator mediator) {
		super("Fit to window", "ZoomFit", mediator);
		putValue(SHORT_DESCRIPTION, "Fit the model to the window");
		setAcceleratorKey(KeyEvent.VK_9, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
		setEnabled(false);
	}

	public void actionPerformed(ActionEvent e) {
		mediator.zoomToFit();
	}
}
