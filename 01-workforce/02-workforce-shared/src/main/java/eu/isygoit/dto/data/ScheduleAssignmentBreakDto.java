package eu.isygoit.dto.data;

import java.time.Instant;

/** A break of an assignment as absolute instants (the shift's break resolved on the assignment's date). */
public record ScheduleAssignmentBreakDto(Instant startAt, Instant endAt) {
}
