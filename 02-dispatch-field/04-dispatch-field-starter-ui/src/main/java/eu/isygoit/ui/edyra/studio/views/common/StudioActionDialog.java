package eu.isygoit.ui.edyra.sispatchfield.views.common;

import eu.isygoit.ui.common.dialog.BaseActionDialog;

/**
 * DispatchField adapter for the shared action dialog base. Content is added as is:
 * dialogs with several logical groups build their own {@code TabSheet}, small
 * forms stay a single plain form (see {@link DispatchFieldDialogLayout}).
 */
public abstract class DispatchFieldActionDialog extends BaseActionDialog {

    protected DispatchFieldActionDialog(String title, Runnable onSuccess) {
        super(title, onSuccess);
    }

    protected DispatchFieldActionDialog(String title) {
        super(title);
    }
}
