package eu.isygoit.ui.plan.workforce.views.events;

import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.TextArea;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.ProductionEventDto;
import eu.isygoit.dto.data.EmployeeMinDto;
import eu.isygoit.dto.data.MachineDto;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.TeamDto;
import eu.isygoit.enums.IEnumEmployeeStatus;
import eu.isygoit.enums.ProductionEventType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.aps.ApsProductionModelFeignService;
import eu.isygoit.plan.feign.workforce.EmployeeFeignService;
import eu.isygoit.plan.feign.workforce.MachineFeignService;
import eu.isygoit.plan.feign.workforce.ProductionEventFeignService;
import eu.isygoit.plan.feign.workforce.TeamFeignService;
import eu.isygoit.ui.common.notification.AppNotifications;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.Objects;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProductionModelDto;

@Slf4j
final class ProductionEventDialog extends Dialog {

    private final ScheduleDto schedule;
    private final ProductionEventFeignService service;
    private final Runnable onSuccess;
    private final ComboBox<ProductionEventType> type = new ComboBox<>();
    private final Div typeHelp = new Div();
    private final DateTimePicker occurredAt = new DateTimePicker();
    private final DateTimePicker startsAt = new DateTimePicker();
    private final DateTimePicker endsAt = new DateTimePicker();
    private final DateTimePicker dueAt = new DateTimePicker();
    private final ComboBox<EmployeeMinDto> employee = new ComboBox<>();
    private final ComboBox<MachineDto> machine = new ComboBox<>();
    private final ComboBox<TeamDto> team = new ComboBox<>();
    private final ComboBox<ProductionLineDto> line = new ComboBox<>();
    private final IntegerField quantity = new IntegerField();
    private final TextArea comment = new TextArea();

    ProductionEventDialog(ScheduleDto schedule, ProductionEventFeignService service,
                          EmployeeFeignService employees, MachineFeignService machines, TeamFeignService teams,
                          ApsProductionModelFeignService productionModels, Runnable onSuccess) {
        this.schedule = Objects.requireNonNull(schedule);
        this.service = Objects.requireNonNull(service);
        this.onSuccess = Objects.requireNonNull(onSuccess);
        setHeaderTitle(I18n.t("production.event.dialog.title"));
        setWidth("min(42rem, 95vw)");
        type.setLabel(I18n.t("production.event.field.type"));
        type.setItems(ProductionEventType.values());
        type.setItemLabelGenerator(value -> I18n.t("production.event.type." + value.name().toLowerCase()));
        type.setRequiredIndicatorVisible(true);
        typeHelp.addClassNames("production-event-dialog__type-help", "field-help");
        occurredAt.setLabel(I18n.t("production.event.field.occurredAt"));
        occurredAt.setValue(LocalDateTime.now());
        startsAt.setLabel(I18n.t("production.event.field.startsAt"));
        endsAt.setLabel(I18n.t("production.event.field.endsAt"));
        dueAt.setLabel(I18n.t("production.event.field.dueAt"));
        employee.setLabel(I18n.t("production.event.field.employee"));
        employee.setItemLabelGenerator(value -> value.getFullName().isBlank()
                ? Objects.toString(value.getCode(), "") : value.getFullName());
        machine.setLabel(I18n.t("production.event.field.machine"));
        machine.setItemLabelGenerator(value -> optionLabel(value.getCode(), value.getName()));
        team.setLabel(I18n.t("production.event.field.team"));
        team.setItemLabelGenerator(value -> optionLabel(value.getCode(), value.getName()));
        line.setLabel(I18n.t("production.event.field.line"));
        line.setItemLabelGenerator(value -> value.getCode() == null || value.getCode().isBlank()
                ? value.getName() : value.getCode() + " — " + value.getName());
        quantity.setLabel(I18n.t("production.event.field.quantity"));
        quantity.setMin(1);
        comment.setLabel(I18n.t("production.event.field.comment"));
        comment.setMaxLength(1000);
        type.addValueChangeListener(event -> updateFields(event.getValue()));

        FormLayout form = new FormLayout(type, typeHelp, occurredAt, startsAt, endsAt, dueAt,
                employee, machine, team, line, quantity, comment);
        form.setResponsiveSteps(new FormLayout.ResponsiveStep("0", 1),
                new FormLayout.ResponsiveStep("32rem", 2));
        Button cancel = new Button(I18n.t("common.action.cancel"), event -> close());
        Button save = new Button(I18n.t("production.event.action.create"), event -> save());
        getFooter().add(cancel, save);
        add(form);
        loadReferences(employees, machines, teams, productionModels);
        updateFields(null);
    }

    private void loadReferences(EmployeeFeignService employeeService, MachineFeignService machineService,
                                TeamFeignService teamService, ApsProductionModelFeignService productionModels) {
        try {
            ResponseEntity<PaginatedResponseDto<EmployeeMinDto>> employeeResponse =
                    employeeService.findAll(0, 1000);
            PaginatedResponseDto<EmployeeMinDto> employeePage =
                    employeeResponse == null ? null : employeeResponse.getBody();
            if (employeeResponse == null || !employeeResponse.getStatusCode().is2xxSuccessful()
                    || employeePage == null || employeePage.getContent() == null) {
                throw new IllegalStateException("No employee response");
            }
            employee.setItems(employeePage.getContent().stream()
                    .filter(value -> value.getStatus() == IEnumEmployeeStatus.Types.ACTIVE)
                    .filter(value -> value.getSite() != null
                            && Objects.equals(value.getSite().getId(), schedule.siteId()))
                    .toList());

            ResponseEntity<PaginatedResponseDto<MachineDto>> machineResponse = machineService.findAll(0, 1000);
            PaginatedResponseDto<MachineDto> machinePage =
                    machineResponse == null ? null : machineResponse.getBody();
            if (machineResponse == null || !machineResponse.getStatusCode().is2xxSuccessful()
                    || machinePage == null || machinePage.getContent() == null) {
                throw new IllegalStateException("No machine response");
            }
            machine.setItems(machinePage.getContent().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive()))
                    .filter(value -> value.getSite() != null
                            && Objects.equals(value.getSite().getId(), schedule.siteId()))
                    .toList());

