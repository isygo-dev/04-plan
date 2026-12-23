package eu.isygoit.dto.data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Critical path of one production order: the chain of production lines (upstream of the order's line) whose runs, if
 * they slip by one shift, delay the delivery. {@code slackShifts} is the margin in shifts (0 or less = critical).
 */
public record ScheduleCriticalPathDto(Long orderId, String orderCode, Long lineId, String lineName,
                                      LocalDate dueDate, LocalDate plannedFinishDate, boolean late,
                                      List<Step> steps) {
    public ScheduleCriticalPathDto {
        steps = steps == null ? List.of() : List.copyOf(steps);
    }

    public record Step(Long lineId, String lineCode, String lineName, LocalDateTime start, LocalDateTime end,
                       long slackShifts, boolean critical) {
    }
}
