package eu.isygoit.ui.plan.workforce.views.academic.employee.dialog;

import eu.isygoit.api.EmployeeFacadeServiceApi;
import eu.isygoit.dto.data.EmployeeMinDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.dialog.DeleteActionDialog;
import eu.isygoit.ui.plan.workforce.views.academic.employee.EmployeeView;

public class DeleteEmployeeDialog extends DeleteActionDialog {

    public DeleteEmployeeDialog(EmployeeView parentView, EmployeeFacadeServiceApi service, EmployeeMinDto employee, Runnable onSuccess) {
        super(new DeleteActionDialog.Texts(
                        I18n.t("employee.dialog.delete.title"),
                        I18n.t("employee.dialog.delete.confirmation", employee.getFirstName() + " " + employee.getLastName()),
                        I18n.t("employee.dialog.delete.button"),
                        I18n.t("employee.dialog.delete.invalid.code"),
                        I18n.t("employee.dialog.delete.success"),
                        detail -> I18n.t("employee.dialog.delete.error", detail)),
                () -> service.delete(employee.getId()),
                onSuccess,
                parentView::showLoading,
                null);
        pinField.setLabel(I18n.t("employee.dialog.delete.pin.label"));
        pinField.setTooltipText(I18n.t("employee.dialog.delete.pin.tooltip"));
    }
}
