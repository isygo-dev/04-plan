package eu.isygoit.dto.data;

public record ScheduleMetricsDto(int requiredCoverageSlots, int filledCoverageSlots, double coveragePercent,
                                int assignmentCount, int employeeCount, double plannedHours,
                                double contractOvertimeHours, double estimatedCost, int nightShifts,
                                int weekendShifts, double weeklyHoursStandardDeviation,
                                long blockingFindings, int requiredMachineOperatorSlots,
                                int filledMachineOperatorSlots, double machineCoveragePercent) {

    public ScheduleMetricsDto(int requiredCoverageSlots, int filledCoverageSlots, double coveragePercent,
                              int assignmentCount, int employeeCount, double plannedHours,
                              double contractOvertimeHours, double estimatedCost, int nightShifts,
                              int weekendShifts, double weeklyHoursStandardDeviation, long blockingFindings) {
        this(requiredCoverageSlots, filledCoverageSlots, coveragePercent, assignmentCount, employeeCount,
                plannedHours, contractOvertimeHours, estimatedCost, nightShifts, weekendShifts,
                weeklyHoursStandardDeviation, blockingFindings, 0, 0, 0);
    }
}
