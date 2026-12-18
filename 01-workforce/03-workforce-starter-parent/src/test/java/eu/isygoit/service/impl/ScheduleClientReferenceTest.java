package eu.isygoit.service.impl;

import eu.isygoit.model.Schedule;
import eu.isygoit.remote.plan.PlanJobFeignService;
import eu.isygoit.repository.*;
import feign.FeignException;
import feign.Request;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

/**
 * Plan Core refuses a client reference that already belongs to another scenario (409). Workforce numbers its
 * references per schedule and attempt, but a job created in Plan Core before a rolled-back Workforce transaction
 * is unknown to the counter: the next attempt number must then be tried instead of failing the generation.
 */
class ScheduleClientReferenceTest {

    private ScheduleService service() {
        return new ScheduleService(mock(ScheduleRepository.class), mock(ScheduleAssignmentRepository.class),
                mock(ScheduleFindingRepository.class), mock(SiteRepository.class), mock(RuleSetRepository.class),
                mock(EmployeeRepository.class), mock(CoverageRequirementRepository.class),
                mock(MachineShiftRequirementRepository.class), mock(TeamRepository.class),
                mock(EmployeeAvailabilityRepository.class), mock(EmployeeAvailabilityBlockRepository.class),
                mock(LeaveRequestRepository.class), mock(EmployeeContractRepository.class),
                mock(WorkforceCalendarEntryRepository.class), mock(EmployeePreferenceRepository.class),
                mock(PlanJobFeignService.class), new PlanningRequestBuilder(), 12);
    }

    private FeignException.Conflict conflict() {
        Request request = Request.create(Request.HttpMethod.POST, "http://plan-service/submit",
                Map.<String, Collection<String>>of(), null, StandardCharsets.UTF_8, null);
        return new FeignException.Conflict("409", request, null, Map.of());
    }

    @Test
    void usesTheNextAttemptNumberWhenTheReferenceIsAlreadyTaken() {
        Schedule schedule = Schedule.builder().id(3L).generationAttempt(2).build();
        AtomicInteger calls = new AtomicInteger();

        String result = service().withFreshReference(schedule, () -> {
            if (calls.incrementAndGet() < 3) {
                throw conflict();
            }
            return "submitted at attempt " + schedule.getGenerationAttempt();
        });

        assertEquals("submitted at attempt 5", result);
        assertEquals(5, schedule.getGenerationAttempt());
    }

    @Test
    void aFirstSuccessfulSubmissionUsesTheNextAttemptOnlyOnce() {
        Schedule schedule = Schedule.builder().id(3L).generationAttempt(2).build();

        service().withFreshReference(schedule, () -> "ok");

        assertEquals(3, schedule.getGenerationAttempt());
    }

    @Test
    void givesUpAfterABoundedNumberOfConflicts() {
        Schedule schedule = Schedule.builder().id(3L).generationAttempt(0).build();
        AtomicInteger calls = new AtomicInteger();

        assertThrows(FeignException.Conflict.class, () -> service().withFreshReference(schedule, () -> {
            calls.incrementAndGet();
            throw conflict();
        }));

        assertEquals(ScheduleService.MAX_REFERENCE_ATTEMPTS, calls.get());
    }

    @Test
    void otherErrorsAreNotRetried() {
        Schedule schedule = Schedule.builder().id(3L).generationAttempt(0).build();
        AtomicInteger calls = new AtomicInteger();

        assertThrows(IllegalStateException.class, () -> service().withFreshReference(schedule, () -> {
            calls.incrementAndGet();
            throw new IllegalStateException("boom");
        }));

        assertEquals(1, calls.get());
    }
}
