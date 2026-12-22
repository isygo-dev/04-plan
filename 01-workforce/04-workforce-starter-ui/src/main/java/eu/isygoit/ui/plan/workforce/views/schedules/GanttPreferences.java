package eu.isygoit.ui.plan.workforce.views.schedules;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Display preferences of the schedule Gantt diagram, stored as a compact {@code key=value;...} string in
 * the browser. Every field is optional: absent or invalid values leave the diagram default untouched.
 */
record GanttPreferences(ScheduleGanttModel.GroupBy groupBy, ScheduleGanttChart.ColorBy colorBy,
                        ScheduleGanttChart.Density density, Integer fromHour, Integer toHour, Boolean showCodes,
                        Long projectId, Long lineId, Long machineId, LocalDate fromDate, LocalDate toDate) {

    GanttPreferences(ScheduleGanttModel.GroupBy groupBy, ScheduleGanttChart.ColorBy colorBy,
                     ScheduleGanttChart.Density density, Integer fromHour, Integer toHour, Boolean showCodes) {
        this(groupBy, colorBy, density, fromHour, toHour, showCodes, null, null, null, null, null);
    }

    static GanttPreferences empty() {
        return new GanttPreferences(null, null, null, null, null, null);
    }

    GanttPreferences withAnalyticsFilters(Long selectedProjectId, Long selectedLineId, Long selectedMachineId,
                                          LocalDate selectedFromDate, LocalDate selectedToDate) {
        return new GanttPreferences(groupBy, colorBy, density, fromHour, toHour, showCodes,
                selectedProjectId, selectedLineId, selectedMachineId, selectedFromDate, selectedToDate);
    }

    GanttPreferences withChartOptions(ScheduleGanttModel.GroupBy selectedGroupBy,
                                      ScheduleGanttChart.ColorBy selectedColorBy,
                                      ScheduleGanttChart.Density selectedDensity,
                                      Integer selectedFromHour, Integer selectedToHour, Boolean selectedShowCodes) {
        return new GanttPreferences(selectedGroupBy, selectedColorBy, selectedDensity, selectedFromHour,
                selectedToHour, selectedShowCodes, projectId, lineId, machineId, fromDate, toDate);
    }

    String encode() {
        List<String> parts = new ArrayList<>();
        add(parts, "groupBy", groupBy);
        add(parts, "colorBy", colorBy);
        add(parts, "density", density);
        add(parts, "fromHour", fromHour);
        add(parts, "toHour", toHour);
        add(parts, "showCodes", showCodes);
        add(parts, "projectId", projectId);
        add(parts, "lineId", lineId);
        add(parts, "machineId", machineId);
        add(parts, "fromDate", fromDate);
        add(parts, "toDate", toDate);
        return String.join(";", parts);
    }

    static GanttPreferences decode(String text) {
        ScheduleGanttModel.GroupBy groupBy = null;
        ScheduleGanttChart.ColorBy colorBy = null;
        ScheduleGanttChart.Density density = null;
        Integer from = null;
        Integer to = null;
        Boolean codes = null;
        Long projectId = null;
        Long lineId = null;
        Long machineId = null;
        LocalDate fromDate = null;
        LocalDate toDate = null;
        if (text != null) {
            for (String part : text.split(";")) {
                int separator = part.indexOf('=');
                if (separator <= 0) {
                    continue;
                }
                String key = part.substring(0, separator);
                String value = part.substring(separator + 1);
                switch (key) {
                    case "groupBy" -> groupBy = parseEnum(ScheduleGanttModel.GroupBy.class, value);
                    case "colorBy" -> colorBy = parseEnum(ScheduleGanttChart.ColorBy.class, value);
                    case "density" -> density = parseEnum(ScheduleGanttChart.Density.class, value);
                    case "fromHour" -> from = parseInt(value);
                    case "toHour" -> to = parseInt(value);
                    case "showCodes" -> codes = "true".equals(value) ? Boolean.TRUE
                            : "false".equals(value) ? Boolean.FALSE : null;
                    case "projectId" -> projectId = parseLong(value);
                    case "lineId" -> lineId = parseLong(value);
                    case "machineId" -> machineId = parseLong(value);
                    case "fromDate" -> fromDate = parseDate(value);
                    case "toDate" -> toDate = parseDate(value);
                    default -> {
                    }
                }
            }
        }
        if (from != null) {
            from = Math.max(0, Math.min(23, from));
        }
        if (to != null) {
            to = Math.max(1, Math.min(24, to));
        }
        if (from != null && to != null && to <= from) {
            from = null;
            to = null;
        }
        if (fromDate != null && toDate != null && toDate.isBefore(fromDate)) {
            fromDate = null;
            toDate = null;
        }
        return new GanttPreferences(groupBy, colorBy, density, from, to, codes,
                projectId, lineId, machineId, fromDate, toDate);
    }

    private static void add(List<String> parts, String key, Object value) {
        if (value != null) {
            parts.add(key + "=" + value);
        }
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value) {
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException exception) {
            return null;
        }
    }

    private static Integer parseInt(String value) {
        try {
            return Integer.valueOf(value.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static Long parseLong(String value) {
        try {
            Long parsed = Long.valueOf(value.trim());
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static LocalDate parseDate(String value) {
        try {
            return LocalDate.parse(value.trim());
        } catch (RuntimeException exception) {
            return null;
        }
    }
}
