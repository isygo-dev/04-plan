package eu.isygoit.service.impl;

import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.ScheduleOptionsDto;
import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.enums.ScheduleFindingSeverity;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.model.*;
import eu.isygoit.remote.plan.PlanJobFeignService;
import eu.isygoit.repository.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ScheduleUncoveredNeedsTest {
    private final ScheduleRepository schedules = mock(ScheduleRepository.class);
    private final MachineShiftRequirementRepository machineRequirements =
            mock(MachineShiftRequirementRepository.class);
    private final ScheduleFindingRepository findings = mock(ScheduleFindingRepository.class);

    private ScheduleService service() {
        when(schedules.findForUpdate(anyString(), anyLong())).thenAnswer(invocation ->
                schedules.findByTenantIgnoreCaseAndId(invocation.getArgument(0), invocation.getArgument(1)));
        when(schedules.save(org.mockito.ArgumentMatchers.any(Schedule.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(findings.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        ScheduleAssignmentRepository assignments = mock(ScheduleAssignmentRepository.class);
        when(assignments.findByTenantIgnoreCaseAndScheduleId(anyString(), anyLong())).thenReturn(List.of());
        EmployeeRepository employees = mock(EmployeeRepository.class);
        CoverageRequirementRepository coverage = mock(CoverageRequirementRepository.class);
        EmployeeAvailabilityRepository availabilities = mock(EmployeeAvailabilityRepository.class);
        EmployeeAvailabilityBlockRepository blocks = mock(EmployeeAvailabilityBlockRepository.class);
        LeaveRequestRepository leaves = mock(LeaveRequestRepository.class);
        EmployeeContractRepository contracts = mock(EmployeeContractRepository.class);
        WorkforceCalendarEntryRepository calendar = mock(WorkforceCalendarEntryRepository.class);
        EmployeePreferenceRepository preferences = mock(EmployeePreferenceRepository.class);
        TeamRepository teams = mock(TeamRepository.class);
        when(employees.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(coverage.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(availabilities.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(blocks.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(leaves.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(contracts.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(calendar.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(preferences.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(teams.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        return new ScheduleService(schedules, assignments, findings, mock(SiteRepository.class),
                mock(RuleSetRepository.class), employees, coverage, machineRequirements, teams, availabilities,
                blocks, leaves, contracts, calendar, preferences, mock(PlanJobFeignService.class),
                new PlanningRequestBuilder(), 12);
    }

    private Schedule schedule(boolean allowUncoveredNeeds) {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Site").timezone("UTC").build();
        Schedule schedule = Schedule.builder().id(22L).tenant("t1").code("SCH22").site(site)
                .ruleSet(RuleSet.builder().id(7L).name("Rules").rules(List.of()).build())
                .startDate(day).endDate(day).status(ScheduleStatus.DRAFT).engine("cp_sat")
                .maxTimeSeconds(30).seed(0L).allowUncoveredNeeds(allowUncoveredNeeds).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(50L).site(site).name("Day").active(true)
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        Machine machine = Machine.builder().id(60L).site(site).active(true).code("M1").name("Press").build();
        MachineShiftRequirement requirement = MachineShiftRequirement.builder().id(70L).tenant("t1")
                .machine(machine).shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY)
                .operatorCount(1).active(true).build();
        when(schedules.findByTenantIgnoreCaseAndId("t1", 22L)).thenReturn(Optional.of(schedule));
        when(machineRequirements.findByTenantIgnoreCase("t1")).thenReturn(List.of(requirement));
        return schedule;
    }

    private ScheduleFindingSeverity noTeamSeverity(ScheduleDto result) {
        return result.findings().stream().filter(value -> value.code().equals("NO_TEAM_AVAILABLE"))
                .findFirst().orElseThrow().severity();
    }

    @Test
    void uncoverableMachineNeedBlocksPreflightByDefault() {
        schedule(false);

        assertEquals(ScheduleFindingSeverity.BLOCKING, noTeamSeverity(service().preflight("t1", 22L)));
    }

    @Test
    void uncoverableMachineNeedIsOnlyAWarningWhenUncoveredNeedsAreAllowed() {
        schedule(true);

        assertEquals(ScheduleFindingSeverity.WARNING, noTeamSeverity(service().preflight("t1", 22L)));
    }

    @Test
    void updateOptionsStoresTheUncoveredNeedsChoice() {
        Schedule schedule = schedule(false);

        ScheduleDto result = service().updateOptions("t1", 22L,
                new ScheduleOptionsDto("cp_sat", 30, 0L, true));

        assertTrue(schedule.getAllowUncoveredNeeds());
        assertTrue(result.allowUncoveredNeeds());
    }
}
