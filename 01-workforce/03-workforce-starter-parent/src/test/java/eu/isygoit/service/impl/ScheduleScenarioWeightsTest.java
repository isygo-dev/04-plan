package eu.isygoit.service.impl;

import eu.isygoit.dto.data.ScheduleScenarioRequest;
import eu.isygoit.dto.request.Constraint;
import eu.isygoit.dto.request.ConstraintScope;
import eu.isygoit.dto.request.Objective;
import eu.isygoit.dto.request.PlanningRequest;
import eu.isygoit.repository.*;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class ScheduleScenarioWeightsTest {

    private ScheduleService service() {
        return new ScheduleService(mock(ScheduleRepository.class), mock(ScheduleAssignmentRepository.class),
                mock(ScheduleFindingRepository.class), mock(SiteRepository.class), mock(RuleSetRepository.class),
                mock(EmployeeRepository.class), mock(CoverageRequirementRepository.class),
                mock(MachineShiftRequirementRepository.class), mock(TeamRepository.class),
                mock(EmployeeAvailabilityRepository.class), mock(EmployeeAvailabilityBlockRepository.class),
                mock(LeaveRequestRepository.class), mock(EmployeeContractRepository.class),
                mock(WorkforceCalendarEntryRepository.class), mock(EmployeePreferenceRepository.class),
                mock(eu.isygoit.remote.plan.PlanJobFeignService.class), new PlanningRequestBuilder(), 12);
    }

    private PlanningRequest base() {
        List<Constraint> constraints = List.of(
                new Constraint("contract-overtime-week-1", "max_load_per_period",
                        eu.isygoit.enums.IEnumEnforcement.Types.SOFT, new ConstraintScope("resource", "r1"),
                        Map.of("max", 2400), null, 1, 4),
                new Constraint("contract-hours-week-1", "max_load_per_period",
                        eu.isygoit.enums.IEnumEnforcement.Types.STRICTLY_REQUIRED,
                        new ConstraintScope("resource", "r1"), Map.of("max", 3000), null, 0, null));
        List<Objective> objectives = List.of(
                new Objective("workforce-preference-penalty", "minimize_preference_penalty", 1, 1, null,
                        ConstraintScope.all(), Map.of()),
                new Objective("workforce-load-balance", "minimize_max_normalized_load", 1, 2, null,
                        ConstraintScope.all(), Map.of("metric", "TICKS")));
        return new PlanningRequest(null, null, null, null, null, null, List.of(), List.of(), constraints,
                objectives, null, null);
    }

    @Test
    void overtimeWeightOnlyChangesOvertimeConstraintsAndKeepsHardRules() {
        ScheduleScenarioRequest request = new ScheduleScenarioRequest("s", null, null, null, null, null,
                List.of(), null, 50);

        PlanningRequest result = service().scenarioRequest(base(), request);

        Constraint overtime = result.constraints().stream()
                .filter(c -> c.id().equals("contract-overtime-week-1")).findFirst().orElseThrow();
        Constraint hard = result.constraints().stream()
                .filter(c -> c.id().equals("contract-hours-week-1")).findFirst().orElseThrow();
        assertEquals(50, overtime.weight());
        assertEquals(0, hard.weight());
        assertEquals(eu.isygoit.enums.IEnumEnforcement.Types.STRICTLY_REQUIRED, hard.enforcement());
    }

    @Test
    void scenarioWeightsReplaceBaseObjectivesInsteadOfDuplicatingThem() {
        ScheduleScenarioRequest request = new ScheduleScenarioRequest("s", null, null, 7, 9, null,
                List.of(), null, null);

        PlanningRequest result = service().scenarioRequest(base(), request);

        assertEquals(2, result.objectives().size());
        assertEquals(7, result.objectives().stream()
                .filter(o -> o.id().equals("workforce-preference-penalty")).findFirst().orElseThrow().weight());
        assertEquals(9, result.objectives().stream()
                .filter(o -> o.id().equals("workforce-load-balance")).findFirst().orElseThrow().weight());
    }

    @Test
    void overtimeWeightOutOfRangeIsRejected() {
        ScheduleScenarioRequest request = new ScheduleScenarioRequest("s", null, null, null, null, null,
                List.of(), null, 100_001);

        assertThrows(eu.isygoit.exception.BadRequestException.class,
                () -> service().scenarioRequest(base(), request));
    }
}
