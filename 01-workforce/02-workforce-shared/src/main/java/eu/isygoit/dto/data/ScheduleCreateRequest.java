package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleCreateRequest(Long siteId, Long ruleSetId, LocalDate startDate, LocalDate endDate,
                                    Boolean includeProduction) {

    /** Request without production (the schedule is built as before); kept for existing callers. */
    public ScheduleCreateRequest(Long siteId, Long ruleSetId, LocalDate startDate, LocalDate endDate) {
        this(siteId, ruleSetId, startDate, endDate, null);
    }
}
