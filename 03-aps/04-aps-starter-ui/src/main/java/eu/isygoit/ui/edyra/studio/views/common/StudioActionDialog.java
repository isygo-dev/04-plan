package eu.isygoit.ui.edyra.aps.views.common;

import eu.isygoit.ui.common.dialog.BaseActionDialog;

/**
 * Aps adapter for the shared action dialog base. Content is added as is:
 * dialogs with several logical groups build their own {@code TabSheet}, small
 * forms stay a single plain form (see {@link ApsDialogLayout}).
 */
public abstract class ApsActionDialog extends BaseActionDialog {

    protected ApsActionDialog(String title, Runnable onSuccess) {
        super(title, onSuccess);
    }

    protected ApsActionDialog(String title) {
        super(title);
    }
}
