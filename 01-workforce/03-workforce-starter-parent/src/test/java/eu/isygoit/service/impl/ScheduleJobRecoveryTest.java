package eu.isygoit.service.impl;

import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.model.Schedule;
import eu.isygoit.repository.ScheduleRepository;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.mockito.Mockito.*;

class ScheduleJobRecoveryTest {

    @Test
    void reconcilesEveryPersistedGeneratingScheduleAndRetriesFailuresLater() {
        ScheduleRepository schedules = mock(ScheduleRepository.class);
        ScheduleService scheduleService = mock(ScheduleService.class);
        Schedule first = Schedule.builder().id(10L).tenant("tenant-a").planJobId(100L).build();
        Schedule second = Schedule.builder().id(11L).tenant("tenant-b").planJobId(101L).build();
        when(schedules.findByStatusAndPlanJobIdIsNotNull(ScheduleStatus.GENERATING))
                .thenReturn(List.of(first, second));
        doThrow(new IllegalStateException("Plan Core temporarily unavailable"))
                .when(scheduleService).refreshJob("tenant-a", 10L);
        ScheduleJobRecovery recovery = new ScheduleJobRecovery(schedules, scheduleService);

        recovery.reconcileRunningJobs();

        verify(scheduleService).refreshJob("tenant-a", 10L);
        verify(scheduleService).refreshJob("tenant-b", 11L);
    }
}
