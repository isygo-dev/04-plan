package eu.isygoit.ui.plan.dispatch.views.common;

import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.dialog.TabbedDetailsViewDialog;

/**
 * Dispatch localization adapter for the shared read-only tabbed dialog base
 * (width, audit and file-metadata tabs come from the base).
 */
public abstract class DispatchDetailsDialog extends TabbedDetailsViewDialog {

    protected DispatchDetailsDialog(String title) {
        super(
                title,
                I18n.t("dispatch.dialog.tab.details"),
                I18n.t("dispatch.dialog.tab.section"));
    }
}
