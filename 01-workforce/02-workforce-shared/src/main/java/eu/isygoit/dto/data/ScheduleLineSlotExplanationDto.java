package eu.isygoit.dto.data;

import eu.isygoit.enums.ScheduleFindingSeverity;

import java.time.LocalDate;
import java.util.List;

public record ScheduleLineSlotExplanationDto(Long lineId, String lineName, LocalDate workDate,
                                             Long shiftTemplateId, String shiftName, String summary,
                                             List<Cause> causes) {
    public ScheduleLineSlotExplanationDto {
        causes = causes == null ? List.of() : List.copyOf(causes);
    }

    public record Cause(String code, ScheduleFindingSeverity severity, String message,
                        String objectType, String objectId, String objectLabel, String suggestedAction) {
    }
}
