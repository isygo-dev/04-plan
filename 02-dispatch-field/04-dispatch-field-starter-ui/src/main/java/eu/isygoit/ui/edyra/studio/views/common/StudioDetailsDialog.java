package eu.isygoit.ui.edyra.sispatchfield.views.common;

import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.dialog.TabbedDetailsViewDialog;

/**
 * DispatchField localization adapter for the shared read-only tabbed dialog base
 * (width, audit and file-metadata tabs come from the base).
 */
public abstract class DispatchFieldDetailsDialog extends TabbedDetailsViewDialog {

    protected DispatchFieldDetailsDialog(String title) {
        super(
                title,
                I18n.t("sispatchfield.dialog.tab.details"),
                I18n.t("sispatchfield.dialog.tab.section"));
    }
}
