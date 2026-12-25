package eu.isygoit.service.impl;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

record RollingPlanningWindow(int number, int total, LocalDate start, LocalDate end, LocalDate newWorkStart,
                             int overlapDays) {
    static List<RollingPlanningWindow> split(LocalDate scheduleStart, LocalDate scheduleEnd,
                                             int windowDays, int overlapDays) {
        if (overlapDays < 1 || overlapDays >= windowDays) {
            throw new IllegalStateException("workforce.planning.rolling-overlap-days must be at least 1 and lower "
                    + "than workforce.planning.rolling-window-days.");
        }
        if (scheduleStart == null || scheduleEnd == null || scheduleEnd.isBefore(scheduleStart)) {
            return List.of();
        }
        List<LocalDate[]> ranges = new ArrayList<>();
        LocalDate start = scheduleStart;
        while (!start.isAfter(scheduleEnd)) {
            LocalDate end = start.plusDays(windowDays - 1L).isAfter(scheduleEnd)
                    ? scheduleEnd : start.plusDays(windowDays - 1L);
            ranges.add(new LocalDate[]{start, end});
            if (end.equals(scheduleEnd)) {
                break;
            }
            start = end.minusDays(overlapDays - 1L);
        }
        List<RollingPlanningWindow> windows = new ArrayList<>();
        for (int index = 0; index < ranges.size(); index++) {
            LocalDate windowStart = ranges.get(index)[0];
            LocalDate windowEnd = ranges.get(index)[1];
            LocalDate newWorkStart = index == 0 ? windowStart : windowStart.plusDays(overlapDays);
            windows.add(new RollingPlanningWindow(index + 1, ranges.size(), windowStart, windowEnd, newWorkStart,
                    overlapDays));
        }
        return List.copyOf(windows);
    }

    LocalDate overlapEnd() {
        return start.plusDays(overlapDays - 1L).isAfter(end) ? end : start.plusDays(overlapDays - 1L);
    }
}
