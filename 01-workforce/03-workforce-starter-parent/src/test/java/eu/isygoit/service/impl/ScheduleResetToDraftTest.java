package eu.isygoit.service.impl;

import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.RuleSet;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleAssignmentAuditEntry;
import eu.isygoit.model.Site;
import eu.isygoit.remote.plan.PlanJobFeignService;
import eu.isygoit.repository.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScheduleResetToDraftTest {
    private final ScheduleRepository schedules = mock(ScheduleRepository.class);
    private final ScheduleAssignmentRepository assignments = mock(ScheduleAssignmentRepository.class);
    private final ScheduleFindingRepository findings = mock(ScheduleFindingRepository.class);

    private ScheduleService service() {
        when(schedules.findForUpdate(anyString(), anyLong())).thenAnswer(invocation ->
                schedules.findByTenantIgnoreCaseAndId(invocation.getArgument(0), invocation.getArgument(1)));
        when(schedules.save(any(Schedule.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(assignments.findByTenantIgnoreCaseAndScheduleId(anyString(), anyLong())).thenReturn(List.of());
        when(findings.findByTenantIgnoreCaseAndScheduleId(anyString(), anyLong())).thenReturn(List.of());
        return new ScheduleService(schedules, assignments, findings, mock(SiteRepository.class),
                mock(RuleSetRepository.class), mock(EmployeeRepository.class), mock(CoverageRequirementRepository.class),
                mock(MachineShiftRequirementRepository.class), mock(TeamRepository.class),
                mock(EmployeeAvailabilityRepository.class), mock(EmployeeAvailabilityBlockRepository.class),
                mock(LeaveRequestRepository.class), mock(EmployeeContractRepository.class),
                mock(WorkforceCalendarEntryRepository.class), mock(EmployeePreferenceRepository.class),
                mock(PlanJobFeignService.class), new PlanningRequestBuilder(), 12);
    }

    private Schedule schedule(ScheduleStatus status) {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Schedule schedule = Schedule.builder().id(22L).tenant("t1").code("SCH22")
                .site(Site.builder().id(10L).name("Site").timezone("UTC").build())
                .ruleSet(RuleSet.builder().id(7L).name("Rules").rules(List.of()).build())
                .startDate(day).endDate(day).status(status).engine("cp_sat").maxTimeSeconds(30).seed(0L)
                .generationAttempt(3).planJobId(89L).planJobStatus("SUCCEEDED").build();
        Set<Long> imported = new LinkedHashSet<>(List.of(89L));
        schedule.setImportedJobIds(imported);
        schedule.setScenarioJobIds(new LinkedHashSet<>(List.of(89L, 90L)));
        schedule.setAssignmentAudit(new ArrayList<>(List.of(
                new ScheduleAssignmentAuditEntry(1L, "UPDATE", "a", "b", Instant.now()))));
        schedule.setReoptimizationStartDate(day);
        when(schedules.findByTenantIgnoreCaseAndId("t1", 22L)).thenReturn(Optional.of(schedule));
        return schedule;
    }

    @Test
    void aGeneratedScheduleGoesBackToDraftAndForgetsItsResult() {
        Schedule schedule = schedule(ScheduleStatus.GENERATED);

        ScheduleDto result = service().resetToDraft("t1", 22L);

        assertEquals(ScheduleStatus.DRAFT, schedule.getStatus());
        assertEquals(ScheduleStatus.DRAFT, result.status());
        assertNull(schedule.getPlanJobId());
        assertNull(schedule.getPlanJobStatus());
        assertTrue(schedule.getImportedJobIds().isEmpty());
        assertTrue(schedule.getScenarioJobIds().isEmpty());
        assertTrue(schedule.getAssignmentAudit().isEmpty());
        assertNull(schedule.getReoptimizationStartDate());
        verify(assignments).deleteByTenantIgnoreCaseAndScheduleId("t1", 22L);
        verify(findings).deleteByTenantIgnoreCaseAndScheduleId("t1", 22L);
    }

    @Test
    void theGenerationCounterIsKeptSoTheNextRunHasANewReference() {
        Schedule schedule = schedule(ScheduleStatus.VALIDATED);

        service().resetToDraft("t1", 22L);

        assertEquals(3, schedule.getGenerationAttempt());
    }

    @Test
    void onlyGeneratedOrValidatedSchedulesCanBeReset() {
        ScheduleService service = service();
        for (ScheduleStatus status : List.of(ScheduleStatus.DRAFT, ScheduleStatus.GENERATING,
                ScheduleStatus.PUBLISHED)) {
            schedule(status);
            assertThrows(BadRequestException.class, () -> service.resetToDraft("t1", 22L));
        }
        verify(assignments, never()).deleteByTenantIgnoreCaseAndScheduleId(anyString(), anyLong());
    }
}
