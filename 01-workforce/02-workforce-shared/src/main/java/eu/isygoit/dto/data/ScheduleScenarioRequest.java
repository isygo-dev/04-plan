package eu.isygoit.dto.data;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import eu.isygoit.enums.WorkforceRuleType;

import java.util.List;

public record ScheduleScenarioRequest(@NotBlank @Size(max = 100) String name,
                                      Integer maxTimeSeconds, Long seed,
                                      Integer preferencePenaltyWeight, Integer loadBalanceWeight,
                                      Integer planStabilityWeight, List<WorkforceRuleType> relaxedRuleTypes,
                                      Integer relaxationPenaltyWeight, Integer overtimeWeight,
                                      ScheduleWhatIfDto whatIf) {
    public ScheduleScenarioRequest {
        relaxedRuleTypes = relaxedRuleTypes == null ? List.of() : List.copyOf(relaxedRuleTypes);
    }

    /** Scenario without what-if modifications (same demand and resources as the published schedule). */
    public ScheduleScenarioRequest(String name, Integer maxTimeSeconds, Long seed, Integer preferencePenaltyWeight,
                                   Integer loadBalanceWeight, Integer planStabilityWeight,
                                   List<WorkforceRuleType> relaxedRuleTypes, Integer relaxationPenaltyWeight,
                                   Integer overtimeWeight) {
        this(name, maxTimeSeconds, seed, preferencePenaltyWeight, loadBalanceWeight, planStabilityWeight,
                relaxedRuleTypes, relaxationPenaltyWeight, overtimeWeight, null);
    }
}
