package jsimgraph.controller.actions;

import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

import jsimgraph.controller.Mediator;

public class ActionZoomOut extends AbstractJmodelAction {

	private static final long serialVersionUID = 1L;

	public ActionZoomOut(Mediator mediator) {
		super("Zoom out", "ZoomOut", mediator);
		putValue(SHORT_DESCRIPTION, "Zoom out");
		setAcceleratorKey(KeyEvent.VK_MINUS, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
		setEnabled(false);
	}

	public void actionPerformed(ActionEvent e) {
		mediator.zoomOut();
	}
}
