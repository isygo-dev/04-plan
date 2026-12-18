package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.checkbox.CheckboxGroup;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.StreamResource;
import com.vaadin.flow.spring.annotation.RouteScope;
import com.vaadin.flow.spring.annotation.SpringComponent;
import eu.isygoit.dto.data.*;
import eu.isygoit.enums.ScheduleAssignmentOrigin;
import eu.isygoit.enums.ScheduleFindingSeverity;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.enums.WorkforceRuleType;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.*;
import eu.isygoit.ui.common.component.PageHeader;
import eu.isygoit.ui.common.notification.AppNotifications;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceCardActions;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceEnumTag;
import eu.isygoit.ui.plan.workforce.views.common.WorkforceListCard;
import eu.isygoit.dto.response.ScenarioComparison;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@SpringComponent
@RouteScope
@Route(value = "workforce/schedules", layout = WorkforceMainLayout.class)
@PermitAll
@Slf4j
public class ScheduleView extends VerticalLayout {
    private final ScheduleFeignService service;
    private final SiteFeignService sites;
    private final RuleSetFeignService ruleSets;
    private final EmployeeFeignService employees;
    private final Div scheduleList = WorkforceListCard.collection();
    private final VerticalLayout detail = new VerticalLayout();
    private List<ScheduleDto> scheduleItems = new ArrayList<>();
    private ScheduleDto selectedSchedule;

    @Autowired
    public ScheduleView(ScheduleFeignService service, SiteFeignService sites,
                        RuleSetFeignService ruleSets, EmployeeFeignService employees) {
        this.service = service;
        this.sites = sites;
        this.ruleSets = ruleSets;
        this.employees = employees;
        setSizeFull();
        setPadding(false);
        setSpacing(false);
        addClassName("management-view");
        addClassName("administration-view");
        addClassName("paginated-view");
        Button create = new Button(I18n.t("schedule.view.create"), VaadinIcon.PLUS.create(),
                event -> createDialog().open());
        create.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
        Button refresh = new Button(I18n.t("schedule.view.refresh"), VaadinIcon.REFRESH.create(),
                event -> refresh());
        refresh.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        HorizontalLayout headerActions = new HorizontalLayout(create, refresh);
        headerActions.setAlignItems(HorizontalLayout.Alignment.CENTER);
        add(new PageHeader("schedule.view.title", "schedule.view.subtitle").withAction(headerActions));
        detail.setWidthFull();
        detail.setPadding(false);
        detail.setSpacing(false);
        VerticalLayout panel = new VerticalLayout(scheduleList, detail);
        panel.setPadding(false);
        panel.setSpacing(false);
        panel.setWidthFull();
        panel.addClassName("admin-panel");
        add(panel);
        refresh();
    }

    private void refresh() {
        try {
            ResponseEntity<List<ScheduleDto>> response = service.list();
            scheduleItems = response == null || response.getBody() == null
                    ? new ArrayList<>() : new ArrayList<>(response.getBody());
            Object selectedId = selectedSchedule == null ? null : selectedSchedule.id();
            selectedSchedule = selectedId == null ? null : scheduleItems.stream()
                    .filter(value -> Objects.equals(value.id(), selectedId)).findFirst().orElse(null);
            renderScheduleList();
            if (selectedSchedule == null) {
                detail.removeAll();
                detail.add(WorkforceListCard.state(VaadinIcon.INFO_CIRCLE_O,
                        I18n.t("schedule.view.select.title"), I18n.t("schedule.view.select.description"), false));
            } else {
                showDetails(selectedSchedule);
            }
            getUI().ifPresent(ui -> ui.setPollInterval(scheduleItems.stream()
                    .anyMatch(value -> value.status() == ScheduleStatus.GENERATING) ? 5000 : -1));
        } catch (RuntimeException exception) {
            log.error("Failed to load Workforce schedules", exception);
            scheduleItems = new ArrayList<>();
            selectedSchedule = null;
            scheduleList.removeAll();
            scheduleList.add(errorState("schedule.view.load.error"));
            detail.removeAll();
        }
    }

    private void renderScheduleList() {
        scheduleList.removeAll();
        if (scheduleItems.isEmpty()) {
            scheduleList.add(WorkforceListCard.state(VaadinIcon.CALENDAR,
                    I18n.t("workforce.common.empty.title"), I18n.t("workforce.common.empty.description"), false));
            return;
        }
        for (ScheduleDto schedule : scheduleItems) {
            String title = StringUtils.hasText(schedule.code()) ? schedule.code() : I18n.t("schedule.view.untitled");
            WorkforceListCard card = new WorkforceListCard(title)
                    .addDetail(VaadinIcon.MAP_MARKER, I18n.t("schedule.field.site"), schedule.siteName())
                    .addDetail(VaadinIcon.CALENDAR, I18n.t("schedule.field.period"),
                            schedule.startDate() + " – " + schedule.endDate());
            if (schedule.status() != null) {
                card.addTag(WorkforceEnumTag.of(schedule.status(), "schedule.status"));
            }
            if (StringUtils.hasText(schedule.planJobStatus())) {
                card.addTag(WorkforceListCard.badge(schedule.planJobStatus(), WorkforceListCard.Tone.INFO));
            }
            boolean selected = selectedSchedule != null
                    && Objects.equals(selectedSchedule.id(), schedule.id());
            if (selected) {
                card.addClassName("workforce-list-card--selected");
            }
            scheduleList.add(WorkforceListCard.selectButton(card, () -> showDetails(schedule), selected));
        }
    }

    private Div errorState(String key) {
        Div state = WorkforceListCard.state(VaadinIcon.WARNING, I18n.t(key),
                I18n.t("workforce.common.error.retry"), true);
        Button retry = new Button(I18n.t("workforce.common.retry"), VaadinIcon.REFRESH.create(),
                event -> refresh());
        retry.addThemeVariants(ButtonVariant.LUMO_TERTIARY);
        state.add(retry);
        return state;
    }

    @Override
    protected void onAttach(AttachEvent event) {
        super.onAttach(event);
        event.getUI().addPollListener(poll -> refreshRunningJobs());
        event.getUI().setPollInterval(scheduleItems.stream()
                .anyMatch(value -> value.status() == ScheduleStatus.GENERATING) ? 5000 : -1);
    }

    private void refreshRunningJobs() {
        List<ScheduleDto> running = scheduleItems.stream()
                .filter(value -> value.status() == ScheduleStatus.GENERATING).toList();
        if (running.isEmpty()) {
            return;
        }
        try {
            running.forEach(value -> service.refreshJob(value.id()));
            refresh();
        } catch (RuntimeException exception) {
            log.warn("Failed to refresh a running Workforce planning job; the next poll will retry", exception);
        }
    }

    private ScheduleCreateDialog createDialog() {
        return new ScheduleCreateDialog(service, sites, ruleSets, this::refresh);
    }

