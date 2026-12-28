package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.grid.Grid;
import eu.isygoit.dto.data.ScheduleProductionGlobalDto;
import eu.isygoit.dto.data.ScheduleProductionLineDto;
import eu.isygoit.dto.data.ScheduleProductionMachineSlotDto;
import eu.isygoit.dto.data.ScheduleProductionRunDto;
import eu.isygoit.dto.data.ScheduleLineSlotExplanationDto;
import eu.isygoit.i18n.I18n;
import eu.isygoit.plan.feign.workforce.ScheduleFeignService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;

import java.util.stream.Stream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Slf4j
final class ScheduleProductionGanttChart extends Div {

    private record Shift(Long id, String name) {
    }

    private record RowKey(Long lineId, Long projectId, String lineName, String projectName,
                          List<Long> machineIds, List<Long> allowedShiftIds) {
    }

    private final ScheduleProductionGlobalDto data;
    private final Long scheduleId;
    private final ScheduleFeignService schedules;
    private final List<ScheduleProductionMachineSlotDto> machineSlots;
    private final LocalDate scheduleStart;
    private final LocalDate scheduleEnd;
    private ScheduleProductionFilterState.Filters filters =
            new ScheduleProductionFilterState.Filters(null, null, null, null, null);
    private Long focusedLineId;

