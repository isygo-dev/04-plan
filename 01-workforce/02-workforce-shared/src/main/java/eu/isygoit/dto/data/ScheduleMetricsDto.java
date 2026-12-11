package eu.isygoit.dto.data;

public record ScheduleMetricsDto(int requiredCoverageSlots, int filledCoverageSlots, double coveragePercent,
                                int assignmentCount, int employeeCount, double plannedHours,
                                double contractOvertimeHours, double estimatedCost, int nightShifts,
                                int weekendShifts, double weeklyHoursStandardDeviation,
                                long blockingFindings) {
}
