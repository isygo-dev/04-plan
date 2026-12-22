package eu.isygoit.dto.data;

import java.util.List;

public record ScheduleProductionGlobalDto(long totalPlannedQuantity, long totalTargetQuantity,
                                          double targetAttainmentPercent, long lateOrderCount,
                                          long orderCount, double machineUtilizationPercent,
                                          double estimatedCost, List<ScheduleProductionProjectDto> projects,
                                          List<ScheduleProductionRunDto> runs) {
    public ScheduleProductionGlobalDto {
        projects = projects == null ? List.of() : List.copyOf(projects);
        runs = runs == null ? List.of() : List.copyOf(runs);
    }
}