    ScheduleProductionGanttChart(ScheduleProductionGlobalDto data, Long scheduleId, ScheduleFeignService schedules,
                                 List<ScheduleProductionMachineSlotDto> machineSlots,
                                 LocalDate scheduleStart, LocalDate scheduleEnd,
                                 ScheduleProductionFilterState filterState) {
        this.data = data;
        this.scheduleId = scheduleId;
        this.schedules = schedules;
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
        Map<Long, Shift> shiftsById = new LinkedHashMap<>();
        data.shifts().stream().filter(shift -> shift.shiftTemplateId() != null)
                .forEach(shift -> shiftsById.put(shift.shiftTemplateId(),
                        new Shift(shift.shiftTemplateId(), Objects.toString(shift.shiftName(),
                                I18n.t("schedule.analytics.unknownShift")))));
        data.runs().stream()
                .filter(run -> inRange(run.workDate()))
                .filter(run -> run.shiftTemplateId() != null)
                .forEach(run -> shiftsById.putIfAbsent(run.shiftTemplateId(),
                        new Shift(run.shiftTemplateId(), Objects.toString(run.shiftName(),
                                I18n.t("schedule.analytics.unknownShift")))));
        // The service returns the shifts by start time: keep that order.
        List<Shift> availableShifts = List.copyOf(shiftsById.values());
        final List<Shift> shifts = availableShifts.isEmpty()
                ? List.of(new Shift(null, I18n.t("schedule.analytics.unknownShift"))) : availableShifts;
        int slotCount = days.size() * shifts.size();
        Div chart = new Div();
        chart.addClassName("schedule-production-gantt__chart");
        chart.getStyle().set("min-width", Math.max(720, 220 + slotCount * 52) + "px");
        addLegend(chart);
        addAxis(chart, days, shifts);

        Map<RowKey, List<ScheduleProductionRunDto>> rows = new LinkedHashMap<>();
        data.lines().stream()
                .filter(this::matches)
                .filter(line -> focusedLineId == null || focusedLineId.equals(line.lineId()))
                .sorted(Comparator.comparing(ScheduleProductionLineDto::projectName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(ScheduleProductionLineDto::lineId,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .forEach(line -> {
                    List<ScheduleProductionRunDto> lineRuns = data.runs().stream()
                            .filter(run -> Objects.equals(run.lineId(), line.lineId()))
                            .filter(this::matches).filter(run -> inRange(run.workDate())).toList();
                    List<Long> machineIds = line.machineIds().isEmpty()
                            ? lineRuns.stream().flatMap(run -> run.machineIds().stream()).distinct().toList()
                            : line.machineIds();
                    RowKey key = new RowKey(line.lineId(), line.projectId(), line.lineName(), line.projectName(),
                            machineIds, line.allowedShiftIds());
                    rows.put(key, new ArrayList<>(lineRuns));
                });
        data.runs().stream()
                .filter(run -> run.lineId() != null && inRange(run.workDate()))
                .filter(this::matches)
                .filter(run -> focusedLineId == null || focusedLineId.equals(run.lineId()))
                .filter(run -> rows.keySet().stream().noneMatch(key -> Objects.equals(key.lineId(), run.lineId())))
                .sorted(Comparator.comparing(ScheduleProductionRunDto::projectName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(ScheduleProductionRunDto::lineName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                        .thenComparing(ScheduleProductionRunDto::workDate)
                        .thenComparing(ScheduleProductionRunDto::shiftName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .forEach(run -> {
                            RowKey key = new RowKey(run.lineId(), run.projectId(), run.lineName(), run.projectName(),
                                    run.machineIds(), List.of());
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
        Locale locale = UI.getCurrent() == null ? Locale.getDefault() : UI.getCurrent().getLocale();
        DateTimeFormatter dayFormat = DateTimeFormatter.ofPattern("EEE dd/MM", locale);
        for (LocalDate day : days) {
            Span label = new Span(day.format(dayFormat));
            label.getStyle().set("grid-column", "span " + shifts.size());
            label.addClassName("schedule-production-gantt__date");
            dateAxis.add(label);
        }
        chart.add(axisRow(dateAxis));

        Div shiftAxis = new Div();
        shiftAxis.addClassName("schedule-production-gantt__axis");
        shiftAxis.getStyle().set("grid-template-columns", "repeat(" + (days.size() * shifts.size())
                + ", minmax(3rem, 1fr))");
        days.forEach(day -> shifts.forEach(shift -> {
            // The column is too narrow for the full name: abbreviation in the cell, full name on hover.
            Span label = new Span(abbreviate(shift.name()));
            label.getElement().setProperty("title", shift.name());
            label.addClassName("schedule-production-gantt__shift");
            shiftAxis.add(label);
        }));
        chart.add(axisRow(shiftAxis));
    }

    /** "Après-midi" gives "AM", "Matin" gives "Mat"; names of four characters or less are kept. */
    private static String abbreviate(String name) {
        String value = name.trim();
        String[] words = value.split("[\\s_-]+");
        if (words.length > 1) {
            StringBuilder initials = new StringBuilder();
            for (String word : words) {
                if (!word.isEmpty()) {
                    initials.appendCodePoint(Character.toUpperCase(word.codePointAt(0)));
                }
            }
            return initials.toString();
        }
        return value.length() <= 4 ? value : value.substring(0, 3);
    }

    /** Same two columns as a line row, so that the axis cells sit above the track cells. */
    private static Div axisRow(Div axis) {
        Div row = new Div(new Span(), axis);
        row.addClassNames("schedule-production-gantt__row", "schedule-production-gantt__row--axis");
        return row;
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
        List<Long> rowMachineIds = key.machineIds();
        for (LocalDate day : days) {
            for (int shiftIndex = 0; shiftIndex < shifts.size(); shiftIndex++) {
                Shift shift = shifts.get(shiftIndex);
                boolean allowedShift = key.allowedShiftIds().isEmpty()
                        || key.allowedShiftIds().contains(shift.id());
                boolean occupied = data.runs().stream().anyMatch(run ->
                        Objects.equals(run.lineId(), key.lineId())
                                && Objects.equals(run.workDate(), day)
                                && Objects.equals(run.shiftTemplateId(), shift.id()));
                if (!occupied && allowedShift && shift.id() != null) {
                    Button explain = new Button("?");
                    explain.setAriaLabel(I18n.t("schedule.production.explanation.button"));
                    explain.addThemeVariants(ButtonVariant.LUMO_TERTIARY, ButtonVariant.LUMO_SMALL);
                    explain.addClassName("schedule-production-gantt__explain");
                    explain.setWidthFull();
                    explain.setTooltipText(I18n.t("schedule.production.explanation.tooltip"));
                    explain.getStyle().set("grid-column",
                            String.valueOf(days.indexOf(day) * shifts.size() + shiftIndex + 1))
                            .set("grid-row", "1");
                    explain.addClickListener(event -> showSlotExplanation(key.lineId(), day, shift));
                    track.add(explain);
                }
                List<ScheduleProductionMachineSlotDto> candidateSlots = machineSlots.stream()
                        .filter(slot -> rowMachineIds.contains(slot.machineId()))
                        .filter(slot -> day.equals(slot.workDate())
                                && Objects.equals(shift.id(), slot.shiftTemplateId())).toList();
                boolean unavailable = allowedShift && !rowMachineIds.isEmpty()
                        && rowMachineIds.stream().allMatch(machineId -> candidateSlots.stream()
                        .filter(slot -> Objects.equals(machineId, slot.machineId()))
                        .anyMatch(slot -> "BREAKDOWN".equals(slot.status())
                                || "MAINTENANCE".equals(slot.status())));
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
            block.getStyle().set("background-color", ProjectColors.phase(run.projectId(), run.lineId(),
                    projectLineIds(run.projectId())));
            block.getStyle().set("opacity", run.blocked() ? "0.55" : "1");
            block.setTooltipText(tooltip(run));
            track.add(block);
        }
        row.add(track);
        chart.add(row);
    }

    private void showSlotExplanation(Long lineId, LocalDate workDate, Shift shift) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(I18n.t("schedule.production.explanation.title"));
        try {
            ResponseEntity<ScheduleLineSlotExplanationDto> response = schedules.explainLineSlot(
                    scheduleId, lineId, workDate, shift.id());
            if (response == null || response.getBody() == null) {
                throw new IllegalStateException("No production-slot explanation was returned.");
            }
            ScheduleLineSlotExplanationDto explanation = response.getBody();
            dialog.add(new Span(explanationText(explanation.summary())));
            if (explanation.verification() != null) {
                Span verification = new Span(I18n.t("schedule.production.explanation.verification."
                        + explanation.verification()));
                verification.addClassName("schedule-production-explanation__verification");
                dialog.add(verification);
            }
            if (explanation.causes().isEmpty()) {
                dialog.add(new Span(I18n.t("schedule.production.explanation.noCauses")));
            } else {
                Grid<ScheduleLineSlotExplanationDto.Cause> causes =
                        new Grid<>(ScheduleLineSlotExplanationDto.Cause.class, false);
                causes.addColumn(ScheduleLineSlotExplanationDto.Cause::code)
                        .setHeader(I18n.t("schedule.production.explanation.code"));
                causes.addColumn(cause -> explanationText(cause.message()))
                        .setHeader(I18n.t("schedule.production.explanation.message"));
                causes.addColumn(ScheduleLineSlotExplanationDto.Cause::objectLabel)
                        .setHeader(I18n.t("schedule.production.explanation.object"));
                causes.addColumn(cause -> explanationText(cause.suggestedAction()))
                        .setHeader(I18n.t("schedule.production.explanation.action"));
                SchedulePaging.paginate(causes, explanation.causes());
                causes.addClassNames("schedule-grid", "schedule-grid--dialog");
                causes.addThemeVariants(com.vaadin.flow.component.grid.GridVariant.LUMO_WRAP_CELL_CONTENT);
                dialog.add(causes);
            }
        } catch (RuntimeException exception) {
            log.error("Failed to load explanation for schedule {} line {} on {} shift {}",
                    scheduleId, lineId, workDate, shift.id(), exception);
            dialog.add(new Span(I18n.t("schedule.production.explanation.error")));
        }
        dialog.getFooter().add(new Button(I18n.t("schedule.assignment.delete.cancel"), event -> dialog.close()));
        dialog.open();
    }

    private boolean matches(ScheduleProductionRunDto run) {
        return (filters.projectId() == null || filters.projectId().equals(run.projectId()))
                && (filters.lineId() == null || filters.lineId().equals(run.lineId()))
                && (filters.machineId() == null || run.machineIds().contains(filters.machineId()))
                && filters.includes(run.workDate());
    }

    private boolean matches(ScheduleProductionLineDto line) {
        return (filters.projectId() == null || filters.projectId().equals(line.projectId()))
                && (filters.lineId() == null || filters.lineId().equals(line.lineId()))
                && (filters.machineId() == null || line.machineIds().contains(filters.machineId())
                || data.runs().stream().anyMatch(run -> Objects.equals(run.lineId(), line.lineId())
                && run.machineIds().contains(filters.machineId())));
    }

    private static String explanationText(String value) {
        if (value == null || !value.startsWith("@")) {
            return value;
        }
        // "@key" or "@key|arg0|arg1..."
        String[] parts = value.substring(1).split("\\|", -1);
        return parts.length == 1 ? I18n.t(parts[0])
                : I18n.t(parts[0], (Object[]) java.util.Arrays.copyOfRange(parts, 1, parts.length));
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

    private List<Long> projectLineIds(Long projectId) {
        return Stream.concat(
                        data.lines().stream().filter(line -> Objects.equals(line.projectId(), projectId))
                                .map(ScheduleProductionLineDto::lineId),
                        data.runs().stream().filter(run -> Objects.equals(run.projectId(), projectId))
                                .map(ScheduleProductionRunDto::lineId))
                .toList();
    }

    private void addLegend(Div chart) {
        Div legend = new Div();
        legend.addClassName("schedule-production-gantt__legend");
        data.projects().stream()
                .filter(project -> filters.projectId() == null || filters.projectId().equals(project.projectId()))
                .forEach(project -> {
                    Span swatch = new Span();
                    swatch.addClassName("schedule-production-gantt__swatch");
                    swatch.getStyle().set("background", ProjectColors.gradient(project.projectId()));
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
