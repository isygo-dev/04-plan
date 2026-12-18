package eu.isygoit.ui.plan.workforce.views.schedules;

import eu.isygoit.dto.data.ScheduleAssignmentDto;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure layout computation for the daily Gantt chart: groups assignments into rows, packs
 * simultaneous bars into lanes and converts times to percentages of the 24h day axis.
 */
final class ScheduleGanttModel {
    private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");

    enum GroupBy { MACHINE, EMPLOYEE, TEAM }

    /** User-selected display options; null filters mean "all", hours are in the site time zone. */
    record Options(GroupBy groupBy, int startHour, int endHour, Long shiftId, Long teamId, boolean showCodes) {
        Options {
            startHour = Math.max(0, Math.min(23, startHour));
            endHour = Math.max(startHour + 1, Math.min(24, endHour));
        }

        static Options defaults(GroupBy groupBy) {
            return new Options(groupBy, 0, 24, null, null, false);
        }
    }

    record Bar(String label, String tooltip, double leftPercent, double widthPercent, Long shiftId,
               String shiftName, Long teamId, String teamName, String origin, boolean locked,
               List<BreakSegment> breaks) {
    }

    /** A break drawn as hatching inside a bar, in percent of the bar width. */
    record BreakSegment(double leftPercent, double widthPercent) {
    }

    record Row(String label, List<List<Bar>> lanes) {
    }

    private ScheduleGanttModel() {
    }

    /** The day {@code delta} days from {@code current}, kept inside {@code [first, last]} (the first day when none is selected). */
    static LocalDate adjacentDay(LocalDate current, int delta, LocalDate first, LocalDate last) {
        if (current == null) {
            return first;
        }
        LocalDate target = current.plusDays(delta);
        if (target.isBefore(first)) {
            return first;
        }
        return target.isAfter(last) ? last : target;
    }

    /** True when moving {@code delta} days from {@code current} stays inside {@code [first, last]}. */
    static boolean hasAdjacentDay(LocalDate current, int delta, LocalDate first, LocalDate last) {
        if (current == null) {
            return true;
        }
        LocalDate target = current.plusDays(delta);
        return !target.isBefore(first) && !target.isAfter(last);
    }

    static List<Row> build(List<ScheduleAssignmentDto> assignments, LocalDate day, ZoneId zone, GroupBy groupBy) {
        return build(assignments, day, zone, Options.defaults(groupBy));
    }

