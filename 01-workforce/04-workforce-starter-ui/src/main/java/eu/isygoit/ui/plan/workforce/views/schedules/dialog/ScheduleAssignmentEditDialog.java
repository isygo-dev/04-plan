package eu.isygoit.ui.plan.workforce.views.schedules.dialog;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.formlayout.FormLayout;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.EmployeeMinDto;
import eu.isygoit.dto.data.ScheduleAssignmentDto;
import eu.isygoit.dto.data.ScheduleAssignmentUpdateRequest;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.enums.IEnumEmployeeStatus;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.EmployeeFeignService;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Objects;

@Slf4j
public final class ScheduleAssignmentEditDialog extends AbstractEditionDialog {

    private final ScheduleFeignService schedules;
    private final ScheduleDto schedule;
    private final ScheduleAssignmentDto assignment;
    private final ComboBox<EmployeeMinDto> employee = new ComboBox<>();
    private final DatePicker workDate = new DatePicker();
    private boolean employeesLoaded;

    public ScheduleAssignmentEditDialog(ScheduleFeignService schedules,
                                 EmployeeFeignService employeeService, ScheduleDto schedule,
                                 ScheduleAssignmentDto assignment, Runnable onSuccess) {
        super(I18n.t("schedule.assignment.edit.title"), onSuccess);
        this.schedules = schedules;
        this.schedule = schedule;
        this.assignment = assignment;
        setOkButtonText(I18n.t("schedule.assignment.edit.save"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_M);
        employee.setLabel(I18n.t("schedule.assignment.edit.employee"));
        employee.setTooltipText(I18n.t("workforce.dialog.tooltip.employee"));
        employee.setRequired(true);
        employee.setItemLabelGenerator(value -> value.getCode() + " — " + value.getFullName());
        workDate.setLabel(I18n.t("schedule.assignment.edit.date"));
        workDate.setTooltipText(I18n.t("schedule.assignment.edit.tooltip.date"));
        workDate.setRequired(true);
        workDate.setValue(assignment.workDate());
        workDate.setMin(schedule.startDate());
        workDate.setMax(schedule.endDate());
        if (assignment.machineId() != null) {
            workDate.setReadOnly(true);
            workDate.setTooltipText(I18n.t("schedule.assignment.edit.machine.date"));
        }
        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(employee, workDate);
        addContent(form);
        loadEmployees(employeeService);
    }

    private void loadEmployees(EmployeeFeignService employeeService) {
        try {
            ResponseEntity<PaginatedResponseDto<EmployeeMinDto>> response = employeeService.findAll(0, 1000);
            PaginatedResponseDto<EmployeeMinDto> page = response == null ? null : response.getBody();
            if (response == null || !response.getStatusCode().is2xxSuccessful()
                    || page == null || page.getContent() == null) {
                throw new IllegalStateException("No employee response");
            }
            List<EmployeeMinDto> options = page.getContent().stream()
                    .filter(value -> value.getStatus() == IEnumEmployeeStatus.Types.ACTIVE)
                    .filter(value -> value.getSite() != null
                            && Objects.equals(value.getSite().getId(), schedule.siteId()))
                    .toList();
            employee.setItems(options);
            options.stream().filter(value -> Objects.equals(value.getId(), assignment.employeeId()))
                    .findFirst().ifPresent(employee::setValue);
            employeesLoaded = true;
        } catch (Exception ex) {
            log.error("Failed to load employees for manual schedule assignment", ex);
            AppNotifications.error(I18n.t("schedule.assignment.edit.load.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
        }
    }

    @Override
    protected boolean onOk() {
        if (!employeesLoaded || employee.getValue() == null || workDate.getValue() == null) {
            append(I18n.t("schedule.assignment.edit.required"));
            return false;
        }
        employee.setEnabled(false);
        try {
            ResponseEntity<ScheduleDto> response = schedules.updateAssignment(schedule.id(), assignment.id(),
                    new ScheduleAssignmentUpdateRequest(employee.getValue().getId(), workDate.getValue()));
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("schedule.assignment.edit.save.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                return false;
            }
            append(I18n.t("schedule.assignment.edit.save.success"));
            return true;
        } catch (Exception ex) {
            log.error("Manual Workforce assignment update was rejected for schedule {} assignment {}",
                    schedule.id(), assignment.id(), ex);
            AppNotifications.error(I18n.t("schedule.assignment.edit.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            append(I18n.t("schedule.assignment.edit.save.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(ex)));
            return false;
        } finally {
            employee.setEnabled(true);
        }
    }
}
