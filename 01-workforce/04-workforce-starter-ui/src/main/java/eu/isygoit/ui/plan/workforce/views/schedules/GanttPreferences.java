package eu.isygoit.ui.plan.workforce.views.schedules;

import java.util.ArrayList;
import java.util.List;

/**
 * Display preferences of the schedule Gantt diagram, stored as a compact {@code key=value;...} string in
 * the browser. Every field is optional: absent or invalid values leave the diagram default untouched.
 */
record GanttPreferences(ScheduleGanttModel.GroupBy groupBy, ScheduleGanttChart.ColorBy colorBy,
                        ScheduleGanttChart.Density density, Integer fromHour, Integer toHour, Boolean showCodes) {

    String encode() {
        List<String> parts = new ArrayList<>();
        add(parts, "groupBy", groupBy);
        add(parts, "colorBy", colorBy);
        add(parts, "density", density);
        add(parts, "fromHour", fromHour);
        add(parts, "toHour", toHour);
        add(parts, "showCodes", showCodes);
        return String.join(";", parts);
    }

    static GanttPreferences decode(String text) {
        ScheduleGanttModel.GroupBy groupBy = null;
        ScheduleGanttChart.ColorBy colorBy = null;
        ScheduleGanttChart.Density density = null;
        Integer from = null;
        Integer to = null;
        Boolean codes = null;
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
        return new GanttPreferences(groupBy, colorBy, density, from, to, codes);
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
}
