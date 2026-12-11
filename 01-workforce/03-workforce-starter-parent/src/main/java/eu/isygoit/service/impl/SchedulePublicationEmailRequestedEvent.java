package eu.isygoit.service.impl;

import java.time.LocalDate;
import java.util.List;

public record SchedulePublicationEmailRequestedEvent(
        String tenant,
        String scheduleCode,
        LocalDate startDate,
        LocalDate endDate,
        int publicationVersion,
        int changedAssignmentCount,
        List<Recipient> recipients) {

    public SchedulePublicationEmailRequestedEvent {
        recipients = List.copyOf(recipients);
    }

    public record Recipient(String email, String name) {
    }
}
