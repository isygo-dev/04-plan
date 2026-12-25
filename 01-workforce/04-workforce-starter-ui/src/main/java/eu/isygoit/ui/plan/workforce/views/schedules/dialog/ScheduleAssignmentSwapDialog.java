package eu.isygoit.ui.plan.workforce.views.schedules.dialog;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.formlayout.FormLayout;
import eu.isygoit.dto.data.ScheduleAssignmentDto;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import eu.isygoit.ui.common.dialog.AbstractEditionDialog;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceDialogLayout;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.Objects;

@Slf4j
public final class ScheduleAssignmentSwapDialog extends AbstractEditionDialog {

    private final ScheduleFeignService schedules;
    private final ScheduleDto schedule;
    private final ScheduleAssignmentDto assignment;
    private final ComboBox<ScheduleAssignmentDto> otherAssignment = new ComboBox<>();

    public ScheduleAssignmentSwapDialog(ScheduleFeignService schedules, ScheduleDto schedule,
                                 ScheduleAssignmentDto assignment, Runnable onSuccess) {
        super(I18n.t("schedule.assignment.swap.title"), onSuccess);
        this.schedules = schedules;
        this.schedule = schedule;
        this.assignment = assignment;
        setOkButtonText(I18n.t("schedule.assignment.swap.save"));
        WorkforceDialogLayout.size(this, WorkforceDialogLayout.WIDTH_M);
        otherAssignment.setLabel(I18n.t("schedule.assignment.swap.target"));
        otherAssignment.setTooltipText(I18n.t("schedule.assignment.swap.tooltip.target"));
        otherAssignment.setRequired(true);
        otherAssignment.setItemLabelGenerator(value -> value.firstName() + " " + value.lastName()
                + " — " + value.workDate() + " — " + value.shiftName());
        otherAssignment.setItems(schedule.assignments().stream()
                .filter(value -> !Objects.equals(value.id(), assignment.id()))
                .filter(value -> !value.locked())
                .toList());
        FormLayout form = WorkforceDialogLayout.responsiveForm();
        form.add(otherAssignment);
        addContent(form);
    }

    @Override
    protected boolean onOk() {
        ScheduleAssignmentDto other = otherAssignment.getValue();
        if (other == null) {
            append(I18n.t("schedule.assignment.swap.required"));
            return false;
        }
        try {
            ResponseEntity<ScheduleDto> response =
                    schedules.swapAssignments(schedule.id(), assignment.id(), other.id());
            if (response == null || !response.getStatusCode().is2xxSuccessful()) {
                append(I18n.t("schedule.assignment.swap.error",
                        eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.responseMessage(response)));
                return false;
            }
            append(I18n.t("schedule.assignment.swap.success"));
            return true;
        } catch (Exception exception) {
            log.error("Failed to swap Workforce schedule {} assignments {} and {}",
                    schedule.id(), assignment.id(), other.id(), exception);
            AppNotifications.error(I18n.t("schedule.assignment.swap.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
            append(I18n.t("schedule.assignment.swap.error",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
            return false;
        }
    }
}
