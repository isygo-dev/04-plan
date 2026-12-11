package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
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
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.*;
import eu.isygoit.ui.plan.workforce.layout.WorkforceMainLayout;
import jakarta.annotation.security.PermitAll;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;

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
    private final Grid<ScheduleDto> scheduleGrid = new Grid<>(ScheduleDto.class, false);
    private final VerticalLayout detail = new VerticalLayout();
    private List<ScheduleDto> scheduleItems = new ArrayList<>();

    @Autowired
    public ScheduleView(ScheduleFeignService service, SiteFeignService sites,
                        RuleSetFeignService ruleSets, EmployeeFeignService employees) {
        this.service = service;
        this.sites = sites;
        this.ruleSets = ruleSets;
        this.employees = employees;
        setSizeFull();
        add(new HorizontalLayout(new H3(I18n.t("schedule.view.title")),
                new Button(I18n.t("schedule.view.create"), VaadinIcon.PLUS.create(), event -> createDialog().open()),
                new Button(I18n.t("schedule.view.refresh"), VaadinIcon.REFRESH.create(), event -> refresh())));
        configureGrid();
        detail.setWidthFull();
        add(scheduleGrid, detail);
        refresh();
    }

    private void configureGrid() {
        scheduleGrid.addColumn(ScheduleDto::code).setHeader(I18n.t("schedule.field.code")).setAutoWidth(true);
        scheduleGrid.addColumn(ScheduleDto::siteName).setHeader(I18n.t("schedule.field.site")).setAutoWidth(true);
        scheduleGrid.addColumn(value -> value.startDate() + " – " + value.endDate())
                .setHeader(I18n.t("schedule.field.period")).setAutoWidth(true);
        scheduleGrid.addColumn(value -> I18n.t("schedule.status." + value.status().name().toLowerCase(Locale.ROOT)))
                .setHeader(I18n.t("schedule.field.status")).setAutoWidth(true);
        scheduleGrid.addColumn(value -> value.planJobStatus() == null ? "" : value.planJobStatus())
                .setHeader(I18n.t("schedule.field.job")).setAutoWidth(true);
        scheduleGrid.setSelectionMode(Grid.SelectionMode.SINGLE);
        scheduleGrid.addSelectionListener(event -> event.getFirstSelectedItem().ifPresent(this::showDetails));
    }

    private void refresh() {
        try {
            ResponseEntity<List<ScheduleDto>> response = service.list();
            scheduleItems = response == null || response.getBody() == null
                    ? new ArrayList<>() : new ArrayList<>(response.getBody());
            scheduleGrid.setItems(scheduleItems);
            detail.removeAll();
            getUI().ifPresent(ui -> ui.setPollInterval(scheduleItems.stream()
                    .anyMatch(value -> value.status() == ScheduleStatus.GENERATING) ? 5000 : -1));
        } catch (RuntimeException exception) {
            log.error("Failed to load Workforce schedules", exception);
            Notification.show(I18n.t("schedule.view.load.error"));
        }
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
            actions.add(new Button(I18n.t("schedule.action.validate"), VaadinIcon.CHECK.create(),
                    event -> perform(() -> service.validate(schedule.id()))));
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
        if (schedule.planJobId() != null && "SUCCEEDED".equals(schedule.planJobStatus())) {
            actions.add(new Button(I18n.t("schedule.action.import"), VaadinIcon.DOWNLOAD.create(),
                    event -> perform(() -> service.importResult(schedule.id()))));
        }
        if (!schedule.assignments().isEmpty()) {
            actions.add(exportCsvLink(schedule));
        }
        detail.add(actions);
        if (!schedule.findings().isEmpty()) {
            detail.add(new H3(I18n.t("schedule.section.findings")));
            Grid<ScheduleFindingDto> findingGrid = new Grid<>(ScheduleFindingDto.class, false);
            findingGrid.addColumn(ScheduleFindingDto::code).setHeader(I18n.t("schedule.finding.code"));
            findingGrid.addColumn(value -> I18n.t("schedule.finding.severity."
                            + value.severity().name().toLowerCase(Locale.ROOT)))
                    .setHeader(I18n.t("schedule.finding.severity"));
            findingGrid.addColumn(ScheduleFindingDto::message).setHeader(I18n.t("schedule.finding.message"));
            findingGrid.setItems(schedule.findings());
            detail.add(findingGrid);
            long blockingCount = schedule.findings().stream()
                    .filter(value -> value.severity() == ScheduleFindingSeverity.BLOCKING).count();
            detail.add(new Span(I18n.t("schedule.finding.summary", String.valueOf(blockingCount))));
        }
        if (!schedule.assignments().isEmpty()) {
            detail.add(new H3(I18n.t("schedule.section.grid")));
            detail.add(employeeDayGrid(schedule));
            detail.add(new H3(I18n.t("schedule.section.positionGrid")));
            detail.add(positionDayGrid(schedule));
            detail.add(assignmentGrid(schedule));
        }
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
                I18n.t("schedule.assignment.date"), I18n.t("schedule.assignment.time"),
                I18n.t("schedule.export.paidMinutes"), I18n.t("schedule.assignment.lock"),
                I18n.t("schedule.export.origin"));
        schedule.assignments().stream()
                .sorted(Comparator.comparing(ScheduleAssignmentDto::workDate)
                        .thenComparing(ScheduleAssignmentDto::startAt))
                .forEach(assignment -> appendCsvRow(csv, assignment.employeeCode(),
                        assignment.firstName() + " " + assignment.lastName(), assignment.positionName(),
                        assignment.shiftName(), assignment.workDate(), assignment.startAt() + " – "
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
        Grid<ScheduleAssignmentDto> grid = new Grid<>(ScheduleAssignmentDto.class, false);
        grid.addColumn(value -> value.firstName() + " " + value.lastName())
                .setHeader(I18n.t("schedule.grid.employee")).setAutoWidth(true);
        grid.addColumn(ScheduleAssignmentDto::workDate)
                .setHeader(I18n.t("schedule.assignment.date")).setAutoWidth(true);
        grid.addColumn(ScheduleAssignmentDto::positionName)
                .setHeader(I18n.t("schedule.grid.position")).setAutoWidth(true);
        grid.addColumn(ScheduleAssignmentDto::shiftName)
                .setHeader(I18n.t("schedule.assignment.shift")).setAutoWidth(true);
        grid.addColumn(value -> value.startAt() + " – " + value.endAt())
                .setHeader(I18n.t("schedule.assignment.time")).setAutoWidth(true);
        grid.addComponentColumn(assignment -> {
            boolean canLock = schedule.status() == ScheduleStatus.GENERATED
                    || schedule.status() == ScheduleStatus.VALIDATED;
            boolean locked = assignment.locked();
            Button edit = new Button(I18n.t("schedule.assignment.edit"),
                    VaadinIcon.EDIT.create(),
                    event -> new ScheduleAssignmentEditDialog(service, employees,
                            schedule, assignment, this::refresh).open());
            edit.setEnabled(canLock && !locked);
            Button swap = new Button(I18n.t("schedule.assignment.swap"), VaadinIcon.EXCHANGE.create(),
                    event -> new ScheduleAssignmentSwapDialog(service, schedule, assignment, this::refresh).open());
            swap.setEnabled(canLock && !locked && schedule.assignments().stream()
                    .anyMatch(value -> !Objects.equals(value.id(), assignment.id())
                            && !value.locked()));
            Button delete = new Button(I18n.t("schedule.assignment.delete"), VaadinIcon.TRASH.create(),
                    event -> confirmDeleteAssignment(schedule, assignment));
            delete.setEnabled(canLock && !locked);
            Button toggle = new Button(I18n.t(locked
                    ? "schedule.assignment.unlock" : "schedule.assignment.lock"),
                    locked ? VaadinIcon.UNLOCK.create() : VaadinIcon.LOCK.create(),
                    event -> perform(() -> service.updateAssignmentLock(schedule.id(), assignment.id(),
                            new ScheduleAssignmentLockRequest(!locked))));
            toggle.setEnabled(canLock);
            return new HorizontalLayout(edit, swap, delete, toggle);
        }).setHeader("").setAutoWidth(true);
        grid.setItems(schedule.assignments());
        return grid;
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
                Notification.show(I18n.t("schedule.assignment.delete.success"));
            } catch (RuntimeException exception) {
                log.error("Failed to delete Workforce schedule {} assignment {}",
                        schedule.id(), assignment.id(), exception);
                Notification.show(I18n.t("schedule.assignment.delete.error", exception.getMessage()));
            }
        });
        dialog.open();
    }

    private ScheduleOptionsDialog optionsDialog(ScheduleDto schedule) {
        return new ScheduleOptionsDialog(service, schedule, this::refresh);
    }

    private void perform(java.util.function.Supplier<ResponseEntity<ScheduleDto>> action) {
        try {
            action.get();
            refresh();
        } catch (RuntimeException exception) {
            log.error("Workforce schedule action failed", exception);
            Notification.show(I18n.t("schedule.action.failed"));
        }
    }

    public String getPageTitle() {
        return I18n.t("schedule.view.title");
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
                    .map(value -> value.shiftName() + " · " + value.positionName())
                    .collect(Collectors.joining("\n"));
        }

        private String totalHours() {
            int minutes = days.values().stream().flatMap(List::stream)
                    .mapToInt(ScheduleAssignmentDto::paidMinutes).sum();
            return String.format(Locale.ROOT, "%.2f", minutes / 60.0);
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
