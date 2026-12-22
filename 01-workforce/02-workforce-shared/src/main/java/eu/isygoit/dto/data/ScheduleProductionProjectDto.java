package eu.isygoit.dto.data;

public record ScheduleProductionProjectDto(Long projectId, String projectName, String priority,
                                           long plannedQuantity, long targetQuantity,
                                           double progressPercent, long lateOrderCount,
                                           double estimatedCost) {
}