    private void showDetails(ScheduleDto schedule) {
        selectedSchedule = schedule;
        renderScheduleList();
        detail.removeAll();
        HorizontalLayout actions = new HorizontalLayout();
        if (schedule.status() == ScheduleStatus.DRAFT) {
            actions.add(new Button(I18n.t("schedule.action.options"), VaadinIcon.SLIDERS.create(),
                            event -> optionsDialog(schedule).open()),
                    new Button(I18n.t("schedule.action.preflight"), VaadinIcon.CLIPBOARD_CHECK.create(),
                            event -> perform(() -> service.preflight(schedule.id()))),
                    new Button(I18n.t("schedule.action.generate"), VaadinIcon.PLAY.create(),
                            event -> perform(() -> service.generate(schedule.id()))));
        } else if (schedule.status() == ScheduleStatus.GENERATED) {
            // A finished Plan Core job must be imported before there is anything to validate.
            Button validate = new Button(I18n.t("schedule.action.validate"), VaadinIcon.CHECK.create(),
                    event -> perform(() -> service.validate(schedule.id())));
            if (schedule.assignments().isEmpty()) {
                validate.setEnabled(false);
                validate.setTooltipText(I18n.t("schedule.action.validate.importFirst"));
            }
            actions.add(validate,
                    new Button(I18n.t("schedule.action.reoptimize"), VaadinIcon.REFRESH.create(),
                            event -> reoptimizationDialog(schedule).open()),
                    new Button(I18n.t("schedule.action.scenario"), VaadinIcon.COPY.create(),
                            event -> scenarioDialog(schedule).open()));
        } else if (schedule.status() == ScheduleStatus.VALIDATED) {
            actions.add(new Button(I18n.t("schedule.action.publish"), VaadinIcon.PAPERPLANE.create(),
                    event -> publicationDialog(schedule).open()),
                    new Button(I18n.t("schedule.action.reoptimize"), VaadinIcon.REFRESH.create(),
                            event -> reoptimizationDialog(schedule).open()),
                    new Button(I18n.t("schedule.action.scenario"), VaadinIcon.COPY.create(),
                            event -> scenarioDialog(schedule).open()));
        } else if (schedule.status() == ScheduleStatus.PUBLISHED) {
            actions.add(new Button(I18n.t("schedule.action.publicationHistory"), VaadinIcon.CLOCK.create(),
                            event -> publicationHistoryDialog(schedule).open()),
                    new Button(I18n.t("schedule.action.scenario"), VaadinIcon.COPY.create(),
                            event -> scenarioDialog(schedule).open()),
                    new Button(I18n.t("schedule.action.reopen"), VaadinIcon.EDIT.create(),
                            event -> perform(() -> service.reopenForRevision(schedule.id()))));
        }
        if (schedule.status() == ScheduleStatus.GENERATED || schedule.status() == ScheduleStatus.VALIDATED) {
            Button reset = new Button(I18n.t("schedule.action.resetToDraft"), VaadinIcon.ROTATE_LEFT.create(),
                    event -> confirmResetToDraft(schedule));
            reset.addThemeVariants(ButtonVariant.LUMO_ERROR, ButtonVariant.LUMO_TERTIARY);
            actions.add(reset);
        }
        if (!schedule.assignments().isEmpty()) {
            actions.add(new Button(I18n.t("schedule.action.audit"), VaadinIcon.LIST.create(),
                    event -> assignmentAuditDialog(schedule).open()));
        }
        if (schedule.status() == ScheduleStatus.GENERATING) {
            actions.add(new Button(I18n.t("schedule.action.refreshJob"), VaadinIcon.REFRESH.create(),
                            event -> perform(() -> service.refreshJob(schedule.id()))),
                    new Button(I18n.t("schedule.action.stop"), VaadinIcon.STOP.create(),
                            event -> perform(() -> service.stop(schedule.id()))));
            if ("CREATED".equals(schedule.planJobStatus()) || "ACCEPTED".equals(schedule.planJobStatus())) {
                actions.add(new Button(I18n.t("schedule.action.cancel"), VaadinIcon.CLOSE.create(),
                        event -> perform(() -> service.cancel(schedule.id()))));
            }
        }
        if (schedule.planJobId() != null
                && Set.of("INFEASIBLE", "FAILED", "UNKNOWN")
                .contains(Objects.toString(schedule.planJobStatus(), "").toUpperCase(Locale.ROOT))) {
            actions.add(new Button(I18n.t("schedule.action.explain"), VaadinIcon.QUESTION_CIRCLE.create(),
                    event -> explanationDialog(schedule).open()));
        }
        if (schedule.planJobId() != null && !schedule.scenarioJobIds().isEmpty()) {
            actions.add(new Button(I18n.t("schedule.action.compareScenario"), VaadinIcon.EXCHANGE.create(),
                    event -> compareScenariosDialog(schedule).open()));
        }
        actions.add(new Button(I18n.t("schedule.action.report"), VaadinIcon.FILE_TEXT_O.create(),
                event -> reportDialog(schedule).open()));
        if (schedule.planJobId() != null && "SUCCEEDED".equals(schedule.planJobStatus())) {
            Button importButton = new Button(I18n.t("schedule.action.import"), VaadinIcon.DOWNLOAD.create(),
                    event -> perform(() -> service.importResult(schedule.id())));
            if (schedule.assignments().isEmpty()) {
                importButton.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            }
            actions.add(importButton);
        }
        if (!schedule.assignments().isEmpty()) {
            actions.add(exportCsvLink(schedule));
        }
        detail.add(actions);
        if (schedule.status() == ScheduleStatus.GENERATED || schedule.status() == ScheduleStatus.VALIDATED
                || schedule.status() == ScheduleStatus.PUBLISHED) {
            addMetrics(schedule);
        }
        if (!schedule.findings().isEmpty()) {
            detail.add(new H3(I18n.t("schedule.section.findings")));
            Grid<ScheduleFindingDto> findingGrid = new Grid<>(ScheduleFindingDto.class, false);
            findingGrid.addComponentColumn(value -> {
                        Span badge = new Span(I18n.t("schedule.finding.severity."
                                + value.severity().name().toLowerCase(Locale.ROOT)));
                        badge.getElement().getThemeList().add(value.severity() == ScheduleFindingSeverity.BLOCKING
                                ? "badge error" : "badge warning");
                        return badge;
                    })
                    .setHeader(I18n.t("schedule.finding.severity")).setAutoWidth(true).setFlexGrow(0)
                    .setComparator(value -> value.severity());
            findingGrid.addColumn(ScheduleFindingDto::code).setHeader(I18n.t("schedule.finding.code"))
                    .setAutoWidth(true).setFlexGrow(0).setResizable(true);
            // The message may be cut by the column width: the full text is always available as a tooltip.
            findingGrid.addColumn(ScheduleFindingDto::message).setHeader(I18n.t("schedule.finding.message"))
                    .setTooltipGenerator(ScheduleFindingDto::message).setFlexGrow(4).setResizable(true)
                    .setWidth("26rem");
            findingGrid.addColumn(value -> findingObjectTypeLabel(value.objectType()))
                    .setHeader(I18n.t("schedule.finding.objectType"))
                    .setTooltipGenerator(value -> findingObjectTypeLabel(value.objectType()))
                    .setAutoWidth(true).setFlexGrow(0).setResizable(true);
            findingGrid.addColumn(value -> Objects.toString(value.objectLabel(), value.objectId()))
                    .setHeader(I18n.t("schedule.finding.objectId"))
                    .setTooltipGenerator(value -> Objects.toString(value.objectLabel(), value.objectId()))
                    .setFlexGrow(2).setResizable(true).setWidth("16rem");
            findingGrid.setItems(schedule.findings().stream()
                    .sorted(Comparator.comparing(ScheduleFindingDto::severity)
                            .thenComparing(ScheduleFindingDto::code, Comparator.nullsLast(String::compareTo)))
                    .toList());
            if (schedule.findings().size() <= 10) {
                findingGrid.setAllRowsVisible(true);
            } else {
                findingGrid.setHeight("24rem");
            }
            detail.add(findingGrid);
            long blockingCount = schedule.findings().stream()
                    .filter(value -> value.severity() == ScheduleFindingSeverity.BLOCKING).count();
            detail.add(new Span(I18n.t("schedule.finding.summary", String.valueOf(blockingCount))));
        }
        if (!schedule.assignments().isEmpty()) {
            detail.add(new H3(I18n.t("schedule.section.gantt")));
            detail.add(new ScheduleGanttChart(schedule,
                    () -> {
                        ResponseEntity<UserPreferenceDto> response = service.myGanttPreferences();
                        return response == null || response.getBody() == null ? null : response.getBody().value();
                    },
                    value -> service.saveMyGanttPreferences(new UserPreferenceDto(value))));
            if (schedule.assignments().stream().anyMatch(value -> value.machineId() != null)) {
                detail.add(new H3(I18n.t("schedule.section.machineGrid")));
                detail.add(machineScheduleGrid(schedule));
            }
            detail.add(new H3(I18n.t("schedule.section.grid")));
            detail.add(employeeDayGrid(schedule));
            if (schedule.assignments().stream().anyMatch(value -> value.positionId() != null)) {
                detail.add(new H3(I18n.t("schedule.section.positionGrid")));
                detail.add(positionDayGrid(schedule));
            }
            detail.add(assignmentGrid(schedule));
        }
    }

