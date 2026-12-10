package eu.isygoit.ui.plan.maintenance.views.common;

import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.dialog.TabbedDetailsViewDialog;

/**
 * Maintenance localization adapter for the shared read-only tabbed dialog base
 * (width, audit and file-metadata tabs come from the base).
 */
public abstract class MaintenanceDetailsDialog extends TabbedDetailsViewDialog {

    protected MaintenanceDetailsDialog(String title) {
        super(
                title,
                I18n.t("maintenance.dialog.tab.details"),
                I18n.t("maintenance.dialog.tab.section"));
    }
}
