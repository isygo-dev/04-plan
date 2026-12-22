package eu.isygoit.dto.data;

import java.util.List;

public record ScheduleProductionGlobalDto(long totalPlannedQuantity, long totalTargetQuantity,
                                          double targetAttainmentPercent, long lateOrderCount,
                                          long orderCount, double machineUtilizationPercent,
                                          double estimatedCost, List<ScheduleProductionProjectDto> projects,
                                          List<ScheduleProductionRunDto> runs,
                                          List<ScheduleProductionLineDto> lines,
                                          List<ScheduleProductionShiftDto> shifts) {
    public ScheduleProductionGlobalDto {
        projects = projects == null ? List.of() : List.copyOf(projects);
        runs = runs == null ? List.of() : List.copyOf(runs);
        lines = lines == null ? List.of() : List.copyOf(lines);
        shifts = shifts == null ? List.of() : List.copyOf(shifts);
    }

    public ScheduleProductionGlobalDto(long totalPlannedQuantity, long totalTargetQuantity,
                                       double targetAttainmentPercent, long lateOrderCount,
                                       long orderCount, double machineUtilizationPercent,
                                       double estimatedCost, List<ScheduleProductionProjectDto> projects,
                                       List<ScheduleProductionRunDto> runs) {
        this(totalPlannedQuantity, totalTargetQuantity, targetAttainmentPercent, lateOrderCount,
                orderCount, machineUtilizationPercent, estimatedCost, projects, runs, List.of(), List.of());
    }
}
