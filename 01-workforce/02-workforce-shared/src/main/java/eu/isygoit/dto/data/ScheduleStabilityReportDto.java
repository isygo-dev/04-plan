package eu.isygoit.dto.data;

import java.util.List;

/**
 * Before/after comparison of the last reoptimization (G9-S3): what stayed, what moved and why.
 * {@code outsideScopeChanged} counts moves of assignments that had to stay fixed (outside the selection, locked,
 * started, with actuals or in the frozen horizon): it must be 0.
 */
public record ScheduleStabilityReportDto(boolean available, int keptTasks, int movedTasks, int outsideScopeChanged,
                                         List<Move> moves) {
    public ScheduleStabilityReportDto {
        moves = moves == null ? List.of() : List.copyOf(moves);
    }

    public static ScheduleStabilityReportDto unavailable() {
        return new ScheduleStabilityReportDto(false, 0, 0, 0, List.of());
    }

    /** {@code reason}: REOPTIMIZED_IN_SCOPE, OUTSIDE_SCOPE_CHANGED, ADDED or REMOVED. */
    public record Move(String taskId, String before, String after, String reason) {
    }
}
