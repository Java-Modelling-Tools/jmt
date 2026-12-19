package jsimgraph.controller.actions;

import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

import jsimgraph.controller.Mediator;

public class ActionZoomIn extends AbstractJmodelAction {

	private static final long serialVersionUID = 1L;

	public ActionZoomIn(Mediator mediator) {
		super("Zoom in", "ZoomIn", mediator);
		putValue(SHORT_DESCRIPTION, "Zoom in");
		setAcceleratorKey(KeyEvent.VK_EQUALS, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
		setEnabled(false);
	}

	public void actionPerformed(ActionEvent e) {
		mediator.zoomIn();
	}
}
