package eu.isygoit.service.impl;

import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.ScheduleOptionsDto;
import eu.isygoit.enums.BreakCoveragePolicy;
import eu.isygoit.enums.BreakLoadMode;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.RuleSet;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.Site;
import eu.isygoit.remote.plan.PlanJobFeignService;
import eu.isygoit.repository.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ScheduleBreakOptionsTest {
    private final ScheduleRepository schedules = mock(ScheduleRepository.class);

    private ScheduleService service() {
        when(schedules.findForUpdate(anyString(), anyLong())).thenAnswer(invocation ->
                schedules.findByTenantIgnoreCaseAndId(invocation.getArgument(0), invocation.getArgument(1)));
        when(schedules.save(any(Schedule.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ScheduleAssignmentRepository assignments = mock(ScheduleAssignmentRepository.class);
        when(assignments.findByTenantIgnoreCaseAndScheduleId(anyString(), anyLong())).thenReturn(List.of());
        ScheduleFindingRepository findings = mock(ScheduleFindingRepository.class);
        when(findings.findByTenantIgnoreCaseAndScheduleId(anyString(), anyLong())).thenReturn(List.of());
        return new ScheduleService(schedules, assignments, findings, mock(SiteRepository.class),
                mock(RuleSetRepository.class), mock(EmployeeRepository.class), mock(CoverageRequirementRepository.class),
                mock(MachineShiftRequirementRepository.class), mock(TeamRepository.class),
                mock(EmployeeAvailabilityRepository.class), mock(EmployeeAvailabilityBlockRepository.class),
                mock(LeaveRequestRepository.class), mock(EmployeeContractRepository.class),
                mock(WorkforceCalendarEntryRepository.class), mock(EmployeePreferenceRepository.class),
                mock(PlanJobFeignService.class), new PlanningRequestBuilder(), 12);
    }

    private Schedule schedule() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Schedule schedule = Schedule.builder().id(22L).tenant("t1").code("SCH22")
                .site(Site.builder().id(10L).name("Site").timezone("UTC").build())
                .ruleSet(RuleSet.builder().id(7L).name("Rules").rules(List.of()).build())
                .startDate(day).endDate(day).status(ScheduleStatus.DRAFT).engine("cp_sat").maxTimeSeconds(30)
                .seed(0L).build();
        when(schedules.findByTenantIgnoreCaseAndId("t1", 22L)).thenReturn(Optional.of(schedule));
        return schedule;
    }

    @Test
    void newSchedulesKeepTheHistoricBreakBehaviourByDefault() {
        Schedule schedule = schedule();

        assertEquals(BreakLoadMode.IGNORE, schedule.getBreakLoadMode());
        assertEquals(BreakCoveragePolicy.MACHINE_STOPS, schedule.getBreakCoveragePolicy());
        assertEquals(30, schedule.getBreakStaggerWindowMinutes());
        assertEquals(50, schedule.getBreakMinPresentPercent());
    }

    @Test
    void updateOptionsStoresEveryBreakSetting() {
        Schedule schedule = schedule();

        ScheduleDto result = service().updateOptions("t1", 22L, new ScheduleOptionsDto("cp_sat", 30, 0L, false,
                BreakLoadMode.SPLIT_BY_PERIOD, BreakCoveragePolicy.STAGGER, 45, 70));

        assertEquals(BreakLoadMode.SPLIT_BY_PERIOD, schedule.getBreakLoadMode());
        assertEquals(BreakCoveragePolicy.STAGGER, schedule.getBreakCoveragePolicy());
        assertEquals(45, schedule.getBreakStaggerWindowMinutes());
        assertEquals(70, schedule.getBreakMinPresentPercent());
        assertEquals(BreakLoadMode.SPLIT_BY_PERIOD, result.breakLoadMode());
        assertEquals(70, result.breakMinPresentPercent());
    }

    @Test
    void nullBreakSettingsLeaveTheCurrentValuesUntouched() {
        Schedule schedule = schedule();
        schedule.setBreakLoadMode(BreakLoadMode.NET_DURATION);

        service().updateOptions("t1", 22L, new ScheduleOptionsDto("cp_sat", 30, 0L, false));

        assertEquals(BreakLoadMode.NET_DURATION, schedule.getBreakLoadMode());
    }

    @Test
    void outOfRangeBreakSettingsAreRejected() {
        schedule();
        ScheduleService service = service();

        assertThrows(BadRequestException.class, () -> service.updateOptions("t1", 22L, new ScheduleOptionsDto(
                "cp_sat", 30, 0L, false, null, null, 181, null)));
        assertThrows(BadRequestException.class, () -> service.updateOptions("t1", 22L, new ScheduleOptionsDto(
                "cp_sat", 30, 0L, false, null, null, null, 101)));
        assertThrows(BadRequestException.class, () -> service.updateOptions("t1", 22L, new ScheduleOptionsDto(
                "cp_sat", 30, 0L, false, null, null, -1, null)));
    }
}
