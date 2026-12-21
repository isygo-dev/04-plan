package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleProductionOrderMetricDto(Long orderId, String orderCode, String orderReference,
                                               String lineName, String priority, Long requestedQuantity,
                                               Long plannedQuantity, LocalDate dueDate, LocalDate plannedFinishDate,
                                               Long lateDays, boolean late) {
}
