package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Div;
import eu.isygoit.ui.common.component.GridPager;
import com.vaadin.flow.component.html.Span;
import eu.isygoit.dto.data.ScheduleProductionEmployeeDto;
import eu.isygoit.i18n.I18n;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

final class ScheduleProductionEmployeeGrid extends Div {

    private final List<ScheduleProductionEmployeeDto> employees;
    private final Grid<ScheduleProductionEmployeeDto> grid = new Grid<>(ScheduleProductionEmployeeDto.class, false);
    private final GridPager<ScheduleProductionEmployeeDto> pager = SchedulePaging.pager(grid);
    private ScheduleProductionFilterState.Filters filters =
            new ScheduleProductionFilterState.Filters(null, null, null, null, null);

    ScheduleProductionEmployeeGrid(List<ScheduleProductionEmployeeDto> employees,
                                   ScheduleProductionFilterState filterState) {
        this.employees = employees == null ? List.of() : List.copyOf(employees);
        addClassName("schedule-production-employees");
        grid.addColumn(value -> Objects.toString(value.employeeCode(), value.employeeName()))
                .setHeader(I18n.t("schedule.analytics.employee"));
        grid.addColumn(ScheduleProductionEmployeeDto::lineName)
                .setHeader(I18n.t("schedule.analytics.lines"));
        grid.addColumn(ScheduleProductionEmployeeDto::projectName)
                .setHeader(I18n.t("schedule.analytics.project"));
        grid.addComponentColumn(value -> {
            if (!value.transferred()) {
                return new Span();
            }
            Span badge = new Span(I18n.t("schedule.analytics.employee.transferred"));
            badge.addClassName("schedule-production-employees__transferred");
            badge.getElement().setAttribute("title", I18n.t("schedule.analytics.employee.transferred.tooltip") + ": "
                    + Objects.toString(value.transferFromProject(), "—") + " → "
                    + Objects.toString(value.transferToProject(), "—"));
            return badge;
        }).setHeader(I18n.t("schedule.analytics.employee.transferred"));
        grid.addColumn(ScheduleProductionEmployeeDto::machineName)
                .setHeader(I18n.t("schedule.analytics.machine"));
        grid.addColumn(ScheduleProductionEmployeeDto::workDate)
                .setHeader(I18n.t("schedule.analytics.date"));
        grid.addColumn(ScheduleProductionEmployeeDto::shiftName)
                .setHeader(I18n.t("schedule.analytics.shift"));
        grid.addColumn(ScheduleProductionEmployeeDto::assignmentCount)
                .setHeader(I18n.t("schedule.analytics.employee.assignments"));
        grid.addColumn(value -> String.format(Locale.ROOT, "%.1f", value.plannedHours()))
                .setHeader(I18n.t("schedule.analytics.employee.hours"));
        grid.addColumn(value -> String.format(Locale.ROOT, "%.1f", value.overtimeHours()))
                .setHeader(I18n.t("schedule.analytics.employee.overtime"));
        grid.addColumn(value -> String.format(Locale.ROOT, "%.2f", value.estimatedCost()))
                .setHeader(I18n.t("schedule.analytics.employee.cost"));
        add(grid);
        filters = filterState.get();
        filterState.addListener(value -> {
            filters = value;
            refresh();
        });
        refresh();
    }

    private void refresh() {
        List<ScheduleProductionEmployeeDto> filtered = employees.stream()
                .filter(employee -> filters.projectId() == null || filters.projectId().equals(employee.projectId()))
                .filter(employee -> filters.lineId() == null || filters.lineId().equals(employee.lineId()))
                .filter(employee -> filters.machineId() == null || filters.machineId().equals(employee.machineId()))
                .filter(employee -> filters.includes(employee.workDate()))
                .toList();
        if (filtered.isEmpty()) {
            removeAll();
            add(new Span(I18n.t("schedule.analytics.noEmployees")));
        } else if (grid.getParent().isEmpty()) {
            add(grid);
        }
        if (!filtered.isEmpty()) {
            pager.setItems(filtered);
        }
    }
}
