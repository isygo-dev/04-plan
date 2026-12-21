package eu.isygoit.dto.data;

import java.time.LocalDate;

public record ScheduleCreateRequest(Long siteId, Long ruleSetId, LocalDate startDate, LocalDate endDate,
                                    Boolean includeProduction, Long optimizationProfileId) {

    /** Request without a profile; the tenant default is selected by the service. */
    public ScheduleCreateRequest(Long siteId, Long ruleSetId, LocalDate startDate, LocalDate endDate,
                                 Boolean includeProduction) {
        this(siteId, ruleSetId, startDate, endDate, includeProduction, null);
    }

    /** Request without production (the schedule is built as before); kept for existing callers. */
    public ScheduleCreateRequest(Long siteId, Long ruleSetId, LocalDate startDate, LocalDate endDate) {
        this(siteId, ruleSetId, startDate, endDate, null, null);
    }
}
