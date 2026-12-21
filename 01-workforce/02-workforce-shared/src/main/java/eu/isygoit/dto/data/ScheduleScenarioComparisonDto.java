package eu.isygoit.dto.data;

import eu.isygoit.dto.response.ScenarioComparison;

public record ScheduleScenarioComparisonDto(ScenarioComparison assignmentComparison,
                                            ScenarioMetrics left, ScenarioMetrics right) {

    public record ScenarioMetrics(Long jobId, double estimatedCost, long lateOrders,
                                  long cumulativeLateDays, long objectivesAchieved,
                                  long objectivesTotal, int assignmentChanges) {
    }
}
