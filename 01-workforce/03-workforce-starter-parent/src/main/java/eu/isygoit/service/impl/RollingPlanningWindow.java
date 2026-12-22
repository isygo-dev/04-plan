package eu.isygoit.service.impl;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

record RollingPlanningWindow(int number, int total, LocalDate start, LocalDate end, LocalDate newWorkStart) {
    static List<RollingPlanningWindow> split(LocalDate scheduleStart, LocalDate scheduleEnd) {
        if (scheduleStart == null || scheduleEnd == null || scheduleEnd.isBefore(scheduleStart)) {
            return List.of();
        }
        List<LocalDate[]> ranges = new ArrayList<>();
        LocalDate start = scheduleStart;
        while (!start.isAfter(scheduleEnd)) {
            LocalDate end = start.plusDays(6).isAfter(scheduleEnd) ? scheduleEnd : start.plusDays(6);
            ranges.add(new LocalDate[]{start, end});
            if (end.equals(scheduleEnd)) {
                break;
            }
            start = end.minusDays(1);
        }
        List<RollingPlanningWindow> windows = new ArrayList<>();
        for (int index = 0; index < ranges.size(); index++) {
            LocalDate windowStart = ranges.get(index)[0];
            LocalDate windowEnd = ranges.get(index)[1];
            LocalDate newWorkStart = index == 0 ? windowStart : windowStart.plusDays(2);
            windows.add(new RollingPlanningWindow(index + 1, ranges.size(), windowStart, windowEnd, newWorkStart));
        }
        return List.copyOf(windows);
    }

    LocalDate overlapEnd() {
        return start.plusDays(1).isAfter(end) ? end : start.plusDays(1);
    }
}
