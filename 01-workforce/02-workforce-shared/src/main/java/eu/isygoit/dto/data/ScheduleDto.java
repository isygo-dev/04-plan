package eu.isygoit.dto.data;

import eu.isygoit.enums.ScheduleStatus;
import java.time.LocalDate;
import java.util.List;

public record ScheduleDto(Long id, String code, Long siteId, String siteName, Long ruleSetId, String ruleSetName,
                          LocalDate startDate, LocalDate endDate, ScheduleStatus status, String engine,
                          Integer maxTimeSeconds, Long seed, Long planJobId, String planJobStatus,
                          List<ScheduleFindingDto> findings, List<ScheduleAssignmentDto> assignments,
                          List<Long> scenarioJobIds, Boolean allowUncoveredNeeds,
                          String siteTimezone) {
    public ScheduleDto {
        findings = findings == null ? List.of() : List.copyOf(findings);
        assignments = assignments == null ? List.of() : List.copyOf(assignments);
        scenarioJobIds = scenarioJobIds == null ? List.of() : List.copyOf(scenarioJobIds);
    }
}
