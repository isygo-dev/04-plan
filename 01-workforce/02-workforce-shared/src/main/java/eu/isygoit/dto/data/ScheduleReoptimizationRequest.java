package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleReoptimizationRequest(LocalDate startDate, LocalDate endDate, Long employeeId) {
}
