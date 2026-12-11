package eu.isygoit.dto.data;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record ScheduleAssignmentUpdateRequest(Long employeeId, LocalDate workDate) {
    public ScheduleAssignmentUpdateRequest(@NotNull Long employeeId) {
        this(employeeId, null);
    }
}
