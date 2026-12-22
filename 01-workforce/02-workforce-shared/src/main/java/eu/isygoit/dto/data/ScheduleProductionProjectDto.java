package eu.isygoit.dto.data;

public record ScheduleProductionProjectDto(Long projectId, String projectName, String priority,
                                           long plannedQuantity, long targetQuantity,
                                           double progressPercent, long lateOrderCount,
                                           double estimatedWorkCost, double estimatedMachineCost,
                                           double estimatedSetupCost, double estimatedMaterialCost,
                                           double estimatedCost) {

    public ScheduleProductionProjectDto(Long projectId, String projectName, String priority,
                                        long plannedQuantity, long targetQuantity, double progressPercent,
                                        long lateOrderCount, double estimatedCost) {
        this(projectId, projectName, priority, plannedQuantity, targetQuantity, progressPercent, lateOrderCount,
                estimatedCost, 0, 0, 0, estimatedCost);
    }
}
