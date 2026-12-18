package eu.isygoit.dto.data;

import java.time.Instant;
import java.time.LocalDate;

/** An archived schedule as listed: identity, period, publication and who archived it (no content). */
public record ScheduleArchiveSummaryDto(Long id, String scheduleCode, String siteName, String ruleSetName,
                                        LocalDate startDate, LocalDate endDate, Integer publicationVersion,
                                        Instant publishedAt, Integer assignmentCount, Instant archivedAt,
                                        String archivedBy) {
}