    /** Localised name of the kind of object a finding refers to; unknown kinds are shown as received. */
    private String findingObjectTypeLabel(String objectType) {
        if (objectType == null || objectType.isBlank()) {
            return "";
        }
        return switch (objectType) {
            case "Schedule", "ScheduleAssignment", "Employee", "EmployeeContract", "Machine",
                 "MachineShiftRequirement", "CoverageRequirement", "PlanningInput" ->
                    I18n.t("schedule.finding.objectType." + objectType.toLowerCase(Locale.ROOT));
            default -> objectType;
        };
    }

    private Component employeeDayGrid(ScheduleDto schedule) {
        Map<Long, EmployeeScheduleRow> grouped = new LinkedHashMap<>();
        for (ScheduleAssignmentDto assignment : schedule.assignments()) {
            grouped.computeIfAbsent(assignment.employeeId(), ignored -> new EmployeeScheduleRow(assignment))
                    .add(assignment);
        }
        Grid<EmployeeScheduleRow> grid = new Grid<>(EmployeeScheduleRow.class, false);
        grid.addColumn(EmployeeScheduleRow::label).setHeader(I18n.t("schedule.grid.employee")).setFrozen(true);
        for (LocalDate day = schedule.startDate(); !day.isAfter(schedule.endDate()); day = day.plusDays(1)) {
            LocalDate columnDate = day;
            grid.addColumn(row -> row.text(columnDate)).setHeader(day.toString()).setAutoWidth(true);
        }
        grid.addColumn(EmployeeScheduleRow::totalHours)
                .setHeader(I18n.t("schedule.grid.totalHours")).setAutoWidth(true).setFrozenToEnd(true);
        grid.setItems(grouped.values());
        return grid;
    }

    private Component machineScheduleGrid(ScheduleDto schedule) {
        Map<MachineShiftKey, MachineScheduleRow> grouped = new LinkedHashMap<>();
        schedule.assignments().stream()
                .filter(value -> value.machineId() != null)
                .sorted(Comparator.comparing(ScheduleAssignmentDto::workDate)
                        .thenComparing(ScheduleAssignmentDto::shiftName,
                                Comparator.nullsFirst(String::compareTo))
                        .thenComparing(ScheduleAssignmentDto::machineName,
                                Comparator.nullsFirst(String::compareTo))
                        .thenComparing(ScheduleAssignmentDto::startAt))
                .forEach(assignment -> grouped.computeIfAbsent(new MachineShiftKey(
                                assignment.workDate(), assignment.shiftTemplateId(), assignment.machineId()),
                        ignored -> new MachineScheduleRow(assignment)).add(assignment));

        Grid<MachineScheduleRow> grid = new Grid<>(MachineScheduleRow.class, false);
        grid.addColumn(MachineScheduleRow::date).setHeader(I18n.t("schedule.assignment.date")).setAutoWidth(true);
        grid.addColumn(MachineScheduleRow::shift).setHeader(I18n.t("schedule.assignment.shift")).setAutoWidth(true);
        grid.addColumn(MachineScheduleRow::machine).setHeader(I18n.t("schedule.assignment.machine")).setAutoWidth(true);
        grid.addColumn(MachineScheduleRow::teams).setHeader(I18n.t("schedule.assignment.team")).setAutoWidth(true);
        grid.addColumn(MachineScheduleRow::operators)
                .setHeader(I18n.t("schedule.machineGrid.operators")).setAutoWidth(true);
        grid.addColumn(MachineScheduleRow::timeRange)
                .setHeader(I18n.t("schedule.assignment.time")).setAutoWidth(true);
        grid.setItems(grouped.values());
        return grid;
    }

