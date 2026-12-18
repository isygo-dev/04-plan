package eu.isygoit.model;

import java.time.Duration;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Validation and arithmetic of the breaks of a shift. Break times are positioned relative to the shift start so
 * that breaks after midnight of an overnight shift are valid.
 */
public final class ShiftBreakRules {
    private static final int DAY_MINUTES = 24 * 60;

    private ShiftBreakRules() {
    }

    /**
     * Total pause of the shift: the sum of its scheduled breaks, or the legacy unscheduled pause duration when the
     * shift defines no break. Throws {@link IllegalArgumentException} for invalid breaks.
     */
    public static int resolvePauseMinutes(ShiftTemplate shift) {
        List<ShiftBreak> breaks = shift.getBreaks();
        if (breaks == null || breaks.isEmpty()) {
            return shift.getPauseMinutes() == null ? 0 : shift.getPauseMinutes();
        }
        int gross = grossMinutes(shift.getStartTime(), shift.getEndTime());
        int total = 0;
        int previousEnd = -1;
        for (ShiftBreak value : sorted(shift)) {
            if (value == null || value.getStartTime() == null || value.getEndTime() == null) {
                throw new IllegalArgumentException("Every break needs a start and an end time.");
            }
            int duration = minutesBetween(value.getStartTime(), value.getEndTime());
            if (duration <= 0) {
                throw new IllegalArgumentException("A break must end after it starts.");
            }
            int start = minutesBetween(shift.getStartTime(), value.getStartTime());
            int end = start + duration;
            if (end > gross) {
                throw new IllegalArgumentException("Every break must lie inside the shift.");
            }
            if (start < previousEnd) {
                throw new IllegalArgumentException("Breaks must not overlap.");
            }
            previousEnd = end;
            total += duration;
        }
        if (total >= gross) {
            throw new IllegalArgumentException("Pause must be non-negative and shorter than the shift.");
        }
        return total;
    }

    /** The breaks ordered by their position in the shift (after-midnight breaks of overnight shifts come last). */
    public static List<ShiftBreak> sorted(ShiftTemplate shift) {
        List<ShiftBreak> result = new ArrayList<>(shift.getBreaks() == null ? List.of() : shift.getBreaks());
        result.sort(Comparator.comparingInt(value -> value == null || value.getStartTime() == null
                ? Integer.MAX_VALUE : minutesBetween(shift.getStartTime(), value.getStartTime())));
        return result;
    }

    private static int grossMinutes(LocalTime start, LocalTime end) {
        int minutes = minutesBetween(start, end);
        return minutes == 0 ? DAY_MINUTES : minutes;
    }

    private static int minutesBetween(LocalTime from, LocalTime to) {
        int minutes = (int) Duration.between(from, to).toMinutes();
        return minutes < 0 ? minutes + DAY_MINUTES : minutes;
    }
}
