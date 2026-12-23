package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleReoptimizationRequest(LocalDate startDate, LocalDate endDate, Long employeeId,
                                            boolean confirmFrozenHorizon, Long projectId, Long lineId,
                                            Long machineId, Long orderId) {

    public ScheduleReoptimizationRequest(LocalDate startDate, LocalDate endDate, Long employeeId) {
        this(startDate, endDate, employeeId, false, null, null, null, null);
    }

    public ScheduleReoptimizationRequest(LocalDate startDate, LocalDate endDate, Long employeeId,
                                         boolean confirmFrozenHorizon) {
        this(startDate, endDate, employeeId, confirmFrozenHorizon, null, null, null, null);
    }
}
