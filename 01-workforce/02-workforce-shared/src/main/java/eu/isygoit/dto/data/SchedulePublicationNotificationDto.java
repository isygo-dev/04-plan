package eu.isygoit.dto.data;

import java.time.Instant;

public record SchedulePublicationNotificationDto(Long id, Long scheduleId, String scheduleCode,
                                                 Integer publicationVersion, String message,
                                                 Instant createdAt, Instant readAt) {
}
