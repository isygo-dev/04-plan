package eu.isygoit.dto.data;

import eu.isygoit.enums.BreakCoveragePolicy;
import eu.isygoit.enums.BreakLoadMode;
import eu.isygoit.enums.ScheduleStatus;
import java.time.LocalDate;
import java.util.List;

public record ScheduleDto(Long id, String code, Long siteId, String siteName, Long ruleSetId, String ruleSetName,
                          LocalDate startDate, LocalDate endDate, ScheduleStatus status, String engine,
                          Integer maxTimeSeconds, Long seed, Long planJobId, String planJobStatus,
                          List<ScheduleFindingDto> findings, List<ScheduleAssignmentDto> assignments,
                          List<Long> scenarioJobIds, Boolean allowUncoveredNeeds,
                          String siteTimezone, BreakLoadMode breakLoadMode, BreakCoveragePolicy breakCoveragePolicy,
                          Integer breakStaggerWindowMinutes, Integer breakMinPresentPercent,
                          Boolean includeProduction) {
    public ScheduleDto {
        findings = findings == null ? List.of() : List.copyOf(findings);
        assignments = assignments == null ? List.of() : List.copyOf(assignments);
        scenarioJobIds = scenarioJobIds == null ? List.of() : List.copyOf(scenarioJobIds);
        breakLoadMode = breakLoadMode == null ? BreakLoadMode.IGNORE : breakLoadMode;
        breakCoveragePolicy = breakCoveragePolicy == null ? BreakCoveragePolicy.MACHINE_STOPS : breakCoveragePolicy;
        breakStaggerWindowMinutes = breakStaggerWindowMinutes == null ? 30 : breakStaggerWindowMinutes;
        breakMinPresentPercent = breakMinPresentPercent == null ? 50 : breakMinPresentPercent;
        includeProduction = Boolean.TRUE.equals(includeProduction);
    }

    /** Schedule without the production flag (false); kept for existing callers. */
    public ScheduleDto(Long id, String code, Long siteId, String siteName, Long ruleSetId, String ruleSetName,
                       LocalDate startDate, LocalDate endDate, ScheduleStatus status, String engine,
                       Integer maxTimeSeconds, Long seed, Long planJobId, String planJobStatus,
                       List<ScheduleFindingDto> findings, List<ScheduleAssignmentDto> assignments,
                       List<Long> scenarioJobIds, Boolean allowUncoveredNeeds, String siteTimezone,
                       BreakLoadMode breakLoadMode, BreakCoveragePolicy breakCoveragePolicy,
                       Integer breakStaggerWindowMinutes, Integer breakMinPresentPercent) {
        this(id, code, siteId, siteName, ruleSetId, ruleSetName, startDate, endDate, status, engine, maxTimeSeconds,
                seed, planJobId, planJobStatus, findings, assignments, scenarioJobIds, allowUncoveredNeeds,
                siteTimezone, breakLoadMode, breakCoveragePolicy, breakStaggerWindowMinutes,
                breakMinPresentPercent, false);
    }

    /** Schedule without break settings (defaults apply); kept for existing callers. */
    public ScheduleDto(Long id, String code, Long siteId, String siteName, Long ruleSetId, String ruleSetName,
                       LocalDate startDate, LocalDate endDate, ScheduleStatus status, String engine,
                       Integer maxTimeSeconds, Long seed, Long planJobId, String planJobStatus,
                       List<ScheduleFindingDto> findings, List<ScheduleAssignmentDto> assignments,
                       List<Long> scenarioJobIds, Boolean allowUncoveredNeeds, String siteTimezone) {
        this(id, code, siteId, siteName, ruleSetId, ruleSetName, startDate, endDate, status, engine, maxTimeSeconds,
                seed, planJobId, planJobStatus, findings, assignments, scenarioJobIds, allowUncoveredNeeds,
                siteTimezone, null, null, null, null);
    }
}
