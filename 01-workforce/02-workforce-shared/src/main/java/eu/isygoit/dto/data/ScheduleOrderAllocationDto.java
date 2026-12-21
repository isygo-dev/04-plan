package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleOrderAllocationDto(Long orderId, String orderCode, String orderReference,
                                         Long projectId, String projectName, Long lineId, String lineCode,
                                         String lineName, String priority, Boolean splitAllowed, Long minLotSize,
                                         Long requestedQuantity, Long plannedQuantity, LocalDate dueDate,
                                         LocalDate plannedFinishDate, Long lateDays) {
}
