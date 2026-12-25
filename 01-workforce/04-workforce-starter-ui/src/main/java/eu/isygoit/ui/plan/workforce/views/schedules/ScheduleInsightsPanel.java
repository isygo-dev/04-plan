package eu.isygoit.ui.plan.workforce.views.schedules;

import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import eu.isygoit.dto.data.ScheduleAssignmentDto;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.ScheduleMetricsDto;
import eu.isygoit.enums.ScheduleAssignmentOrigin;
import eu.isygoit.enums.ScheduleFindingSeverity;
import eu.isygoit.i18n.I18n;
import eu.isygoit.ui.common.component.BarChart;
import eu.isygoit.ui.common.component.DonutChart;
import eu.isygoit.ui.common.component.GaugeChart;
import eu.isygoit.ui.common.component.HeatmapChart;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Visual summary of a planning result: coverage gauges, tags for the points to watch, findings and shift mix donuts, a
 * load heatmap (shift by day, or by week on long horizons) and the planned hours per employee. Read-only and computed
 * from the result already loaded; every colour is doubled by a text or a value so it is never the only signal.
 */
final class ScheduleInsightsPanel extends Div {

    private static final double COVERAGE_GOOD = 98.0;
    private static final double COVERAGE_WARN = 90.0;
    /** Above this many days the heatmap switches from one column per day to one per week. */
    private static final int MAX_DAILY_COLUMNS = 42;
    private static final int TOP_EMPLOYEES = 10;
    /** A planned-hours standard deviation above this (hours per week) is called uneven. */
    private static final double UNEVEN_DEVIATION_HOURS = 6.0;

    ScheduleInsightsPanel(ScheduleDto schedule, ScheduleMetricsDto metrics) {
        addClassName("wams-module-home");
        addClassName("schedule-insights");
        if (metrics != null) {
            add(gauges(metrics));
            add(tags(schedule, metrics));
        }
        Div donuts = new Div(findingsDonut(schedule), shiftDonut(schedule));
        donuts.addClassName("wams-module-home__charts");
        add(donuts, heatmap(schedule), employeeHours(schedule));
    }

    private static Div gauges(ScheduleMetricsDto metrics) {
        Div row = new Div();
        if (metrics.requiredCoverageSlots() > 0) {
            row.add(gauge("schedule.insights.gauge.coverage", metrics.coveragePercent(),
                    I18n.t("schedule.insights.gauge.coverage.caption", String.valueOf(metrics.filledCoverageSlots()),
                            String.valueOf(metrics.requiredCoverageSlots()))));
        }
        if (metrics.requiredMachineOperatorSlots() > 0) {
            row.add(gauge("schedule.insights.gauge.machine", metrics.machineCoveragePercent(),
                    I18n.t("schedule.insights.gauge.machine.caption",
                            String.valueOf(metrics.filledMachineOperatorSlots()),
                            String.valueOf(metrics.requiredMachineOperatorSlots()))));
        }
        row.addClassName("wams-module-home__charts");
        return row;
    }

    private static GaugeChart gauge(String titleKey, double percent, String caption) {
        return new GaugeChart(I18n.t(titleKey), percent, caption, COVERAGE_GOOD, COVERAGE_WARN,
                I18n.t("schedule.insights.gauge.good"), I18n.t("schedule.insights.gauge.warn"),
                I18n.t("schedule.insights.gauge.bad"));
    }