    static List<Row> build(List<ScheduleAssignmentDto> assignments, LocalDate day, ZoneId zone, Options options) {
        GroupBy groupBy = options.groupBy();
        Instant windowStart = day.atStartOfDay(zone).plusHours(options.startHour()).toInstant();
        Instant windowEnd = day.atStartOfDay(zone).plusHours(options.endHour()).toInstant();
        double windowMillis = Duration.between(windowStart, windowEnd).toMillis();
        Map<Object, List<ScheduleAssignmentDto>> grouped = new LinkedHashMap<>();
        Map<Object, String> labels = new LinkedHashMap<>();
        assignments.stream()
                .filter(value -> value.startAt() != null && value.endAt() != null)
                .filter(value -> value.startAt().isBefore(windowEnd) && value.endAt().isAfter(windowStart))
                .filter(value -> groupBy != GroupBy.MACHINE || value.machineId() != null)
                .filter(value -> groupBy != GroupBy.TEAM || value.teamId() != null)
                .filter(value -> options.shiftId() == null || options.shiftId().equals(value.shiftTemplateId()))
                .filter(value -> options.teamId() == null || options.teamId().equals(value.teamId()))
                .sorted(Comparator.comparing(ScheduleAssignmentDto::startAt)
                        .thenComparing(ScheduleAssignmentDto::employeeId))
                .forEach(value -> {
                    Object key = switch (groupBy) {
                        case MACHINE -> value.machineId();
                        case TEAM -> value.teamId();
                        case EMPLOYEE -> value.employeeId();
                    };
                    grouped.computeIfAbsent(key, ignored -> new ArrayList<>()).add(value);
                    labels.putIfAbsent(key, switch (groupBy) {
                        case MACHINE -> Objects.toString(value.machineName(), value.machineCode());
                        case TEAM -> Objects.toString(value.teamName(), value.teamCode());
                        case EMPLOYEE -> employeeName(value);
                    });
                });
        List<Row> rows = new ArrayList<>();
        grouped.forEach((key, values) -> rows.add(new Row(labels.get(key),
                packLanes(values, windowStart, windowEnd, windowMillis, zone, options.showCodes()))));
        rows.sort(Comparator.comparing(Row::label, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return rows;
    }

    private static List<List<Bar>> packLanes(List<ScheduleAssignmentDto> values, Instant windowStart,
                                             Instant windowEnd, double windowMillis, ZoneId zone,
                                             boolean showCodes) {
        List<List<Bar>> lanes = new ArrayList<>();
        List<Instant> laneEnds = new ArrayList<>();
        for (ScheduleAssignmentDto value : values) {
            Instant start = value.startAt().isBefore(windowStart) ? windowStart : value.startAt();
            Instant end = value.endAt().isAfter(windowEnd) ? windowEnd : value.endAt();
            Bar bar = new Bar(showCodes && value.employeeCode() != null ? value.employeeCode() : employeeName(value),
                    tooltip(value, zone),
                    Duration.between(windowStart, start).toMillis() * 100.0 / windowMillis,
                    Duration.between(start, end).toMillis() * 100.0 / windowMillis,
                    value.shiftTemplateId(), value.shiftName(), value.teamId(), value.teamName(),
                    value.origin() == null ? null : value.origin().name(), value.locked(),
                    breakSegments(value, start, end));
            int lane = 0;
            while (lane < laneEnds.size() && laneEnds.get(lane).isAfter(start)) {
                lane++;
            }
            if (lane == lanes.size()) {
                lanes.add(new ArrayList<>());
                laneEnds.add(end);
            } else {
                laneEnds.set(lane, end);
            }
            lanes.get(lane).add(bar);
        }
        return lanes;
    }

    /** The breaks of the assignment visible between {@code barStart} and {@code barEnd}, relative to the bar. */
    private static List<BreakSegment> breakSegments(ScheduleAssignmentDto value, Instant barStart, Instant barEnd) {
        double barMillis = Duration.between(barStart, barEnd).toMillis();
        List<BreakSegment> segments = new ArrayList<>();
        if (value.breaks() == null || barMillis <= 0) {
            return segments;
        }
        for (var pause : value.breaks()) {
            if (pause == null || pause.startAt() == null || pause.endAt() == null) {
                continue;
            }
            Instant from = pause.startAt().isBefore(barStart) ? barStart : pause.startAt();
            Instant to = pause.endAt().isAfter(barEnd) ? barEnd : pause.endAt();
            if (!to.isAfter(from)) {
                continue;
            }
            segments.add(new BreakSegment(Duration.between(barStart, from).toMillis() * 100.0 / barMillis,
                    Duration.between(from, to).toMillis() * 100.0 / barMillis));
        }
        return segments;
    }

    private static String employeeName(ScheduleAssignmentDto value) {
        String name = (Objects.toString(value.firstName(), "") + " " + Objects.toString(value.lastName(), "")).trim();
        return name.isEmpty() ? Objects.toString(value.employeeCode(), "") : name;
    }

    private static String tooltip(ScheduleAssignmentDto value, ZoneId zone) {
        StringBuilder text = new StringBuilder(employeeName(value));
        text.append(" · ").append(value.startAt().atZone(zone).format(HOUR_MINUTE))
                .append('–').append(value.endAt().atZone(zone).format(HOUR_MINUTE));
        if (value.shiftName() != null) {
            text.append(" · ").append(value.shiftName());
        }
        if (value.machineName() != null) {
            text.append(" · ").append(value.machineName());
        }
        if (value.positionName() != null) {
            text.append(" · ").append(value.positionName());
        }
        if (value.teamName() != null) {
            text.append(" · ").append(value.teamName());
        }
        if (value.breaks() != null && !value.breaks().isEmpty()) {
            text.append(" · ").append(value.breaks().stream()
                    .map(pause -> pause.startAt().atZone(zone).format(HOUR_MINUTE) + "–"
                            + pause.endAt().atZone(zone).format(HOUR_MINUTE))
                    .collect(java.util.stream.Collectors.joining(", ", "☕ ", "")));
        }
        return text.toString();
    }
}
