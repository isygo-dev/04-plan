package eu.isygoit.service.impl;

import eu.isygoit.model.Employee;
import eu.isygoit.model.Machine;
import eu.isygoit.model.ScheduleAssignment;
import eu.isygoit.model.Team;
import eu.isygoit.repository.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class ScheduleAssignmentSnapshotTest {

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

    private ScheduleAssignment assignment(Long machineId, Long teamId) {
        return ScheduleAssignment.builder().employee(Employee.builder().id(1L).build())
                .machine(machineId == null ? null : Machine.builder().id(machineId).build())
                .team(teamId == null ? null : Team.builder().id(teamId).build())
                .sourceTaskId("machine-70-2026-09-07-0").build();
    }

    @Test
    void snapshotIncludesMachineAndTeamIdentifiers() {
        String snapshot = service().assignmentSnapshot(assignment(60L, 80L));

        assertTrue(snapshot.contains("60"));
        assertTrue(snapshot.contains("80"));
    }

    @Test
    void snapshotDiffersWhenOnlyTheTeamOrMachineChanges() {
        ScheduleService service = service();

        assertNotEquals(service.assignmentSnapshot(assignment(60L, 80L)),
                service.assignmentSnapshot(assignment(60L, 81L)));
        assertNotEquals(service.assignmentSnapshot(assignment(60L, 80L)),
                service.assignmentSnapshot(assignment(61L, 80L)));
    }
}