            ResponseEntity<PaginatedResponseDto<TeamDto>> teamResponse = teamService.findAll(0, 1000);
            PaginatedResponseDto<TeamDto> teamPage = teamResponse == null ? null : teamResponse.getBody();
            if (teamResponse == null || !teamResponse.getStatusCode().is2xxSuccessful()
                    || teamPage == null || teamPage.getContent() == null) {
                throw new IllegalStateException("No team response");
            }
            team.setItems(teamPage.getContent().stream()
                    .filter(value -> Boolean.TRUE.equals(value.getActive()))
                    .filter(value -> value.getSite() != null
                            && Objects.equals(value.getSite().getId(), schedule.siteId()))
                    .toList());

            ResponseEntity<ProductionModelDto> modelResponse = productionModels.getModel(schedule.siteId());
            ProductionModelDto model = modelResponse == null ? null : modelResponse.getBody();
            if (modelResponse == null || !modelResponse.getStatusCode().is2xxSuccessful()
                    || model == null || model.getLines() == null) {
                throw new IllegalStateException("No APS production model response");
            }
            line.setItems(model.getLines());
        } catch (RuntimeException exception) {
            log.error("Failed to load production event reference data for schedule {}", schedule.id(), exception);
            AppNotifications.error(I18n.t("production.event.error.load"));
        }
    }

    private void updateFields(ProductionEventType selected) {
        typeHelp.removeAll();
        typeHelp.setVisible(selected != null);
        if (selected != null) {
            typeHelp.add(typeIcon(selected).create(),
                    new Span(I18n.t("production.event.help." + selected.name().toLowerCase())));
        }
        boolean interval = selected == ProductionEventType.EMPLOYEE_ABSENCE
                || selected == ProductionEventType.MACHINE_BREAKDOWN
                || selected == ProductionEventType.UNEXPECTED_MAINTENANCE
                || selected == ProductionEventType.SUPPLIER_DELAY
                || selected == ProductionEventType.TEAM_UNAVAILABLE;
        startsAt.setVisible(interval);
        endsAt.setVisible(interval);
        employee.setVisible(selected == ProductionEventType.EMPLOYEE_ABSENCE);
        machine.setVisible(selected == ProductionEventType.MACHINE_BREAKDOWN
                || selected == ProductionEventType.UNEXPECTED_MAINTENANCE);
        team.setVisible(selected == ProductionEventType.TEAM_UNAVAILABLE);
        line.setVisible(selected == ProductionEventType.SUPPLIER_DELAY
                || selected == ProductionEventType.URGENT_ORDER
                || selected == ProductionEventType.QUALITY_DEFECT
                || selected == ProductionEventType.TARGET_MISSED);
        quantity.setVisible(selected == ProductionEventType.URGENT_ORDER
                || selected == ProductionEventType.QUALITY_DEFECT
                || selected == ProductionEventType.TARGET_MISSED);
        dueAt.setVisible(selected == ProductionEventType.URGENT_ORDER
                || selected == ProductionEventType.QUALITY_DEFECT);
    }

    private static VaadinIcon typeIcon(ProductionEventType type) {
        return switch (type) {
            case EMPLOYEE_ABSENCE -> VaadinIcon.USER;
            case MACHINE_BREAKDOWN, UNEXPECTED_MAINTENANCE -> VaadinIcon.TOOLS;
            case SUPPLIER_DELAY -> VaadinIcon.CLOCK;
            case URGENT_ORDER -> VaadinIcon.PAPERPLANE;
            case QUALITY_DEFECT -> VaadinIcon.WARNING;
            case TARGET_MISSED -> VaadinIcon.CHECK;
            case TEAM_UNAVAILABLE -> VaadinIcon.USERS;
        };
    }

    private void save() {
        ProductionEventType selected = type.getValue();
        if (selected == null || occurredAt.getValue() == null) {
            AppNotifications.error(I18n.t("production.event.error.required"));
            return;
        }
        try {
            ProductionEventDto dto = new ProductionEventDto();
            dto.setScheduleId(schedule.id());
            dto.setType(selected);
            dto.setOccurredAt(occurredAt.getValue());
            dto.setStartsAt(startsAt.getValue());
            dto.setEndsAt(endsAt.getValue());
            dto.setDueAt(dueAt.getValue());
            dto.setEmployeeId(employee.getValue() == null ? null : employee.getValue().getId());
            dto.setMachineId(machine.getValue() == null ? null : machine.getValue().getId());
            dto.setTeamId(team.getValue() == null ? null : team.getValue().getId());
            dto.setLineId(line.getValue() == null ? null : line.getValue().getId());
            dto.setQuantity(quantity.getValue() == null ? null : quantity.getValue().longValue());
            dto.setComment(comment.getValue());
            service.create(dto);
            close();
            onSuccess.run();
        } catch (RuntimeException exception) {
            AppNotifications.error(I18n.t("production.event.error.save",
                    eu.isygoit.ui.plan.workforce.views.common.ServiceErrors.message(exception)));
        }
    }

    private static String optionLabel(String code, String name) {
        if (code == null || code.isBlank()) {
            return Objects.toString(name, "");
        }
        return name == null || name.isBlank() ? code : code + " — " + name;
    }

}
