package eu.isygoit.ui.plan.workforce.views.common;

import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.dialog.TabbedDetailsViewDialog;

/**
 * Workforce localization adapter for the shared read-only tabbed dialog base
 * (width, audit and file-metadata tabs come from the base).
 */
public abstract class WorkforceDetailsDialog extends TabbedDetailsViewDialog {

    protected WorkforceDetailsDialog(String title) {
        super(
                title,
                I18n.t("workforce.dialog.tab.details"),
                I18n.t("workforce.dialog.tab.section"));
    }
}
