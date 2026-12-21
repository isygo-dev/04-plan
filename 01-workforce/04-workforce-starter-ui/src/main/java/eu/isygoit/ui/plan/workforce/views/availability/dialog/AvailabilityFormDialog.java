package eu.isygoit.ui.plan.workforce.views.availability.dialog;

import com.vaadin.flow.component.Component;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.notification.AppNotifications;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public final class AvailabilityFormDialog extends AbstractEditionDialog {
    private final Runnable saveAction;

    public AvailabilityFormDialog(String title, Component fields, Runnable saveAction) {
        super(title);
        this.saveAction = saveAction;
        addContent(fields);
    }

    @Override
    protected boolean onOk() {
        try {
            saveAction.run();
            AppNotifications.success(I18n.t("workforce.common.saved"));
            return true;
        } catch (Exception ex) {
            log.warn("Unable to save Workforce availability record", ex);
            AppNotifications.error(I18n.t("workforce.common.save.error"));
            return false;
        }
    }
}
