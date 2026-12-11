package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleCreateRequest(Long siteId, Long ruleSetId, LocalDate startDate, LocalDate endDate) {
}
