package eu.isygoit.ui.plan.dispatch.views.common;

import eu.isygoit.ui.common.dialog.BaseActionDialog;

/**
 * Dispatch adapter for the shared action dialog base. Content is added as is:
 * dialogs with several logical groups build their own {@code TabSheet}, small
 * forms stay a single plain form (see {@link DispatchDialogLayout}).
 */
public abstract class DispatchActionDialog extends BaseActionDialog {

    protected DispatchActionDialog(String title, Runnable onSuccess) {
        super(title, onSuccess);
    }

    protected DispatchActionDialog(String title) {
        super(title);
    }
}
