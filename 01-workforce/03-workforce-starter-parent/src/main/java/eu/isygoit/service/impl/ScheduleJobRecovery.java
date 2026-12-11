package eu.isygoit.service.impl;

import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.model.Schedule;
import eu.isygoit.repository.ScheduleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ScheduleJobRecovery {

    private final ScheduleRepository schedules;
    private final ScheduleService scheduleService;

    @Scheduled(fixedDelayString = "${workforce.planning.recovery-poll-ms:30000}",
            initialDelayString = "${workforce.planning.recovery-initial-delay-ms:10000}")
    public void reconcileRunningJobs() {
        for (Schedule schedule : schedules.findByStatusAndPlanJobIdIsNotNull(ScheduleStatus.GENERATING)) {
            try {
                scheduleService.refreshJob(schedule.getTenant(), schedule.getId());
            } catch (RuntimeException exception) {
                log.warn("Failed to reconcile Workforce schedule {} Plan Core job {}; retrying on next poll",
                        schedule.getId(), schedule.getPlanJobId(), exception);
            }
        }
    }
}