    private Anchor exportCsvLink(ScheduleDto schedule) {
        String fileName = "workforce-" + schedule.code().replaceAll("[^A-Za-z0-9._-]", "_") + ".csv";
        String csv = buildCsv(schedule);
        StreamResource resource = new StreamResource(fileName,
                () -> new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
        Anchor link = new Anchor(resource, "");
        link.add(new Button(I18n.t("schedule.export.csv"), VaadinIcon.DOWNLOAD.create()));
        link.getElement().setAttribute("download", true);
        return link;
    }

    private String buildCsv(ScheduleDto schedule) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        appendCsvRow(csv, I18n.t("schedule.export.employeeCode"), I18n.t("schedule.grid.employee"),
                I18n.t("schedule.grid.position"), I18n.t("schedule.assignment.shift"),
                I18n.t("schedule.assignment.machine"), I18n.t("schedule.assignment.team"),
                I18n.t("schedule.assignment.date"), I18n.t("schedule.assignment.time"),
                I18n.t("schedule.export.paidMinutes"), I18n.t("schedule.assignment.lock"),
                I18n.t("schedule.export.origin"));
        schedule.assignments().stream()
                .sorted(Comparator.comparing(ScheduleAssignmentDto::workDate)
                        .thenComparing(ScheduleAssignmentDto::startAt))
                .forEach(assignment -> appendCsvRow(csv, assignment.employeeCode(),
                        assignment.firstName() + " " + assignment.lastName(), assignment.positionName(),
                        assignment.shiftName(), assignment.machineName(), assignment.teamName(),
                        assignment.workDate(), assignment.startAt() + " – "
                                + assignment.endAt(), assignment.paidMinutes(), assignment.locked(),
                        assignmentOriginLabel(assignment.origin())));

        appendCsvRow(csv);
        appendCsvRow(csv, I18n.t("schedule.export.metric"), I18n.t("schedule.export.value"));
        appendCsvRow(csv, I18n.t("schedule.export.assignmentCount"), schedule.assignments().size());
        appendCsvRow(csv, I18n.t("schedule.export.employeeCount"),
                schedule.assignments().stream().map(ScheduleAssignmentDto::employeeId).distinct().count());
        int totalPaidMinutes = schedule.assignments().stream().mapToInt(ScheduleAssignmentDto::paidMinutes).sum();
        appendCsvRow(csv, I18n.t("schedule.export.plannedHours"), String.format(Locale.ROOT, "%.2f",
                totalPaidMinutes / 60.0));
        return csv.toString();
    }

    private String assignmentOriginLabel(ScheduleAssignmentOrigin origin) {
        return origin == null ? "" : I18n.t("schedule.assignment.origin."
                + origin.name().toLowerCase(Locale.ROOT));
    }

    private void appendCsvRow(StringBuilder csv, Object... values) {
        for (int index = 0; index < values.length; index++) {
            if (index > 0) {
                csv.append(',');
            }
            String value = Objects.toString(values[index], "");
            String formulaCheck = value.stripLeading();
            if (!formulaCheck.isEmpty() && "=+-@".indexOf(formulaCheck.charAt(0)) >= 0) {
                value = "'" + value;
            }
            csv.append('"').append(value.replace("\"", "\"\"")).append('"');
        }
        csv.append("\r\n");
    }

    private Component positionDayGrid(ScheduleDto schedule) {
        Map<Long, PositionScheduleRow> grouped = new LinkedHashMap<>();
        for (ScheduleAssignmentDto assignment : schedule.assignments()) {
            if (assignment.positionId() == null) {
                continue;
            }
            grouped.computeIfAbsent(assignment.positionId(), ignored -> new PositionScheduleRow(assignment))
                    .add(assignment);
        }
        Grid<PositionScheduleRow> grid = new Grid<>(PositionScheduleRow.class, false);
        grid.addColumn(PositionScheduleRow::label).setHeader(I18n.t("schedule.grid.position")).setFrozen(true);
        for (LocalDate day = schedule.startDate(); !day.isAfter(schedule.endDate()); day = day.plusDays(1)) {
            LocalDate columnDate = day;
            grid.addColumn(row -> row.text(columnDate)).setHeader(day.toString()).setAutoWidth(true);
        }
        grid.setItems(grouped.values());
        return grid;
    }

    private Component assignmentGrid(ScheduleDto schedule) {
        Div list = WorkforceListCard.collection();
        if (schedule.assignments().isEmpty()) {
            list.add(WorkforceListCard.state(VaadinIcon.CALENDAR,
                    I18n.t("workforce.common.empty.title"), I18n.t("workforce.common.empty.description"), false));
            return list;
        }
        for (ScheduleAssignmentDto assignment : schedule.assignments()) {
            String employeeName = (Objects.toString(assignment.firstName(), "") + " "
                    + Objects.toString(assignment.lastName(), "")).trim();
            WorkforceListCard card = new WorkforceListCard(employeeName)
                    .addDetail(VaadinIcon.CALENDAR, I18n.t("schedule.assignment.date"),
                            String.valueOf(assignment.workDate()))
                    .addDetail(VaadinIcon.USER, I18n.t("schedule.grid.position"),
                            assignment.positionName())
                    .addDetail(VaadinIcon.CLOCK, I18n.t("schedule.assignment.shift"),
                            assignment.shiftName())
                    .addDetail(VaadinIcon.CLOCK, I18n.t("schedule.assignment.time"),
                            assignment.startAt() + " – " + assignment.endAt());
            if (assignment.machineName() != null) {
                card.addDetail(VaadinIcon.COG, I18n.t("schedule.assignment.machine"),
                        assignment.machineName());
            }
            if (assignment.teamName() != null) {
                card.addDetail(VaadinIcon.USERS, I18n.t("schedule.assignment.team"),
                        assignment.teamName());
            }
            boolean locked = assignment.locked();
            card.addTag(WorkforceListCard.badge(
                    I18n.t(locked ? "schedule.assignment.locked" : "schedule.assignment.unlocked"),
                    locked ? WorkforceListCard.Tone.WARNING : WorkforceListCard.Tone.NEUTRAL));
            boolean canLock = schedule.status() == ScheduleStatus.GENERATED
                    || schedule.status() == ScheduleStatus.VALIDATED;
            Button edit = WorkforceCardActions.icon(VaadinIcon.EDIT,
                    "workforce.card.action.edit.assignment.tooltip",
                    () -> new ScheduleAssignmentEditDialog(service, employees,
                            schedule, assignment, this::refresh).open());
            edit.setEnabled(canLock && !locked);
            Button swap = WorkforceCardActions.icon(VaadinIcon.EXCHANGE,
                    "workforce.card.action.swap.assignment.tooltip",
                    () -> new ScheduleAssignmentSwapDialog(service, schedule, assignment, this::refresh).open());
            swap.setEnabled(canLock && !locked && schedule.assignments().stream()
                    .anyMatch(value -> !Objects.equals(value.id(), assignment.id())
                            && !value.locked()));
            Button delete = WorkforceCardActions.danger(VaadinIcon.TRASH,
                    "workforce.card.action.delete.assignment.tooltip",
                    () -> confirmDeleteAssignment(schedule, assignment));
            delete.setEnabled(canLock && !locked);
            Button toggle = WorkforceCardActions.icon(locked ? VaadinIcon.UNLOCK : VaadinIcon.LOCK,
                    locked ? "workforce.card.action.unlock.assignment.tooltip"
                            : "workforce.card.action.lock.assignment.tooltip",
                    () -> perform(() -> service.updateAssignmentLock(schedule.id(), assignment.id(),
                            new ScheduleAssignmentLockRequest(!locked))));
            toggle.setEnabled(canLock);
            card.addActions(edit, swap, delete, toggle);
            list.add(card);
        }
        return list;
    }