    private static Div tags(ScheduleDto schedule, ScheduleMetricsDto metrics) {
        long locked = schedule.assignments().stream().filter(ScheduleAssignmentDto::locked).count();
        long manual = schedule.assignments().stream()
                .filter(value -> value.origin() == ScheduleAssignmentOrigin.MANUAL).count();
        boolean uneven = metrics.weeklyHoursStandardDeviation() > UNEVEN_DEVIATION_HOURS;
        Div tags = new Div(
                tag("schedule.insights.tag.night", metrics.nightShifts(), "contrast"),
                tag("schedule.insights.tag.weekend", metrics.weekendShifts(), "contrast"),
                tag("schedule.insights.tag.locked", locked, locked > 0 ? "primary" : "contrast"),
                tag("schedule.insights.tag.manual", manual, manual > 0 ? "primary" : "contrast"),
                tag("schedule.insights.tag.overtime", Math.round(metrics.contractOvertimeHours()),
                        metrics.contractOvertimeHours() > 0 ? "warning" : "success"),
                badge(I18n.t(uneven ? "schedule.insights.tag.equity.uneven" : "schedule.insights.tag.equity.balanced"),
                        uneven ? "warning" : "success",
                        I18n.t("schedule.insights.tag.equity.tooltip", String.format(Locale.ROOT, "%.1f",
                                metrics.weeklyHoursStandardDeviation()))));
        tags.addClassName("schedule-insights__tags");
        tags.getStyle().set("display", "flex").set("flex-wrap", "wrap").set("gap", "var(--lumo-space-s)");
        return tags;
    }

    private static Span tag(String key, long value, String theme) {
        return badge(I18n.t(key) + ": " + value, theme, I18n.t(key + ".tooltip"));
    }

    private static Span badge(String text, String theme, String tooltip) {
        Span badge = new Span(text);
        badge.getElement().getThemeList().add("badge " + theme);
        badge.getElement().setAttribute("title", tooltip);
        return badge;
    }

    private static DonutChart findingsDonut(ScheduleDto schedule) {
        Map<ScheduleFindingSeverity, Long> bySeverity = schedule.findings().stream()
                .filter(value -> value.severity() != null)
                .collect(Collectors.groupingBy(value -> value.severity(), Collectors.counting()));
        List<DonutChart.Segment> segments = List.of(
                new DonutChart.Segment(I18n.t("schedule.insights.severity.BLOCKING"),
                        bySeverity.getOrDefault(ScheduleFindingSeverity.BLOCKING, 0L),
                        "var(--wams-severity-blocking)"),
                new DonutChart.Segment(I18n.t("schedule.insights.severity.WARNING"),
                        bySeverity.getOrDefault(ScheduleFindingSeverity.WARNING, 0L),
                        "var(--wams-severity-warning)"),
                new DonutChart.Segment(I18n.t("schedule.insights.severity.INFO"),
                        bySeverity.getOrDefault(ScheduleFindingSeverity.INFO, 0L), "var(--wams-severity-info)"));
        return new DonutChart(I18n.t("schedule.insights.findings.title"), I18n.t("schedule.insights.findings.caption"),
                I18n.t("schedule.insights.findings.empty"), segments);
    }

    private static DonutChart shiftDonut(ScheduleDto schedule) {
        Map<String, Long> byShift = schedule.assignments().stream()
                .collect(Collectors.groupingBy(value -> Objects.toString(value.shiftName(), "—"),
                        TreeMap::new, Collectors.counting()));
        List<DonutChart.Segment> segments = byShift.entrySet().stream()
                .map(entry -> new DonutChart.Segment(entry.getKey(), entry.getValue())).toList();
        return new DonutChart(I18n.t("schedule.insights.shifts.title"), I18n.t("schedule.insights.shifts.caption"),
                I18n.t("schedule.insights.shifts.empty"), segments);
    }

