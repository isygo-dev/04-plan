package eu.isygoit.service.impl;

import eu.isygoit.model.ShiftBreakRules;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * Machine coverage while operators are on break (level 3): finds the periods in which too few operators of a
 * machine shift are at the machine, and staggers the breaks of the operators to avoid them. Pure functions.
 */
final class BreakCoverage {

    /** A time window [from, to). */
    record Window(Instant from, Instant to) {
    }

    /** One operator of a machine shift: the shift window and the break windows resolved on the date. */
    record Operator(Instant shiftStart, Instant shiftEnd, List<Window> breaks) {
    }

    /** A period where {@code present} operators are at the machine while {@code required} are needed. */
    record Gap(Instant from, Instant to, int present, int required) {
    }

    private BreakCoverage() {
    }

    /** Operators that must stay present: the share rounded up, at least one when a share is required. */
    static int requiredPresent(int operators, int minPresentPercent) {
        if (operators <= 0 || minPresentPercent <= 0) {
            return 0;
        }
        int required = (int) Math.ceil(operators * minPresentPercent / 100.0);
        return Math.max(1, Math.min(operators, required));
    }

    /** The periods where fewer than the required share of the operators are at the machine, merged and ordered. */
    static List<Gap> gaps(List<Operator> operators, int minPresentPercent) {
        List<Gap> result = new ArrayList<>();
        int required = requiredPresent(operators.size(), minPresentPercent);
        if (required == 0) {
            return result;
        }
        TreeSet<Instant> boundaries = new TreeSet<>();
        for (Operator operator : operators) {
            boundaries.add(operator.shiftStart());
            boundaries.add(operator.shiftEnd());
            operator.breaks().forEach(value -> {
                boundaries.add(value.from());
                boundaries.add(value.to());
            });
        }
        List<Instant> points = new ArrayList<>(boundaries);
        for (int i = 0; i + 1 < points.size(); i++) {
            Instant from = points.get(i);
            Instant to = points.get(i + 1);
            int onShift = 0;
            int present = 0;
            for (Operator operator : operators) {
                if (!from.isBefore(operator.shiftStart()) && from.isBefore(operator.shiftEnd())) {
                    onShift++;
                    boolean onBreak = operator.breaks().stream()
                            .anyMatch(value -> !from.isBefore(value.from()) && from.isBefore(value.to()));
                    if (!onBreak) {
                        present++;
                    }
                }
            }
            if (onShift == 0 || present >= required) {
                continue;
            }
            Gap last = result.isEmpty() ? null : result.get(result.size() - 1);
            if (last != null && last.to().equals(from) && last.present() == present && last.required() == required) {
                result.set(result.size() - 1, new Gap(last.from(), to, present, required));
            } else {
                result.add(new Gap(from, to, present, required));
            }
        }
        return result;
    }

    /**
     * Break offsets (minutes, negative = earlier) for the operators of one machine shift, in operator order.
     * At most {@code operators - required} operators are allowed to be away at the same time, so the operators are
     * split into groups of that size and the groups' breaks are spread over {@code [-window, +window]}. Offsets are
     * clamped so that every break stays inside the shift. Returns zeros when nobody can leave (one operator, or all
     * must stay present).
     */
    static List<Integer> staggerOffsets(List<ShiftBreakRules.Span> spans, int grossMinutes, int operatorCount,
                                        int windowMinutes, int minPresentPercent) {
        List<Integer> offsets = new ArrayList<>();
        int maxAbsent = operatorCount - requiredPresent(operatorCount, minPresentPercent);
        if (operatorCount <= 0 || maxAbsent <= 0 || spans.isEmpty() || windowMinutes <= 0) {
            for (int i = 0; i < operatorCount; i++) {
                offsets.add(0);
            }
            return offsets;
        }
        int groups = (int) Math.ceil(operatorCount / (double) maxAbsent);
        int earliest = spans.stream().mapToInt(ShiftBreakRules.Span::offsetMinutes).min().orElse(0);
        int latestEnd = spans.stream().mapToInt(span -> span.offsetMinutes() + span.durationMinutes()).max().orElse(0);
        int lowest = Math.max(-windowMinutes, -earliest);
        int highest = Math.min(windowMinutes, grossMinutes - latestEnd);
        for (int i = 0; i < operatorCount; i++) {
            int group = i % groups;
            int delta = groups == 1 ? 0
                    : (int) Math.round(-windowMinutes + group * 2.0 * windowMinutes / (groups - 1));
            offsets.add(Math.max(lowest, Math.min(highest, delta)));
        }
        return offsets;
    }
}
