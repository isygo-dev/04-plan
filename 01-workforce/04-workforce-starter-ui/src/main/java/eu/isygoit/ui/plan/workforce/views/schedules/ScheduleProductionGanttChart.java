package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import eu.isygoit.dto.data.ScheduleProductionGlobalDto;
import eu.isygoit.dto.data.ScheduleProductionMachineSlotDto;
import eu.isygoit.dto.data.ScheduleProductionRunDto;
import eu.isygoit.i18n.I18n;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class ScheduleProductionGanttChart extends Div {

    private record Shift(Long id, String name) {
    }

    private record RowKey(Long lineId, Long projectId, String lineName, String projectName) {
    }

    private final ScheduleProductionGlobalDto data;
    private final List<ScheduleProductionMachineSlotDto> machineSlots;
    private final LocalDate scheduleStart;
    private final LocalDate scheduleEnd;
    private ScheduleProductionFilterState.Filters filters =
            new ScheduleProductionFilterState.Filters(null, null, null, null, null);
    private Long focusedLineId;

    ScheduleProductionGanttChart(ScheduleProductionGlobalDto data,
                                 List<ScheduleProductionMachineSlotDto> machineSlots,
                                 LocalDate scheduleStart, LocalDate scheduleEnd,
                                 ScheduleProductionFilterState filterState) {
        this.data = data;
        this.machineSlots = machineSlots == null ? List.of() : List.copyOf(machineSlots);
        this.scheduleStart = scheduleStart;
        this.scheduleEnd = scheduleEnd;
        addClassName("schedule-production-gantt");
        filters = filterState.get();
        filterState.addListener(value -> {
            if (!Objects.equals(filters.lineId(), value.lineId())) {
                focusedLineId = null;
            }
            filters = value;
            render();
        });
        render();
    }

    void focusLine(Long lineId) {
        focusedLineId = lineId;
        render();
    }

    private void render() {
        removeAll();
        List<LocalDate> days = days();
        if (days.isEmpty()) {
            add(new Span(I18n.t("schedule.analytics.noRuns")));
            return;
        }
        List<Shift> availableShifts = data.runs().stream()
                .filter(run -> inRange(run.workDate()))
                .map(run -> new Shift(run.shiftTemplateId(), Objects.toString(run.shiftName(),
                        I18n.t("schedule.analytics.unknownShift"))))
                .distinct()
                .sorted(Comparator.comparing(Shift::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        final List<Shift> shifts = availableShifts.isEmpty()
                ? List.of(new Shift(null, I18n.t("schedule.analytics.unknownShift"))) : availableShifts;
        int slotCount = days.size() * shifts.size();
        Div chart = new Div();
        chart.addClassName("schedule-production-gantt__chart");
        chart.getStyle().set("min-width", Math.max(720, slotCount * 52) + "px");
        addLegend(chart);
        addAxis(chart, days, shifts);

        Map<RowKey, List<ScheduleProductionRunDto>> rows = new LinkedHashMap<>();
        data.runs().stream()
                .filter(run -> run.lineId() != null && inRange(run.workDate()))
                .filter(this::matches)
                .filter(run -> focusedLineId == null || focusedLineId.equals(run.lineId()))
                .sorted(Comparator.comparing(ScheduleProductionRunDto::projectName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(ScheduleProductionRunDto::lineName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(ScheduleProductionRunDto::workDate)
                        .thenComparing(ScheduleProductionRunDto::shiftName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .forEach(run -> {
                    RowKey key = new RowKey(run.lineId(), run.projectId(), run.lineName(), run.projectName());
                    rows.computeIfAbsent(key, ignored -> new ArrayList<>()).add(run);
                });
        if (rows.isEmpty()) {
            chart.add(new Span(I18n.t("schedule.analytics.noRuns")));
        } else {
            rows.forEach((key, runs) -> addRow(chart, key, runs, days, shifts));
        }
        add(chart);
    }

    private void addAxis(Div chart, List<LocalDate> days, List<Shift> shifts) {
        Div dateAxis = new Div();
        dateAxis.addClassName("schedule-production-gantt__axis");
        dateAxis.getStyle().set("grid-template-columns", "repeat(" + (days.size() * shifts.size())
                + ", minmax(3rem, 1fr))");
        for (LocalDate day : days) {
            Span label = new Span(day.toString());
            label.getStyle().set("grid-column", "span " + shifts.size());
            label.addClassName("schedule-production-gantt__date");
            dateAxis.add(label);
        }
        chart.add(dateAxis);

        Div shiftAxis = new Div();
        shiftAxis.addClassName("schedule-production-gantt__axis");
        shiftAxis.getStyle().set("grid-template-columns", "repeat(" + (days.size() * shifts.size())
                + ", minmax(3rem, 1fr))");
        days.forEach(day -> shifts.forEach(shift -> {
            Span label = new Span(shift.name());
            label.addClassName("schedule-production-gantt__shift");
            shiftAxis.add(label);
        }));
        chart.add(shiftAxis);
    }

    private void addRow(Div chart, RowKey key, List<ScheduleProductionRunDto> runs,
                       List<LocalDate> days, List<Shift> shifts) {
        Div row = new Div();
        row.addClassName("schedule-production-gantt__row");
        Span label = new Span(Objects.toString(key.lineName(), String.valueOf(key.lineId()))
                + " · " + Objects.toString(key.projectName(), I18n.t("schedule.analytics.unknownProject")));
        label.addClassName("schedule-production-gantt__row-label");
        row.add(label);
        Div track = new Div();
        track.addClassName("schedule-production-gantt__track");
        track.getStyle().set("grid-template-columns", "repeat(" + (days.size() * shifts.size())
                + ", minmax(3rem, 1fr))").set("--slots", String.valueOf(days.size() * shifts.size()));
        List<Long> rowMachineIds = runs.stream().flatMap(run -> run.machineIds().stream()).distinct().toList();
        for (LocalDate day : days) {
            for (int shiftIndex = 0; shiftIndex < shifts.size(); shiftIndex++) {
                Shift shift = shifts.get(shiftIndex);
                boolean unavailable = machineSlots.stream()
                        .filter(slot -> rowMachineIds.contains(slot.machineId()))
                        .anyMatch(slot -> day.equals(slot.workDate())
                                && Objects.equals(shift.id(), slot.shiftTemplateId())
                                && ("BREAKDOWN".equals(slot.status()) || "MAINTENANCE".equals(slot.status())));
                if (unavailable) {
                    Span outage = new Span(" ");
                    outage.addClassName("schedule-production-gantt__outage");
                    outage.getElement().setProperty("title", I18n.t("schedule.analytics.machine.unavailable"));
                    outage.getStyle().set("grid-column",
                            String.valueOf(days.indexOf(day) * shifts.size() + shiftIndex + 1))
                            .set("grid-row", "1");
                    track.add(outage);
                }
            }
        }
        for (ScheduleProductionRunDto run : runs) {
            int dayIndex = days.indexOf(run.workDate());
            int shiftIndex = shifts.indexOf(new Shift(run.shiftTemplateId(), Objects.toString(run.shiftName(),
                    I18n.t("schedule.analytics.unknownShift"))));
            if (dayIndex < 0 || shiftIndex < 0) {
                continue;
            }
            Button block = new Button((run.blocked() ? "⛔ " : "")
                    + Objects.toString(run.plannedQuantity(), "0"));
            block.addClassName("schedule-production-gantt__run");
            block.setWidthFull();
            block.getStyle().set("grid-column", String.valueOf(dayIndex * shifts.size() + shiftIndex + 1))
                    .set("grid-row", "1");
            block.getStyle().set("background-color", color(run.projectId()));
            block.getStyle().set("opacity", run.blocked() ? "0.55" : "1");
            block.setTooltipText(tooltip(run));
            track.add(block);
        }
        row.add(track);
        chart.add(row);
    }

    private boolean matches(ScheduleProductionRunDto run) {
        return (filters.projectId() == null || filters.projectId().equals(run.projectId()))
                && (filters.lineId() == null || filters.lineId().equals(run.lineId()))
                && (filters.machineId() == null || run.machineIds().contains(filters.machineId()))
                && filters.includes(run.workDate());
    }

    private boolean inRange(LocalDate date) {
        return date != null && (scheduleStart == null || !date.isBefore(scheduleStart))
                && (scheduleEnd == null || !date.isAfter(scheduleEnd))
                && filters.includes(date);
    }

    private List<LocalDate> days() {
        if (scheduleStart == null || scheduleEnd == null || scheduleEnd.isBefore(scheduleStart)) {
            return List.of();
        }
        List<LocalDate> values = new ArrayList<>();
        for (LocalDate day = scheduleStart; !day.isAfter(scheduleEnd); day = day.plusDays(1)) {
            if (filters.includes(day)) {
                values.add(day);
            }
        }
        return values;
    }

    private static String color(Long projectId) {
        int hue = Math.floorMod(Objects.hashCode(projectId), 360);
        return "hsl(" + hue + ", 60%, 42%)";
    }

    private void addLegend(Div chart) {
        Div legend = new Div();
        legend.addClassName("schedule-production-gantt__legend");
        data.projects().stream()
                .filter(project -> filters.projectId() == null || filters.projectId().equals(project.projectId()))
                .forEach(project -> {
                    Span swatch = new Span();
                    swatch.addClassName("schedule-production-gantt__swatch");
                    swatch.getStyle().set("background-color", color(project.projectId()));
                    Span label = new Span(Objects.toString(project.projectName(),
                            I18n.t("schedule.analytics.unknownProject")));
                    Div item = new Div(swatch, label);
                    item.addClassName("schedule-production-gantt__legend-item");
                    legend.add(item);
                });
        if (data.runs().stream().anyMatch(ScheduleProductionRunDto::blocked)) {
            legend.add(new Span("⛔ " + I18n.t("schedule.analytics.blockedRun")));
        }
        chart.add(legend);
    }

    private static String tooltip(ScheduleProductionRunDto run) {
        return Objects.toString(run.lineName(), "")
                + " · " + Objects.toString(run.projectName(), "")
                + " · " + Objects.toString(run.workDate(), "")
                + " · " + Objects.toString(run.shiftName(), "")
                + " · " + Objects.toString(run.plannedQuantity(), "0")
                + " · " + String.join(", ", run.machineNames())
                + " · " + String.join(", ", run.teamNames());
    }
}
