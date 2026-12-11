package eu.isygoit.dto.data;

import java.time.Instant;
import java.util.List;

public record SchedulePublicationDto(Long id, Integer version, String comment, Instant publishedAt,
                                     Integer ruleSetVersion, int assignmentCount, int addedCount,
                                     int removedCount, int changedCount, List<ScheduleAssignmentDto> assignments) {
    public SchedulePublicationDto {
        assignments = assignments == null ? List.of() : List.copyOf(assignments);
    }
}
