package eu.isygoit.dto.data;

import java.util.List;

/** An archived schedule with its content as it was when it was archived (read only). */
public record ScheduleArchiveDto(ScheduleArchiveSummaryDto summary, ScheduleDto schedule,
                                 List<SchedulePublicationDto> publications) {
    public ScheduleArchiveDto {
        publications = publications == null ? List.of() : List.copyOf(publications);
    }
}