    private static HeatmapChart heatmap(ScheduleDto schedule) {
        List<ScheduleAssignmentDto> assignments = schedule.assignments().stream()
                .filter(value -> value.workDate() != null).toList();
        boolean weekly = schedule.startDate() != null && schedule.endDate() != null
                && ChronoUnit.DAYS.between(schedule.startDate(), schedule.endDate()) + 1 > MAX_DAILY_COLUMNS;
        List<LocalDate> columns = new ArrayList<>();
        if (schedule.startDate() != null && schedule.endDate() != null) {
            LocalDate cursor = weekly ? schedule.startDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    : schedule.startDate();
            while (!cursor.isAfter(schedule.endDate())) {
                columns.add(cursor);
                cursor = weekly ? cursor.plusWeeks(1) : cursor.plusDays(1);
            }
        }
        // Rows follow the day: each shift is placed by its earliest local start time, not by its name.
        ZoneId zone = schedule.siteTimezone() == null ? ZoneId.systemDefault() : ZoneId.of(schedule.siteTimezone());
        Map<String, LocalTime> shiftStarts = new TreeMap<>();
        assignments.forEach(value -> shiftStarts.merge(Objects.toString(value.shiftName(), "—"),
                value.startAt() == null ? LocalTime.MAX : LocalTime.ofInstant(value.startAt(), zone),
                (left, right) -> left.isBefore(right) ? left : right));
        List<String> shifts = shiftStarts.entrySet().stream()
                .sorted(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .toList();
        double[][] people = new double[shifts.size()][columns.size()];
        double[][] minutes = new double[shifts.size()][columns.size()];
        for (ScheduleAssignmentDto assignment : assignments) {
            int row = shifts.indexOf(Objects.toString(assignment.shiftName(), "—"));
            LocalDate bucket = weekly ? assignment.workDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    : assignment.workDate();
            int column = columns.indexOf(bucket);
            if (row >= 0 && column >= 0) {
                people[row][column] += 1;
                minutes[row][column] += assignment.paidMinutes();
            }
        }
        DateTimeFormatter full = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale());
        String[][] tooltips = new String[shifts.size()][columns.size()];
        for (int row = 0; row < shifts.size(); row++) {
            for (int column = 0; column < columns.size(); column++) {
                tooltips[row][column] = I18n.t(weekly ? "schedule.insights.heatmap.tooltip.week"
                                : "schedule.insights.heatmap.tooltip.day", shifts.get(row),
                        columns.get(column).format(full), String.valueOf((long) people[row][column]),
                        String.format(Locale.ROOT, "%.1f", minutes[row][column] / 60.0));
            }
        }
        List<String> columnLabels = columns.stream()
                .map(date -> weekly ? date.format(DateTimeFormatter.ofPattern("dd/MM")) : String.valueOf(date.getDayOfMonth()))
                .toList();
        return new HeatmapChart(I18n.t(weekly ? "schedule.insights.heatmap.title.week"
                : "schedule.insights.heatmap.title.day"), I18n.t("schedule.insights.heatmap.empty"),
                I18n.t("schedule.insights.heatmap.low"), I18n.t("schedule.insights.heatmap.high"), shifts,
                columnLabels, people, tooltips);
    }

    private static BarChart employeeHours(ScheduleDto schedule) {
        Map<Long, double[]> hours = new LinkedHashMap<>();
        Map<Long, String> names = new LinkedHashMap<>();
        for (ScheduleAssignmentDto assignment : schedule.assignments()) {
            if (assignment.employeeId() == null) {
                continue;
            }
            hours.computeIfAbsent(assignment.employeeId(), ignored -> new double[2])[0] += assignment.paidMinutes() / 60.0;
            hours.get(assignment.employeeId())[1] += 1;
            names.putIfAbsent(assignment.employeeId(), (Objects.toString(assignment.firstName(), "") + " "
                    + Objects.toString(assignment.lastName(), "")).trim());
        }
        double average = hours.values().stream().mapToDouble(value -> value[0]).average().orElse(0);
        List<BarChart.Bar> bars = hours.entrySet().stream()
                .sorted(Comparator.comparingDouble((Map.Entry<Long, double[]> entry) -> entry.getValue()[0]).reversed())
                .limit(TOP_EMPLOYEES)
                .map(entry -> {
                    double value = entry.getValue()[0];
                    boolean high = average > 0 && value > average * 1.25;
                    return new BarChart.Bar(names.get(entry.getKey()), value,
                            String.format(Locale.ROOT, "%.1f h", value),
                            I18n.t("schedule.insights.hours.tooltip", names.get(entry.getKey()),
                                    String.format(Locale.ROOT, "%.1f", value),
                                    String.valueOf((long) entry.getValue()[1]),
                                    String.format(Locale.ROOT, "%.1f", average)),
                            high ? "var(--wams-severity-warning)" : null);
                }).toList();
        return new BarChart(I18n.t("schedule.insights.hours.title", String.valueOf(TOP_EMPLOYEES)),
                I18n.t("schedule.insights.hours.empty"), bars);
    }

    private static Locale locale() {
        UI ui = UI.getCurrent();
        return ui == null ? Locale.getDefault() : ui.getLocale();
    }
}
