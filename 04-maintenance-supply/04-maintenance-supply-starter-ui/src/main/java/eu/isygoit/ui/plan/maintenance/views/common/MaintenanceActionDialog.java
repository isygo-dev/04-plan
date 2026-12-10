package eu.isygoit.ui.plan.maintenance.views.common;

import eu.isygoit.ui.common.dialog.BaseActionDialog;

/**
 * Maintenance adapter for the shared action dialog base. Content is added as is:
 * dialogs with several logical groups build their own {@code TabSheet}, small
 * forms stay a single plain form (see {@link MaintenanceDialogLayout}).
 */
public abstract class MaintenanceActionDialog extends BaseActionDialog {

    protected MaintenanceActionDialog(String title, Runnable onSuccess) {
        super(title, onSuccess);
    }

    protected MaintenanceActionDialog(String title) {
        super(title);
    }
}
