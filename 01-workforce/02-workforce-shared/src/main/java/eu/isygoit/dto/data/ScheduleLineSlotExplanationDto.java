package eu.isygoit.dto.data;

import eu.isygoit.enums.ScheduleFindingSeverity;

import java.time.LocalDate;
import java.util.List;

/**
 * Explanation of an empty production slot. {@code verification} tells what lifting the announced causes would do:
 * {@code LIFT_MAKES_FEASIBLE} (exactly one blocking cause: removing it leaves the replayed checks passing),
 * {@code MULTIPLE_BLOCKERS} (several blocking causes, all must be lifted), {@code NON_BLOCKING_ONLY} (only warnings or
 * information) or {@code NOT_BLOCKED} (no blocking constraint found: feasible but not selected).
 */
public record ScheduleLineSlotExplanationDto(Long lineId, String lineName, LocalDate workDate,
                                             Long shiftTemplateId, String shiftName, String summary,
                                             List<Cause> causes, String verification) {
    public ScheduleLineSlotExplanationDto {
        causes = causes == null ? List.of() : List.copyOf(causes);
    }

    public record Cause(String code, ScheduleFindingSeverity severity, String message,
                        String objectType, String objectId, String objectLabel, String suggestedAction) {
    }
}
