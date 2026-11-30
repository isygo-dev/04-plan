package eu.isygoit.ui.edyra.maintenancesupply.views.common;

import eu.isygoit.ui.common.dialog.BaseActionDialog;

/**
 * MaintenanceSupply adapter for the shared action dialog base. Content is added as is:
 * dialogs with several logical groups build their own {@code TabSheet}, small
 * forms stay a single plain form (see {@link MaintenanceSupplyDialogLayout}).
 */
public abstract class MaintenanceSupplyActionDialog extends BaseActionDialog {

    protected MaintenanceSupplyActionDialog(String title, Runnable onSuccess) {
        super(title, onSuccess);
    }

    protected MaintenanceSupplyActionDialog(String title) {
        super(title);
    }
}
