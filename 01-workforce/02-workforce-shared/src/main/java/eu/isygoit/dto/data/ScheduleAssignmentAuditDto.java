package eu.isygoit.dto.data;

import java.time.Instant;

public record ScheduleAssignmentAuditDto(Long assignmentId, String action, String beforeState,
                                         String afterState, Instant changedAt) {
}
