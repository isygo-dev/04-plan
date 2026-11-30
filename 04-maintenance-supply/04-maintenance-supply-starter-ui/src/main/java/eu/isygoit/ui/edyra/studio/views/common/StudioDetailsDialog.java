package eu.isygoit.ui.edyra.maintenancesupply.views.common;

import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.dialog.TabbedDetailsViewDialog;

/**
 * MaintenanceSupply localization adapter for the shared read-only tabbed dialog base
 * (width, audit and file-metadata tabs come from the base).
 */
public abstract class MaintenanceSupplyDetailsDialog extends TabbedDetailsViewDialog {

    protected MaintenanceSupplyDetailsDialog(String title) {
        super(
                title,
                I18n.t("maintenancesupply.dialog.tab.details"),
                I18n.t("maintenancesupply.dialog.tab.section"));
    }
}
