package eu.isygoit.dto.data;

import java.time.Instant;

/**
 * One past calculation of a schedule.
 *
 * @param status       Plan Core job status, {@code null} when Plan Core no longer knows the job
 * @param resultStatus solver status of the result, {@code null} without a result
 * @param current      whether this is the calculation the schedule currently points to
 * @param importable   whether it can be imported in the present state of the schedule
 */
public record ScheduleCalculationDto(Long jobId, String kind, String label, Instant submittedAt,
                                     Instant completedAt, String status, String resultStatus, boolean current,
                                     Instant importedAt, boolean importable) {
}
