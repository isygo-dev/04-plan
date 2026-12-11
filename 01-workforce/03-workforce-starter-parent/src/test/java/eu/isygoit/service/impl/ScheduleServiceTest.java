package eu.isygoit.service.impl;

import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.ScheduleAssignmentLockRequest;
import eu.isygoit.dto.data.ScheduleAssignmentUpdateRequest;
import eu.isygoit.enums.*;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.*;
import eu.isygoit.remote.plan.PlanJobFeignService;
import eu.isygoit.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;
import java.time.LocalDate;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ScheduleServiceTest {
    private void stubLockedScheduleLookup(ScheduleRepository schedules) {
        when(schedules.findForUpdate(anyString(), anyLong())).thenAnswer(invocation ->
                schedules.findByTenantIgnoreCaseAndId(invocation.getArgument(0), invocation.getArgument(1)));
    }

    @Test
    void preflightBlocksWhenCoverageInputsAreMissing() {
        ScheduleRepository schedules = mock(ScheduleRepository.class);
        stubLockedScheduleLookup(schedules);
        ScheduleAssignmentRepository assignments = mock(ScheduleAssignmentRepository.class);
        ScheduleFindingRepository findings = mock(ScheduleFindingRepository.class);
        SiteRepository sites = mock(SiteRepository.class);
        RuleSetRepository ruleSets = mock(RuleSetRepository.class);
        EmployeeRepository employees = mock(EmployeeRepository.class);
        CoverageRequirementRepository coverage = mock(CoverageRequirementRepository.class);
        EmployeeAvailabilityRepository availabilities = mock(EmployeeAvailabilityRepository.class);
        EmployeeAvailabilityBlockRepository blocks = mock(EmployeeAvailabilityBlockRepository.class);
        LeaveRequestRepository leaves = mock(LeaveRequestRepository.class);
        EmployeeContractRepository contracts = mock(EmployeeContractRepository.class);
        WorkforceCalendarEntryRepository calendar = mock(WorkforceCalendarEntryRepository.class);
        EmployeePreferenceRepository preferences = mock(EmployeePreferenceRepository.class);
        PlanJobFeignService planJobs = mock(PlanJobFeignService.class);
        LocalDate start = LocalDate.of(2026, 9, 7);
        Schedule schedule = Schedule.builder().id(22L).tenant("t1").code("SCH22")
                .site(Site.builder().id(10L).name("Site").timezone("UTC").build())
                .ruleSet(RuleSet.builder().id(7L).name("Rules").rules(List.of()).build())
                .startDate(start).endDate(start.plusDays(6)).status(ScheduleStatus.DRAFT)
                .engine("cp_sat").maxTimeSeconds(30).seed(0L).build();
        when(schedules.findByTenantIgnoreCaseAndId("t1", 22L)).thenReturn(Optional.of(schedule));
        when(coverage.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(employees.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(contracts.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(availabilities.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(blocks.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(leaves.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(calendar.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(preferences.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(assignments.findByTenantIgnoreCaseAndScheduleId("t1", 22L)).thenReturn(List.of());
        when(findings.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        ScheduleService service = new ScheduleService(schedules, assignments, findings, sites, ruleSets, employees,
                coverage, availabilities, blocks, leaves, contracts, calendar, preferences, planJobs,
                new PlanningRequestBuilder(), 12);

        ScheduleDto result = service.preflight("t1", 22L);

        assertTrue(result.findings().stream().anyMatch(value ->
                value.code().equals("NO_COVERAGE_REQUIREMENTS")
                        && value.severity() == ScheduleFindingSeverity.BLOCKING));
        assertTrue(result.findings().stream().anyMatch(value ->
                value.code().equals("NO_GENERATABLE_TASKS")
                        && value.severity() == ScheduleFindingSeverity.BLOCKING));
        verifyNoInteractions(planJobs);
    }

    @Test
    void importedJobIdMakesResultImportIdempotent() {
        ScheduleRepository schedules = mock(ScheduleRepository.class);
        stubLockedScheduleLookup(schedules);
        ScheduleAssignmentRepository assignments = mock(ScheduleAssignmentRepository.class);
        ScheduleFindingRepository findings = mock(ScheduleFindingRepository.class);
        SiteRepository sites = mock(SiteRepository.class);
        RuleSetRepository ruleSets = mock(RuleSetRepository.class);
        EmployeeRepository employees = mock(EmployeeRepository.class);
        CoverageRequirementRepository coverage = mock(CoverageRequirementRepository.class);
        EmployeeAvailabilityRepository availabilities = mock(EmployeeAvailabilityRepository.class);
        EmployeeAvailabilityBlockRepository blocks = mock(EmployeeAvailabilityBlockRepository.class);
        LeaveRequestRepository leaves = mock(LeaveRequestRepository.class);
        EmployeeContractRepository contracts = mock(EmployeeContractRepository.class);
        WorkforceCalendarEntryRepository calendar = mock(WorkforceCalendarEntryRepository.class);
        EmployeePreferenceRepository preferences = mock(EmployeePreferenceRepository.class);
        PlanJobFeignService planJobs = mock(PlanJobFeignService.class);
        Schedule schedule = Schedule.builder().id(22L).tenant("t1").code("SCH22")
                .site(Site.builder().id(10L).name("Site").timezone("UTC").build())
                .ruleSet(RuleSet.builder().id(7L).name("Rules").rules(List.of()).build())
                .startDate(LocalDate.of(2026, 9, 7)).endDate(LocalDate.of(2026, 9, 13))
                .status(ScheduleStatus.GENERATED).engine("cp_sat").maxTimeSeconds(30).seed(0L)
                .planJobId(91L).importedJobIds(new HashSet<>(Set.of(91L))).build();
        when(schedules.findByTenantIgnoreCaseAndId("t1", 22L)).thenReturn(Optional.of(schedule));
        when(findings.findByTenantIgnoreCaseAndScheduleId("t1", 22L)).thenReturn(List.of());
        when(assignments.findByTenantIgnoreCaseAndScheduleId("t1", 22L)).thenReturn(List.of());
        ScheduleService service = new ScheduleService(schedules, assignments, findings, sites, ruleSets, employees,
                coverage, availabilities, blocks, leaves, contracts, calendar, preferences, planJobs,
                new PlanningRequestBuilder(), 12);

        service.importResult("t1", 22L);

        verifyNoInteractions(planJobs);
        verify(assignments, never()).deleteByTenantIgnoreCaseAndScheduleIdAndLockedFalse(anyString(), anyLong());
        verify(assignments, never()).saveAll(anyList());
    }

    @Test
    void rejectsSchedulesLongerThanConfiguredTwelveWeekLimit() {
        SiteRepository sites = mock(SiteRepository.class);
        ScheduleService service = new ScheduleService(mock(ScheduleRepository.class),
                mock(ScheduleAssignmentRepository.class), mock(ScheduleFindingRepository.class), sites,
                mock(RuleSetRepository.class), mock(EmployeeRepository.class), mock(CoverageRequirementRepository.class),
                mock(EmployeeAvailabilityRepository.class), mock(EmployeeAvailabilityBlockRepository.class),
                mock(LeaveRequestRepository.class), mock(EmployeeContractRepository.class),
                mock(WorkforceCalendarEntryRepository.class), mock(EmployeePreferenceRepository.class),
                mock(PlanJobFeignService.class), new PlanningRequestBuilder(), 12);

        assertThrows(BadRequestException.class, () -> service.create("t1",
                new eu.isygoit.dto.data.ScheduleCreateRequest(10L, 7L,
                        LocalDate.of(2026, 1, 1), LocalDate.of(2026, 3, 27))));
        verifyNoInteractions(sites);
    }

    @Test
    void doesNotValidateScheduleWithoutAssignments() {
        ScheduleRepository schedules = mock(ScheduleRepository.class);
        stubLockedScheduleLookup(schedules);
        ScheduleAssignmentRepository assignments = mock(ScheduleAssignmentRepository.class);
        ScheduleFindingRepository findings = mock(ScheduleFindingRepository.class);
        LocalDate day = LocalDate.of(2026, 9, 7);
        Schedule schedule = Schedule.builder().id(22L).tenant("t1").code("SCH22")
                .site(Site.builder().id(10L).name("Site").timezone("UTC").build())
                .ruleSet(RuleSet.builder().id(7L).name("Rules").rules(List.of()).build())
                .startDate(day).endDate(day.plusDays(6)).status(ScheduleStatus.GENERATED)
                .engine("cp_sat").maxTimeSeconds(30).seed(0L).build();
        when(schedules.findByTenantIgnoreCaseAndId("t1", 22L)).thenReturn(Optional.of(schedule));
        when(assignments.findByTenantIgnoreCaseAndScheduleId("t1", 22L)).thenReturn(List.of());
        when(findings.saveAll(anyList())).thenAnswer(invocation -> invocation.getArgument(0));
        ScheduleService service = new ScheduleService(schedules, assignments, findings,
                mock(SiteRepository.class), mock(RuleSetRepository.class), mock(EmployeeRepository.class),
                mock(CoverageRequirementRepository.class), mock(EmployeeAvailabilityRepository.class),
                mock(EmployeeAvailabilityBlockRepository.class), mock(LeaveRequestRepository.class),
                mock(EmployeeContractRepository.class), mock(WorkforceCalendarEntryRepository.class),
                mock(EmployeePreferenceRepository.class), mock(PlanJobFeignService.class),
                new PlanningRequestBuilder(), 12);

        ScheduleDto result = service.validate("t1", 22L);

        assertEquals(ScheduleStatus.GENERATED, result.status());
        assertTrue(result.findings().stream().anyMatch(value -> value.code().equals("NO_ASSIGNMENTS")));
    }

    @Test
    void locksScheduleAssignmentAndKeepsGeneratedOrigin() {
        ScheduleRepository schedules = mock(ScheduleRepository.class);
        stubLockedScheduleLookup(schedules);
        ScheduleAssignmentRepository assignments = mock(ScheduleAssignmentRepository.class);
        ScheduleFindingRepository findings = mock(ScheduleFindingRepository.class);
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Site").timezone("UTC").build();
        Schedule schedule = Schedule.builder().id(22L).tenant("t1").code("SCH22").site(site)
                .ruleSet(RuleSet.builder().id(7L).name("Rules").rules(List.of()).build())
                .startDate(day).endDate(day.plusDays(6)).status(ScheduleStatus.GENERATED).build();
        Employee employee = Employee.builder().id(30L).code("EMP30").firstName("Alex").lastName("Worker").build();
        Position position = Position.builder().id(40L).name("Care").build();
        ShiftTemplate shift = ShiftTemplate.builder().id(50L).name("Day").build();
        ScheduleAssignment assignment = ScheduleAssignment.builder().id(60L).schedule(schedule)
                .employee(employee).position(position).shiftTemplate(shift).workDate(day)
                .startAt(Instant.parse("2026-09-07T08:00:00Z"))
                .endAt(Instant.parse("2026-09-07T16:00:00Z")).sourceJobId(91L)
                .sourceTaskId("coverage-1-2026-09-07-0").locked(false).build();
        when(schedules.findByTenantIgnoreCaseAndId("t1", 22L)).thenReturn(Optional.of(schedule));
        when(assignments.findByTenantIgnoreCaseAndScheduleId("t1", 22L)).thenReturn(List.of(assignment));
        when(findings.findByTenantIgnoreCaseAndScheduleId("t1", 22L)).thenReturn(List.of());
        ScheduleService service = new ScheduleService(schedules, assignments, findings,
                mock(SiteRepository.class), mock(RuleSetRepository.class), mock(EmployeeRepository.class),
                mock(CoverageRequirementRepository.class), mock(EmployeeAvailabilityRepository.class),
                mock(EmployeeAvailabilityBlockRepository.class), mock(LeaveRequestRepository.class),
                mock(EmployeeContractRepository.class), mock(WorkforceCalendarEntryRepository.class),
                mock(EmployeePreferenceRepository.class), mock(PlanJobFeignService.class),
                new PlanningRequestBuilder(), 12);

        ScheduleDto result = service.updateAssignmentLock("t1", 22L, 60L,
                new ScheduleAssignmentLockRequest(true));

        assertTrue(result.assignments().get(0).locked());
        assertEquals(ScheduleAssignmentOrigin.SOLVER, result.assignments().get(0).origin());
        verify(assignments).save(assignment);
    }

    @Test
    void manuallyReassignsAnUnlockedAssignmentAfterIndependentValidation() {
        ScheduleRepository schedules = mock(ScheduleRepository.class);
        stubLockedScheduleLookup(schedules);
        ScheduleAssignmentRepository assignments = mock(ScheduleAssignmentRepository.class);
        ScheduleFindingRepository findings = mock(ScheduleFindingRepository.class);
        EmployeeRepository employees = mock(EmployeeRepository.class);
        CoverageRequirementRepository coverage = mock(CoverageRequirementRepository.class);
        EmployeeAvailabilityRepository availabilities = mock(EmployeeAvailabilityRepository.class);
        EmployeeAvailabilityBlockRepository blocks = mock(EmployeeAvailabilityBlockRepository.class);
        LeaveRequestRepository leaves = mock(LeaveRequestRepository.class);
        EmployeeContractRepository contracts = mock(EmployeeContractRepository.class);
        WorkforceCalendarEntryRepository calendar = mock(WorkforceCalendarEntryRepository.class);
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Site").timezone("UTC").build();
        Schedule schedule = Schedule.builder().id(22L).tenant("t1").code("SCH22").site(site)
                .ruleSet(RuleSet.builder().id(7L).name("Rules").rules(List.of()).build())
                .startDate(day).endDate(day.plusDays(6)).status(ScheduleStatus.GENERATED).build();
        Employee previous = Employee.builder().id(30L).code("EMP30").site(site)
                .firstName("Alex").lastName("Worker").status(IEnumEmployeeStatus.Types.ACTIVE)
                .entryDate(day).build();
        Employee replacement = Employee.builder().id(31L).code("EMP31").site(site)
                .firstName("Sam").lastName("Worker").status(IEnumEmployeeStatus.Types.ACTIVE)
                .entryDate(day).build();
        Position position = Position.builder().id(40L).name("Care").site(site).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(50L).name("Day").site(site)
                .startTime(java.time.LocalTime.of(8, 0)).endTime(java.time.LocalTime.of(16, 0))
                .pauseMinutes(0).build();
        ScheduleAssignment assignment = ScheduleAssignment.builder().id(60L).schedule(schedule)
                .employee(previous).position(position).shiftTemplate(shift).workDate(day)
                .startAt(Instant.parse("2026-09-07T08:00:00Z"))
                .endAt(Instant.parse("2026-09-07T16:00:00Z")).sourceJobId(91L)
                .sourceTaskId("coverage-1-2026-09-07-0").locked(false).build();
        CoverageRequirement requirement = CoverageRequirement.builder().id(1L).site(site).position(position)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).startDate(day).endDate(day.plusDays(6))
                .minimum(0).target(1).maximum(1).active(true).build();
        when(schedules.findByTenantIgnoreCaseAndId("t1", 22L)).thenReturn(Optional.of(schedule));
        when(assignments.findByTenantIgnoreCaseAndScheduleId("t1", 22L)).thenReturn(List.of(assignment));
        when(employees.findByTenantIgnoreCaseAndId("t1", 31L)).thenReturn(Optional.of(replacement));
        when(employees.findByTenantIgnoreCase("t1")).thenReturn(List.of(previous, replacement));
        when(contracts.findByTenantIgnoreCase("t1")).thenReturn(List.of(
                EmployeeContract.builder().employee(previous).active(true).startDate(day).build(),
                EmployeeContract.builder().employee(replacement).active(true).startDate(day).build()));
        when(coverage.findByTenantIgnoreCase("t1")).thenReturn(List.of(requirement));
        when(availabilities.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(blocks.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(leaves.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(calendar.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(findings.findByTenantIgnoreCaseAndScheduleId("t1", 22L)).thenReturn(List.of());
        ScheduleService service = new ScheduleService(schedules, assignments, findings,
                mock(SiteRepository.class), mock(RuleSetRepository.class), employees, coverage, availabilities,
                blocks, leaves, contracts, calendar, mock(EmployeePreferenceRepository.class),
                mock(PlanJobFeignService.class), new PlanningRequestBuilder(), 12);

        ScheduleDto result = service.updateAssignment("t1", 22L, 60L,
                new ScheduleAssignmentUpdateRequest(31L));

        assertEquals(31L, result.assignments().get(0).employeeId());
        assertEquals(ScheduleAssignmentOrigin.MANUAL, result.assignments().get(0).origin());
        assertEquals(480, result.assignments().get(0).paidMinutes());
        assertEquals(ScheduleStatus.GENERATED, result.status());
        verify(assignments).save(assignment);

        result = service.updateAssignment("t1", 22L, 60L,
                new ScheduleAssignmentUpdateRequest(null, day.plusDays(1)));

        assertEquals(day.plusDays(1), result.assignments().get(0).workDate());
        assertEquals(Instant.parse("2026-09-08T08:00:00Z"), result.assignments().get(0).startAt());
        assertEquals("coverage-1-2026-09-08-0", assignment.getSourceTaskId());
        assertEquals(ScheduleAssignmentOrigin.MANUAL, result.assignments().get(0).origin());
    }

    @Test
    void swapsUnlockedAssignmentsAfterIndependentValidation() {
        ScheduleRepository schedules = mock(ScheduleRepository.class);
        stubLockedScheduleLookup(schedules);
        ScheduleAssignmentRepository assignments = mock(ScheduleAssignmentRepository.class);
        ScheduleFindingRepository findings = mock(ScheduleFindingRepository.class);
        EmployeeRepository employees = mock(EmployeeRepository.class);
        CoverageRequirementRepository coverage = mock(CoverageRequirementRepository.class);
        EmployeeAvailabilityRepository availabilities = mock(EmployeeAvailabilityRepository.class);
        EmployeeAvailabilityBlockRepository blocks = mock(EmployeeAvailabilityBlockRepository.class);
        LeaveRequestRepository leaves = mock(LeaveRequestRepository.class);
        EmployeeContractRepository contracts = mock(EmployeeContractRepository.class);
        WorkforceCalendarEntryRepository calendar = mock(WorkforceCalendarEntryRepository.class);
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Site").timezone("UTC").build();
        Schedule schedule = Schedule.builder().id(22L).tenant("t1").code("SCH22").site(site)
                .ruleSet(RuleSet.builder().id(7L).name("Rules").rules(List.of()).build())
                .startDate(day).endDate(day.plusDays(6)).status(ScheduleStatus.GENERATED).build();
        Employee first = Employee.builder().id(30L).code("EMP30").site(site)
                .firstName("Alex").lastName("Worker").status(IEnumEmployeeStatus.Types.ACTIVE)
                .entryDate(day).build();
        Employee second = Employee.builder().id(31L).code("EMP31").site(site)
                .firstName("Sam").lastName("Worker").status(IEnumEmployeeStatus.Types.ACTIVE)
                .entryDate(day).build();
        Position position = Position.builder().id(40L).name("Care").site(site).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(50L).name("Day").site(site)
                .startTime(java.time.LocalTime.of(8, 0)).endTime(java.time.LocalTime.of(16, 0))
                .pauseMinutes(0).build();
        ScheduleAssignment firstAssignment = ScheduleAssignment.builder().id(60L).schedule(schedule)
                .employee(first).position(position).shiftTemplate(shift).workDate(day)
                .startAt(Instant.parse("2026-09-07T08:00:00Z"))
                .endAt(Instant.parse("2026-09-07T16:00:00Z")).sourceJobId(91L)
                .sourceTaskId("coverage-1-2026-09-07-0").locked(false).build();
        ScheduleAssignment secondAssignment = ScheduleAssignment.builder().id(61L).schedule(schedule)
                .employee(second).position(position).shiftTemplate(shift).workDate(day.plusDays(1))
                .startAt(Instant.parse("2026-09-08T08:00:00Z"))
                .endAt(Instant.parse("2026-09-08T16:00:00Z")).sourceJobId(91L)
                .sourceTaskId("coverage-1-2026-09-08-0").locked(false).build();
        CoverageRequirement requirement = CoverageRequirement.builder().id(1L).site(site).position(position)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).startDate(day).endDate(day.plusDays(6))
                .minimum(0).target(1).maximum(1).active(true).build();
        List<ScheduleAssignment> currentAssignments = new ArrayList<>(List.of(firstAssignment, secondAssignment));
        when(schedules.findByTenantIgnoreCaseAndId("t1", 22L)).thenReturn(Optional.of(schedule));
        when(assignments.findByTenantIgnoreCaseAndScheduleId("t1", 22L)).thenReturn(currentAssignments);
        when(employees.findByTenantIgnoreCase("t1")).thenReturn(List.of(first, second));
        when(contracts.findByTenantIgnoreCase("t1")).thenReturn(List.of(
                EmployeeContract.builder().employee(first).active(true).startDate(day).build(),
                EmployeeContract.builder().employee(second).active(true).startDate(day).build()));
        when(coverage.findByTenantIgnoreCase("t1")).thenReturn(List.of(requirement));
        when(availabilities.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(blocks.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(leaves.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(calendar.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(findings.findByTenantIgnoreCaseAndScheduleId("t1", 22L)).thenReturn(List.of());
        ScheduleService service = new ScheduleService(schedules, assignments, findings,
                mock(SiteRepository.class), mock(RuleSetRepository.class), employees, coverage, availabilities,
                blocks, leaves, contracts, calendar, mock(EmployeePreferenceRepository.class),
                mock(PlanJobFeignService.class), new PlanningRequestBuilder(), 12);

        service.swapAssignments("t1", 22L, 60L, 61L);

        assertEquals(31L, firstAssignment.getEmployee().getId());
        assertEquals(30L, secondAssignment.getEmployee().getId());
        assertEquals(ScheduleAssignmentOrigin.MANUAL, firstAssignment.getOrigin());
        assertEquals(ScheduleAssignmentOrigin.MANUAL, secondAssignment.getOrigin());
        verify(assignments).saveAll(anyList());
    }

    @Test
    void preventsDeletingAnAssignmentThatWouldBreakMinimumCoverage() {
        ScheduleRepository schedules = mock(ScheduleRepository.class);
        stubLockedScheduleLookup(schedules);
        ScheduleAssignmentRepository assignments = mock(ScheduleAssignmentRepository.class);
        ScheduleFindingRepository findings = mock(ScheduleFindingRepository.class);
        EmployeeRepository employees = mock(EmployeeRepository.class);
        CoverageRequirementRepository coverage = mock(CoverageRequirementRepository.class);
        EmployeeAvailabilityRepository availabilities = mock(EmployeeAvailabilityRepository.class);
        EmployeeAvailabilityBlockRepository blocks = mock(EmployeeAvailabilityBlockRepository.class);
        LeaveRequestRepository leaves = mock(LeaveRequestRepository.class);
        EmployeeContractRepository contracts = mock(EmployeeContractRepository.class);
        WorkforceCalendarEntryRepository calendar = mock(WorkforceCalendarEntryRepository.class);
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).name("Site").timezone("UTC").build();
        Schedule schedule = Schedule.builder().id(22L).tenant("t1").code("SCH22").site(site)
                .ruleSet(RuleSet.builder().id(7L).name("Rules").rules(List.of()).build())
                .startDate(day).endDate(day.plusDays(6)).status(ScheduleStatus.GENERATED).build();
        Employee employee = Employee.builder().id(30L).code("EMP30").site(site)
                .firstName("Alex").lastName("Worker").status(IEnumEmployeeStatus.Types.ACTIVE)
                .entryDate(day).build();
        Position position = Position.builder().id(40L).name("Care").site(site).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(50L).name("Day").site(site)
                .startTime(java.time.LocalTime.of(8, 0)).endTime(java.time.LocalTime.of(16, 0))
                .pauseMinutes(0).build();
        ScheduleAssignment assignment = ScheduleAssignment.builder().id(60L).schedule(schedule)
                .employee(employee).position(position).shiftTemplate(shift).workDate(day)
                .startAt(Instant.parse("2026-09-07T08:00:00Z"))
                .endAt(Instant.parse("2026-09-07T16:00:00Z")).sourceJobId(91L)
                .sourceTaskId("coverage-1-2026-09-07-0").locked(false).build();
        List<ScheduleAssignment> currentAssignments = new ArrayList<>(List.of(assignment));
        CoverageRequirement requirement = CoverageRequirement.builder().id(1L).site(site).position(position)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).startDate(day).endDate(day.plusDays(6))
                .minimum(1).target(1).maximum(1).active(true).build();
        when(schedules.findByTenantIgnoreCaseAndId("t1", 22L)).thenReturn(Optional.of(schedule));
        when(assignments.findByTenantIgnoreCaseAndScheduleId("t1", 22L)).thenReturn(currentAssignments);
        doAnswer(invocation -> {
            currentAssignments.remove(invocation.getArgument(0));
            return null;
        }).when(assignments).delete(assignment);
        when(employees.findByTenantIgnoreCase("t1")).thenReturn(List.of(employee));
        when(contracts.findByTenantIgnoreCase("t1")).thenReturn(List.of(
                EmployeeContract.builder().employee(employee).active(true).startDate(day).build()));
        when(coverage.findByTenantIgnoreCase("t1")).thenReturn(List.of(requirement));
        when(availabilities.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(blocks.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(leaves.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(calendar.findByTenantIgnoreCase("t1")).thenReturn(List.of());
        when(findings.findByTenantIgnoreCaseAndScheduleId("t1", 22L)).thenReturn(List.of());
        ScheduleService service = new ScheduleService(schedules, assignments, findings,
                mock(SiteRepository.class), mock(RuleSetRepository.class), employees, coverage,
                availabilities, blocks, leaves, contracts, calendar, mock(EmployeePreferenceRepository.class),
                mock(PlanJobFeignService.class), new PlanningRequestBuilder(), 12);

        assertThrows(BadRequestException.class, () -> service.deleteAssignment("t1", 22L, 60L));

        verify(assignments, never()).delete(assignment);
        requirement.setMinimum(0);
        ScheduleDto result = service.deleteAssignment("t1", 22L, 60L);

        assertTrue(result.assignments().isEmpty());
        verify(assignments).delete(assignment);
    }
}
