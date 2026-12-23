package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleReoptimizationRequest(LocalDate startDate, LocalDate endDate, Long employeeId,
                                            boolean confirmFrozenHorizon) {

    public ScheduleReoptimizationRequest(LocalDate startDate, LocalDate endDate, Long employeeId) {
        this(startDate, endDate, employeeId, false);
    }
}
