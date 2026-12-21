package eu.isygoit.ui.plan.workforce.views.common.dialog;

import eu.isygoit.ui.common.dialog.BaseActionDialog;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;

/**
 * Workforce adapter for the shared action dialog base. Content is added as is:
 * dialogs with several logical groups build their own {@code TabSheet}, small
 * forms stay a single plain form (see {@link WorkforceDialogLayout}).
 */
public abstract class WorkforceActionDialog extends BaseActionDialog {

    protected WorkforceActionDialog(String title, Runnable onSuccess) {
        super(title, onSuccess);
    }

    protected WorkforceActionDialog(String title) {
        super(title);
    }
}
