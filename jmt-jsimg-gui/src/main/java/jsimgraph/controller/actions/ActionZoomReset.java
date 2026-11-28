package jsimgraph.controller.actions;

import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;

import jsimgraph.controller.Mediator;

public class ActionZoomReset extends AbstractJmodelAction {

	private static final long serialVersionUID = 1L;

	public ActionZoomReset(Mediator mediator) {
		super("Reset zoom", "ZoomReset", mediator);
		putValue(SHORT_DESCRIPTION, "Back to 100%");
		setAcceleratorKey(KeyEvent.VK_0, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask());
		setEnabled(false);
	}

	public void actionPerformed(ActionEvent e) {
		mediator.zoomReset();
	}
}
