package eu.isygoit.service.impl;

import eu.isygoit.model.Employee;
import eu.isygoit.model.RuleSet;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleAssignment;
import eu.isygoit.model.Site;
import eu.isygoit.remote.plan.PlanJobFeignService;
import eu.isygoit.repository.*;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Hibernate sends inserts before deletes when a transaction is flushed. An import that replaces assignments by new
 * ones for the same task and employee (the normal result of a reoptimisation) would then hit the unique key of the
 * rows it is about to delete. The deletions must reach the database before the new rows are saved.
 */
class ScheduleImportReplacementTest {
    private final ScheduleAssignmentRepository assignments = mock(ScheduleAssignmentRepository.class);

    private ScheduleService service() {
        return new ScheduleService(mock(ScheduleRepository.class), assignments, mock(ScheduleFindingRepository.class),
                mock(SiteRepository.class), mock(RuleSetRepository.class), mock(EmployeeRepository.class),
                mock(CoverageRequirementRepository.class), mock(MachineShiftRequirementRepository.class),
                mock(TeamRepository.class), mock(EmployeeAvailabilityRepository.class),
                mock(EmployeeAvailabilityBlockRepository.class), mock(LeaveRequestRepository.class),
                mock(EmployeeContractRepository.class), mock(WorkforceCalendarEntryRepository.class),
                mock(EmployeePreferenceRepository.class), mock(PlanJobFeignService.class),
                new PlanningRequestBuilder(), 12);
    }

    private Schedule schedule(LocalDate reoptimizationStart) {
        LocalDate day = LocalDate.of(2026, 12, 21);
        Schedule schedule = Schedule.builder().id(2L).tenant("t1")
                .site(Site.builder().id(10L).timezone("UTC").build())
                .ruleSet(RuleSet.builder().id(7L).rules(List.of()).build()).startDate(day).endDate(day).build();
        schedule.setReoptimizationStartDate(reoptimizationStart);
        schedule.setReoptimizationEndDate(reoptimizationStart);
        return schedule;
    }

    private ScheduleAssignment assignment(long id, boolean locked, LocalDate day) {
        return ScheduleAssignment.builder().id(id).locked(locked).workDate(day)
                .employee(Employee.builder().id(4L).build()).build();
    }

    @Test
    void afterAReoptimisationTheReplacedRowsAreDeletedAndFlushedBeforeAnythingIsInserted() {
        LocalDate day = LocalDate.of(2026, 12, 21);
        ScheduleAssignment replaceable = assignment(1L, false, day);
        ScheduleAssignment locked = assignment(2L, true, day);
        when(assignments.findByTenantIgnoreCaseAndScheduleId("t1", 2L)).thenReturn(List.of(replaceable, locked));

        service().deleteReplaceableAssignments("t1", schedule(day));

        InOrder order = inOrder(assignments);
        order.verify(assignments).deleteAll(List.of(replaceable));
        order.verify(assignments).flush();
    }

    @Test
    void aFullRegenerationDeletesTheUnlockedRowsAndFlushesToo() {
        service().deleteReplaceableAssignments("t1", schedule(null));

        InOrder order = inOrder(assignments);
        order.verify(assignments).deleteByTenantIgnoreCaseAndScheduleIdAndLockedFalse("t1", 2L);
        order.verify(assignments).flush();
        verify(assignments, never()).deleteAll(org.mockito.ArgumentMatchers.anyList());
    }
}
