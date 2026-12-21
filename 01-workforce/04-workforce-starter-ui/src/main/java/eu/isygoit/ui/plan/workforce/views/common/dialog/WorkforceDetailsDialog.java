package eu.isygoit.ui.plan.workforce.views.common.dialog;

import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.dialog.TabbedDetailsViewDialog;

/**
 * Workforce adapter for the shared read-only details dialog.
 */
public abstract class WorkforceDetailsDialog extends TabbedDetailsViewDialog {

    protected WorkforceDetailsDialog(String title) {
        super(title, I18n.t("workforce.dialog.tab.details"), I18n.t("workforce.dialog.tab.section"));
    }
}