    private void confirmDeleteAssignment(ScheduleDto schedule, ScheduleAssignmentDto assignment) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("schedule.assignment.delete.title"));
        dialog.setText(I18n.t("schedule.assignment.delete.confirm"));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("schedule.assignment.delete.cancel"));
        dialog.setConfirmText(I18n.t("schedule.assignment.delete.confirm.action"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> {
            try {
                service.deleteAssignment(schedule.id(), assignment.id());
                refresh();
                AppNotifications.success(I18n.t("schedule.assignment.delete.success"));
            } catch (RuntimeException exception) {
                log.error("Failed to delete Workforce schedule {} assignment {}",
                        schedule.id(), assignment.id(), exception);
                AppNotifications.error(I18n.t("schedule.assignment.delete.error", exception.getMessage()));
            }
        });
        dialog.open();
    }

    /** Asks for confirmation, then sends the schedule back to draft (all its assignments are deleted). */
    private void confirmResetToDraft(ScheduleDto schedule) {
        ConfirmDialog dialog = new ConfirmDialog();
        dialog.setHeader(I18n.t("schedule.reset.title"));
        dialog.setText(I18n.t("schedule.reset.confirm", String.valueOf(schedule.assignments().size())));
        dialog.setCancelable(true);
        dialog.setCancelText(I18n.t("schedule.assignment.delete.cancel"));
        dialog.setConfirmText(I18n.t("schedule.reset.action"));
        dialog.setConfirmButtonTheme("error primary");
        dialog.addConfirmListener(event -> perform(() -> service.resetToDraft(schedule.id())));
        dialog.open();
    }

    private ScheduleOptionsDialog optionsDialog(ScheduleDto schedule) {
        return new ScheduleOptionsDialog(service, schedule, this::refresh);
    }

    private Dialog publicationDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.publication.title"));
        TextArea comment = new TextArea(I18n.t("schedule.publication.comment"));
        comment.setMaxLength(1000);
        comment.setWidthFull();
        Button publish = new Button(I18n.t("schedule.action.publish"), event -> {
            try {
                service.publish(schedule.id(), new SchedulePublishRequest(comment.getValue()));
                dialog.close();
                refresh();
                AppNotifications.success(I18n.t("schedule.publication.success"));
            } catch (RuntimeException exception) {
                log.error("Failed to publish Workforce schedule {}", schedule.id(), exception);
                AppNotifications.error(I18n.t("schedule.publication.error", exception.getMessage()));
            }
        });
        dialog.add(comment);
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()), publish);
        return dialog;
    }

    private Dialog publicationHistoryDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.publication.history.title"));
        Grid<SchedulePublicationDto> grid = new Grid<>(SchedulePublicationDto.class, false);
        grid.addColumn(SchedulePublicationDto::version).setHeader(I18n.t("schedule.publication.version"));
        grid.addColumn(SchedulePublicationDto::publishedAt).setHeader(I18n.t("schedule.publication.date"));
        grid.addColumn(SchedulePublicationDto::comment).setHeader(I18n.t("schedule.publication.comment"));
        grid.addColumn(value -> I18n.t("schedule.publication.diff",
                String.valueOf(value.addedCount()), String.valueOf(value.removedCount()),
                String.valueOf(value.changedCount())))
                .setHeader(I18n.t("schedule.publication.changes"));
        try {
            ResponseEntity<List<SchedulePublicationDto>> response = service.publicationHistory(schedule.id());
            grid.setItems(response == null || response.getBody() == null ? List.of() : response.getBody());
        } catch (RuntimeException exception) {
            log.error("Failed to load publication history for schedule {}", schedule.id(), exception);
            AppNotifications.error(I18n.t("schedule.publication.history.error"));
        }
        grid.setWidth("70vw");
        grid.setHeight("24rem");
        dialog.add(grid);
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()));
        return dialog;
    }

    private Dialog assignmentAuditDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.audit.title"));
        Grid<ScheduleAssignmentAuditDto> grid = new Grid<>(ScheduleAssignmentAuditDto.class, false);
        grid.addColumn(ScheduleAssignmentAuditDto::changedAt).setHeader(I18n.t("schedule.audit.date"));
        grid.addColumn(ScheduleAssignmentAuditDto::action).setHeader(I18n.t("schedule.audit.action"));
        grid.addColumn(ScheduleAssignmentAuditDto::assignmentId).setHeader(I18n.t("schedule.audit.assignment"));
        grid.addColumn(ScheduleAssignmentAuditDto::beforeState).setHeader(I18n.t("schedule.audit.before"));
        grid.addColumn(ScheduleAssignmentAuditDto::afterState).setHeader(I18n.t("schedule.audit.after"));
        try {
            ResponseEntity<List<ScheduleAssignmentAuditDto>> response = service.assignmentAudit(schedule.id());
            grid.setItems(response == null || response.getBody() == null ? List.of() : response.getBody());
        } catch (RuntimeException exception) {
            log.error("Failed to load assignment audit for schedule {}", schedule.id(), exception);
            AppNotifications.error(I18n.t("schedule.audit.error"));
        }
        grid.setWidth("80vw");
        grid.setHeight("24rem");
        dialog.add(grid);
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()));
        return dialog;
    }

    private Dialog reoptimizationDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.reoptimization.title"));
        DatePicker start = new DatePicker(I18n.t("schedule.reoptimization.start"));
        DatePicker end = new DatePicker(I18n.t("schedule.reoptimization.end"));
        start.setValue(schedule.startDate());
        end.setValue(schedule.endDate());
        Button submit = new Button(I18n.t("schedule.action.reoptimize"), event -> {
            try {
                service.reoptimize(schedule.id(), new ScheduleReoptimizationRequest(
                        start.getValue(), end.getValue(), null));
                dialog.close();
                refresh();
                AppNotifications.success(I18n.t("schedule.reoptimization.success"));
            } catch (RuntimeException exception) {
                log.error("Failed to reoptimize Workforce schedule {}", schedule.id(), exception);
                AppNotifications.error(I18n.t("schedule.reoptimization.error", exception.getMessage()));
            }
        });
        dialog.add(new HorizontalLayout(start, end));
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()), submit);
        return dialog;
    }

    private Dialog scenarioDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.scenario.title"));
        TextField name = new TextField(I18n.t("schedule.scenario.name"));
        name.setMaxLength(100);
        TextField seed = new TextField(I18n.t("schedule.scenario.seed"));
        IntegerField preferenceWeight = scenarioWeightField("schedule.scenario.preferenceWeight");
        IntegerField loadBalanceWeight = scenarioWeightField("schedule.scenario.loadBalanceWeight");
        IntegerField planStabilityWeight = scenarioWeightField("schedule.scenario.stabilityWeight");
        IntegerField overtimeWeight = scenarioWeightField("schedule.scenario.overtimeWeight");
        CheckboxGroup<WorkforceRuleType> relaxedRules = new CheckboxGroup<>();
        relaxedRules.setLabel(I18n.t("schedule.scenario.relaxedRules"));
        relaxedRules.setItems(WorkforceRuleType.H05_MIN_REST_HOURS,
                WorkforceRuleType.H06_MAX_DAILY_HOURS, WorkforceRuleType.H06_MAX_WEEKLY_HOURS,
                WorkforceRuleType.H07_MAX_CONSECUTIVE_DAYS, WorkforceRuleType.H09_MIN_CONTRACT_HOURS,
                WorkforceRuleType.H09_MAX_CONTRACT_HOURS);
        relaxedRules.setItemLabelGenerator(value -> I18n.t(
                "schedule.scenario.rule." + value.name().toLowerCase(Locale.ROOT)));
        IntegerField relaxationPenalty = scenarioWeightField("schedule.scenario.relaxationPenalty");
        relaxationPenalty.setValue(1000);
        Button create = new Button(I18n.t("schedule.action.scenario"), event -> {
            try {
                Long seedValue = seed.getValue() == null || seed.getValue().isBlank()
                        ? null : Long.valueOf(seed.getValue().trim());
                ResponseEntity<ScheduleScenarioDto> response =
                        service.createScenario(schedule.id(), new ScheduleScenarioRequest(name.getValue(),
                                schedule.maxTimeSeconds(), seedValue, preferenceWeight.getValue(),
                                loadBalanceWeight.getValue(), planStabilityWeight.getValue(),
                                relaxedRules.getValue().stream().toList(), relaxationPenalty.getValue(),
                                overtimeWeight.getValue()));
                if (response == null || response.getBody() == null) {
                    throw new IllegalStateException("Plan Core returned no scenario job.");
                }
                dialog.close();
                AppNotifications.success(I18n.t("schedule.scenario.created", String.valueOf(response.getBody().jobId())));
            } catch (RuntimeException exception) {
                log.error("Failed to create a Workforce scenario for schedule {}", schedule.id(), exception);
                AppNotifications.error(I18n.t("schedule.scenario.error", exception.getMessage()));
            }
        });
        dialog.setWidth("36rem");
        dialog.add(name, seed, preferenceWeight, loadBalanceWeight, planStabilityWeight, overtimeWeight,
                relaxedRules, relaxationPenalty);
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()), create);
        return dialog;
    }

    private IntegerField scenarioWeightField(String labelKey) {
        IntegerField field = new IntegerField(I18n.t(labelKey));
        field.setMin(0);
        field.setMax(100_000);
        field.setStepButtonsVisible(true);
        field.setHelperText(I18n.t("schedule.scenario.weight.optional"));
        return field;
    }

    private Dialog explanationDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.explanation.title"));
        try {
            ResponseEntity<ScheduleExplanationDto> response = service.explainJob(schedule.id());
            if (response == null || response.getBody() == null) {
                throw new IllegalStateException("No planning explanation was returned.");
            }
            ScheduleExplanationDto explanation = response.getBody();
            dialog.add(new Span(explanation.summary()));
            Grid<ScheduleExplanationDto.Item> grid = new Grid<>(ScheduleExplanationDto.Item.class, false);
            grid.addColumn(ScheduleExplanationDto.Item::kind).setHeader(I18n.t("schedule.explanation.kind"));
            grid.addColumn(ScheduleExplanationDto.Item::code).setHeader(I18n.t("schedule.explanation.code"));
            grid.addColumn(ScheduleExplanationDto.Item::message).setHeader(I18n.t("schedule.explanation.message"));
            grid.addColumn(ScheduleExplanationDto.Item::suggestedAction)
                    .setHeader(I18n.t("schedule.explanation.suggestion"));
            grid.setItems(explanation.items());
            grid.setWidth("80vw");
            grid.setHeight("24rem");
            dialog.add(grid);
        } catch (RuntimeException exception) {
            log.error("Failed to load infeasibility explanation for Workforce schedule {}", schedule.id(), exception);
            dialog.add(new Span(I18n.t("schedule.explanation.error")));
        }
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()));
        return dialog;
    }

    private Dialog compareScenariosDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.compare.title"));
        List<ScenarioJobOption> options = new ArrayList<>();
        options.add(new ScenarioJobOption(schedule.planJobId(),
                I18n.t("schedule.compare.baseline", String.valueOf(schedule.planJobId()))));
        schedule.scenarioJobIds().stream().filter(value -> !Objects.equals(value, schedule.planJobId()))
                .sorted().forEach(id -> options.add(new ScenarioJobOption(id,
                        I18n.t("schedule.compare.scenario", String.valueOf(id)))));
        ComboBox<ScenarioJobOption> left = new ComboBox<>(I18n.t("schedule.compare.left"));
        ComboBox<ScenarioJobOption> right = new ComboBox<>(I18n.t("schedule.compare.right"));
        left.setItems(options);
        right.setItems(options);
        left.setItemLabelGenerator(ScenarioJobOption::label);
        right.setItemLabelGenerator(ScenarioJobOption::label);
        left.setValue(options.get(0));
        right.setValue(options.get(1));
        VerticalLayout results = new VerticalLayout();
        Button compare = new Button(I18n.t("schedule.compare.run"), event -> {
            if (left.getValue() == null || right.getValue() == null
                    || Objects.equals(left.getValue().jobId(), right.getValue().jobId())) {
                AppNotifications.warning(I18n.t("schedule.compare.selectDifferent"));
                return;
            }
            try {
                ResponseEntity<ScenarioComparison> response = service.compareScenarios(schedule.id(),
                        left.getValue().jobId(), right.getValue().jobId());
                if (response == null || response.getBody() == null) {
                    throw new IllegalStateException("No scenario comparison was returned.");
                }
                ScenarioComparison comparison = response.getBody();
                results.removeAll();
                results.add(new Span(I18n.t("schedule.compare.added",
                                String.valueOf(comparison.added().size()))),
                        new Span(I18n.t("schedule.compare.removed",
                                String.valueOf(comparison.removed().size()))),
                        new Span(I18n.t("schedule.compare.moved",
                                String.valueOf(comparison.moved().size()))),
                        new Span(I18n.t("schedule.compare.unplanned",
                                String.valueOf(comparison.unplannedTaskDelta()))),
                        new Span(I18n.t("schedule.compare.violations",
                                String.valueOf(comparison.constraintViolationDelta()))));
                Grid<ScenarioComparison.TierDelta> tiers = new Grid<>(ScenarioComparison.TierDelta.class, false);
                tiers.addColumn(ScenarioComparison.TierDelta::tier).setHeader(I18n.t("schedule.compare.tier"));
                tiers.addColumn(ScenarioComparison.TierDelta::leftValue)
                        .setHeader(I18n.t("schedule.compare.leftValue"));
                tiers.addColumn(ScenarioComparison.TierDelta::rightValue)
                        .setHeader(I18n.t("schedule.compare.rightValue"));
                tiers.addColumn(ScenarioComparison.TierDelta::delta)
                        .setHeader(I18n.t("schedule.compare.delta"));
                tiers.setItems(comparison.tierDeltas());
                results.add(tiers);
            } catch (RuntimeException exception) {
                log.error("Failed to compare Workforce scenarios for schedule {}", schedule.id(), exception);
                AppNotifications.error(I18n.t("schedule.compare.error"));
            }
        });
        dialog.add(new HorizontalLayout(left, right), results);
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()), compare);
        return dialog;
    }

    private Dialog reportDialog(ScheduleDto schedule) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.report.title"));
        try {
            ResponseEntity<ScheduleMetricsDto> metricsResponse = service.metrics(schedule.id());
            ResponseEntity<List<ScheduleQualificationAlertDto>> alertsResponse =
                    service.qualificationAlerts(schedule.id());
            if (metricsResponse == null || metricsResponse.getBody() == null
                    || alertsResponse == null || alertsResponse.getBody() == null) {
                throw new IllegalStateException("The schedule report is incomplete.");
            }
            ScheduleMetricsDto metrics = metricsResponse.getBody();
            List<ScheduleQualificationAlertDto> alerts = alertsResponse.getBody();
            Grid<ReportMetric> metricGrid = new Grid<>(ReportMetric.class, false);
            metricGrid.addColumn(ReportMetric::name).setHeader(I18n.t("schedule.export.metric"));
            metricGrid.addColumn(ReportMetric::value).setHeader(I18n.t("schedule.export.value"));
            metricGrid.setItems(reportMetrics(metrics));
            Grid<ScheduleQualificationAlertDto> alertGrid =
                    new Grid<>(ScheduleQualificationAlertDto.class, false);
            alertGrid.addColumn(ScheduleQualificationAlertDto::employeeName)
                    .setHeader(I18n.t("schedule.report.employee"));
            alertGrid.addColumn(ScheduleQualificationAlertDto::qualificationName)
                    .setHeader(I18n.t("schedule.report.qualification"));
            alertGrid.addColumn(ScheduleQualificationAlertDto::expiresOn)
                    .setHeader(I18n.t("schedule.report.expires"));
            alertGrid.addColumn(value -> I18n.t("schedule.report.status."
                            + value.status().toLowerCase(Locale.ROOT)))
                    .setHeader(I18n.t("schedule.report.status"));
            alertGrid.addColumn(ScheduleQualificationAlertDto::daysUntilExpiry)
                    .setHeader(I18n.t("schedule.report.daysRemaining"));
            alertGrid.setItems(alerts);
            alertGrid.setHeight("18rem");
            String filename = "workforce-report-" + schedule.code().replaceAll("[^A-Za-z0-9._-]", "_") + ".csv";
            StreamResource resource = new StreamResource(filename, () -> new ByteArrayInputStream(
                    buildReportCsv(schedule, metrics, alerts).getBytes(StandardCharsets.UTF_8)));
            Anchor export = new Anchor(resource, I18n.t("schedule.report.export"));
            export.getElement().setAttribute("download", true);
            dialog.add(new H3(I18n.t("schedule.report.metrics")), metricGrid,
                    new H3(I18n.t("schedule.report.qualificationAlerts")), alertGrid, export);
            if (alerts.isEmpty()) {
                dialog.add(new Span(I18n.t("schedule.report.noQualificationAlerts")));
            }
        } catch (RuntimeException exception) {
            log.error("Failed to build Workforce report for schedule {}", schedule.id(), exception);
            dialog.add(new Span(I18n.t("schedule.report.error")));
        }
        dialog.setWidth("80vw");
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()));
        return dialog;
    }

    private List<ReportMetric> reportMetrics(ScheduleMetricsDto metrics) {
        return List.of(
                new ReportMetric(I18n.t("schedule.metrics.coverage",
                        String.format(Locale.ROOT, "%.1f", metrics.coveragePercent())),
                        metrics.filledCoverageSlots() + " / " + metrics.requiredCoverageSlots()),
                new ReportMetric(I18n.t("schedule.metrics.machineCoverage",
                        String.format(Locale.ROOT, "%.1f", metrics.machineCoveragePercent())),
                        metrics.filledMachineOperatorSlots() + " / " + metrics.requiredMachineOperatorSlots()),
                new ReportMetric(I18n.t("schedule.metrics.plannedHours",
                        String.format(Locale.ROOT, "%.2f", metrics.plannedHours())),
                        String.format(Locale.ROOT, "%.2f", metrics.plannedHours())),
                new ReportMetric(I18n.t("schedule.metrics.employeeCount",
                        String.valueOf(metrics.employeeCount())), String.valueOf(metrics.employeeCount())),
                new ReportMetric(I18n.t("schedule.metrics.overtime",
                        String.format(Locale.ROOT, "%.2f", metrics.contractOvertimeHours())),
                        String.format(Locale.ROOT, "%.2f", metrics.contractOvertimeHours())),
                new ReportMetric(I18n.t("schedule.metrics.cost",
                        String.format(Locale.ROOT, "%.2f", metrics.estimatedCost())),
                        String.format(Locale.ROOT, "%.2f", metrics.estimatedCost())),
                new ReportMetric(I18n.t("schedule.metrics.nightShifts",
                        String.valueOf(metrics.nightShifts())), String.valueOf(metrics.nightShifts())),
                new ReportMetric(I18n.t("schedule.metrics.weekendShifts",
                        String.valueOf(metrics.weekendShifts())), String.valueOf(metrics.weekendShifts())),
                new ReportMetric(I18n.t("schedule.report.weeklyHoursDeviation"),
                        String.format(Locale.ROOT, "%.2f", metrics.weeklyHoursStandardDeviation())),
                new ReportMetric(I18n.t("schedule.report.blockingFindings"),
                        String.valueOf(metrics.blockingFindings())));
    }

    private String buildReportCsv(ScheduleDto schedule, ScheduleMetricsDto metrics,
                                  List<ScheduleQualificationAlertDto> alerts) {
        StringBuilder csv = new StringBuilder(buildCsv(schedule));
        appendCsvRow(csv);
        appendCsvRow(csv, I18n.t("schedule.report.metrics"));
        for (ReportMetric metric : reportMetrics(metrics)) {
            appendCsvRow(csv, metric.name(), metric.value());
        }
        appendCsvRow(csv);
        appendCsvRow(csv, I18n.t("schedule.report.employee"),
                I18n.t("schedule.report.qualification"), I18n.t("schedule.report.expires"),
                I18n.t("schedule.report.status"), I18n.t("schedule.report.daysRemaining"));
        for (ScheduleQualificationAlertDto alert : alerts) {
            appendCsvRow(csv, alert.employeeName(), alert.qualificationName(), alert.expiresOn(),
                    I18n.t("schedule.report.status." + alert.status().toLowerCase(Locale.ROOT)),
                    alert.daysUntilExpiry());
        }
        return csv.toString();
    }

    private void addMetrics(ScheduleDto schedule) {
        try {
            ResponseEntity<ScheduleMetricsDto> response = service.metrics(schedule.id());
            if (response == null || response.getBody() == null) {
                throw new IllegalStateException("No schedule metrics were returned.");
            }
            ScheduleMetricsDto metrics = response.getBody();
            HorizontalLayout row = new HorizontalLayout(
                    new Span(I18n.t("schedule.metrics.coverage", String.format(Locale.ROOT,
                            "%.1f", metrics.coveragePercent()))),
                    new Span(I18n.t("schedule.metrics.machineCoverage", String.format(Locale.ROOT,
                            "%.1f", metrics.machineCoveragePercent()))),
                    new Span(I18n.t("schedule.metrics.machineCoverageSlots",
                            String.valueOf(metrics.filledMachineOperatorSlots()),
                            String.valueOf(metrics.requiredMachineOperatorSlots()))),
                    new Span(I18n.t("schedule.metrics.plannedHours", String.format(Locale.ROOT,
                            "%.2f", metrics.plannedHours()))),
                    new Span(I18n.t("schedule.metrics.overtime", String.format(Locale.ROOT,
                            "%.2f", metrics.contractOvertimeHours()))),
                    new Span(I18n.t("schedule.metrics.employeeCount", String.valueOf(metrics.employeeCount()))),
                    new Span(I18n.t("schedule.metrics.nightShifts", String.valueOf(metrics.nightShifts()))),
                    new Span(I18n.t("schedule.metrics.weekendShifts", String.valueOf(metrics.weekendShifts()))),
                    new Span(I18n.t("schedule.metrics.cost", String.format(Locale.ROOT,
                            "%.2f", metrics.estimatedCost()))));
            detail.add(row);
        } catch (RuntimeException exception) {
            log.error("Failed to calculate metrics for Workforce schedule {}", schedule.id(), exception);
            AppNotifications.error(I18n.t("schedule.metrics.error"));
        }
    }

    private void perform(java.util.function.Supplier<ResponseEntity<ScheduleDto>> action) {
        try {
            action.get();
            refresh();
            AppNotifications.success(I18n.t("schedule.action.success"));
        } catch (RuntimeException exception) {
            log.error("Workforce schedule action failed", exception);
            AppNotifications.error(I18n.t("schedule.action.failed"));
        }
    }

    public String getPageTitle() {
        return I18n.t("schedule.view.title");
    }

    private record ReportMetric(String name, String value) {
    }

    private record ScenarioJobOption(Long jobId, String label) {
    }

    private static final class EmployeeScheduleRow {
        private final Long employeeId;
        private final String label;
        private final Map<LocalDate, List<ScheduleAssignmentDto>> days = new HashMap<>();

        private EmployeeScheduleRow(ScheduleAssignmentDto assignment) {
            employeeId = assignment.employeeId();
            label = assignment.firstName() + " " + assignment.lastName();
        }

        private String label() {
            return label;
        }

        private void add(ScheduleAssignmentDto assignment) {
            days.computeIfAbsent(assignment.workDate(), ignored -> new ArrayList<>()).add(assignment);
        }

        private String text(LocalDate date) {
            return days.getOrDefault(date, List.of()).stream()
                    .sorted(Comparator.comparing(ScheduleAssignmentDto::startAt))
                    .map(value -> value.shiftName() + " · "
                            + Objects.toString(value.positionName(), value.machineName()))
                    .collect(Collectors.joining("\n"));
        }

        private String totalHours() {
            int minutes = days.values().stream().flatMap(List::stream)
                    .mapToInt(ScheduleAssignmentDto::paidMinutes).sum();
            return String.format(Locale.ROOT, "%.2f", minutes / 60.0);
        }
    }

    private record MachineShiftKey(LocalDate workDate, Long shiftTemplateId, Long machineId) {
    }

    private static final class MachineScheduleRow {
        private final LocalDate workDate;
        private final String shiftName;
        private final String machineName;
        private final List<ScheduleAssignmentDto> assignments = new ArrayList<>();

        private MachineScheduleRow(ScheduleAssignmentDto assignment) {
            workDate = assignment.workDate();
            shiftName = assignment.shiftName();
            machineName = assignment.machineName();
        }

        private void add(ScheduleAssignmentDto assignment) {
            assignments.add(assignment);
        }

        private String date() {
            return String.valueOf(workDate);
        }

        private String shift() {
            return Objects.toString(shiftName, "");
        }

        private String machine() {
            return Objects.toString(machineName, "");
        }

        private String teams() {
            return assignments.stream().map(ScheduleAssignmentDto::teamName)
                    .filter(Objects::nonNull).distinct().collect(Collectors.joining(", "));
        }

        private String operators() {
            return assignments.stream().map(value -> (Objects.toString(value.firstName(), "") + " "
                            + Objects.toString(value.lastName(), "")).trim())
                    .filter(value -> !value.isBlank()).distinct().collect(Collectors.joining(", "))
                    + " (" + assignments.stream().map(ScheduleAssignmentDto::employeeId).distinct().count() + ")";
        }

        private String timeRange() {
            ScheduleAssignmentDto first = assignments.stream()
                    .min(Comparator.comparing(ScheduleAssignmentDto::startAt)).orElseThrow();
            ScheduleAssignmentDto last = assignments.stream()
                    .max(Comparator.comparing(ScheduleAssignmentDto::endAt)).orElseThrow();
            return first.startAt() + " – " + last.endAt();
        }
    }

    private static final class PositionScheduleRow {
        private final String label;
        private final Map<LocalDate, List<ScheduleAssignmentDto>> days = new HashMap<>();

        private PositionScheduleRow(ScheduleAssignmentDto assignment) {
            label = assignment.positionName();
        }

        private String label() {
            return label;
        }

        private void add(ScheduleAssignmentDto assignment) {
            days.computeIfAbsent(assignment.workDate(), ignored -> new ArrayList<>()).add(assignment);
        }

        private String text(LocalDate date) {
            return days.getOrDefault(date, List.of()).stream()
                    .sorted(Comparator.comparing(ScheduleAssignmentDto::startAt))
                    .map(value -> value.firstName() + " " + value.lastName() + " · " + value.shiftName())
                    .collect(Collectors.joining("\n"));
        }
    }
}
