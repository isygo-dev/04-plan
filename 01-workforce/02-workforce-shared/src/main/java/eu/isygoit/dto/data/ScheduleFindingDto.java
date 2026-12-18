package eu.isygoit.dto.data;

import eu.isygoit.enums.ScheduleFindingSeverity;

public record ScheduleFindingDto(String code, ScheduleFindingSeverity severity, String message,
                                 String objectType, String objectId, String objectLabel) {
}
