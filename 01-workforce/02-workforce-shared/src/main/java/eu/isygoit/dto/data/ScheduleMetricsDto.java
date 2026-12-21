package eu.isygoit.dto.data;

import java.util.List;

public record ScheduleMetricsDto(int requiredCoverageSlots, int filledCoverageSlots, double coveragePercent,
                                int assignmentCount, int employeeCount, double plannedHours,
                                double contractOvertimeHours, double estimatedCost, int nightShifts,
                                int weekendShifts, double weeklyHoursStandardDeviation,
                                long blockingFindings, int requiredMachineOperatorSlots,
                                int filledMachineOperatorSlots, double machineCoveragePercent,
                                long totalProductionQuantity, long totalProductionTarget,
                                long totalOverproductionQuantity,
                                java.util.List<ScheduleProductionLineMetricDto> productionLines,
                                java.util.List<ScheduleProductionOrderMetricDto> productionOrders) {

    public ScheduleMetricsDto {
        productionLines = productionLines == null ? List.of() : List.copyOf(productionLines);
        productionOrders = productionOrders == null ? List.of() : List.copyOf(productionOrders);
    }

    public ScheduleMetricsDto(int requiredCoverageSlots, int filledCoverageSlots, double coveragePercent,
                              int assignmentCount, int employeeCount, double plannedHours,
                              double contractOvertimeHours, double estimatedCost, int nightShifts,
                              int weekendShifts, double weeklyHoursStandardDeviation,
                              long blockingFindings, int requiredMachineOperatorSlots,
                              int filledMachineOperatorSlots, double machineCoveragePercent) {
        this(requiredCoverageSlots, filledCoverageSlots, coveragePercent, assignmentCount, employeeCount,
                plannedHours, contractOvertimeHours, estimatedCost, nightShifts, weekendShifts,
                weeklyHoursStandardDeviation, blockingFindings, requiredMachineOperatorSlots,
                filledMachineOperatorSlots, machineCoveragePercent, 0, 0, 0, List.of(), List.of());
    }

    public ScheduleMetricsDto(int requiredCoverageSlots, int filledCoverageSlots, double coveragePercent,
                              int assignmentCount, int employeeCount, double plannedHours,
                              double contractOvertimeHours, double estimatedCost, int nightShifts,
                              int weekendShifts, double weeklyHoursStandardDeviation, long blockingFindings) {
        this(requiredCoverageSlots, filledCoverageSlots, coveragePercent, assignmentCount, employeeCount,
                plannedHours, contractOvertimeHours, estimatedCost, nightShifts, weekendShifts,
                weeklyHoursStandardDeviation, blockingFindings, 0, 0, 0);
    }
}
