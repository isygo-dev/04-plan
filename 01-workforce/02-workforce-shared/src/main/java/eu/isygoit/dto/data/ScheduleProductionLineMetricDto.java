package eu.isygoit.dto.data;

public record ScheduleProductionLineMetricDto(Long lineId, String lineCode, String lineName, String outputLabel,
                                              String unit, String targetPeriod, Long targetQuantity,
                                              Long plannedQuantity, Long overproductionQuantity) {
}
