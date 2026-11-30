package eu.isygoit.ui.edyra.aps.views.common;

import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.dialog.TabbedDetailsViewDialog;

/**
 * Aps localization adapter for the shared read-only tabbed dialog base
 * (width, audit and file-metadata tabs come from the base).
 */
public abstract class ApsDetailsDialog extends TabbedDetailsViewDialog {

    protected ApsDetailsDialog(String title) {
        super(
                title,
                I18n.t("aps.dialog.tab.details"),
                I18n.t("aps.dialog.tab.section"));
    }
}
