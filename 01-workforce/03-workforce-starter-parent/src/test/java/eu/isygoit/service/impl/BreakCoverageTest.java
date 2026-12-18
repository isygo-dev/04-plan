package eu.isygoit.service.impl;

import eu.isygoit.model.ShiftBreakRules;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BreakCoverageTest {
    private static final Instant SHIFT_START = Instant.parse("2026-09-07T06:00:00Z");
    private static final Instant SHIFT_END = Instant.parse("2026-09-07T14:00:00Z");

    private BreakCoverage.Operator operator(int breakOffsetMinutes, int breakLength, int delta) {
        Instant start = SHIFT_START.plusSeconds((breakOffsetMinutes + delta) * 60L);
        return new BreakCoverage.Operator(SHIFT_START, SHIFT_END,
                List.of(new BreakCoverage.Window(start, start.plusSeconds(breakLength * 60L))));
    }

    @Test
    void identicalBreaksLeaveNobodyAtTheMachineDuringTheBreak() {
        List<BreakCoverage.Operator> operators = List.of(operator(240, 30, 0), operator(240, 30, 0));

        List<BreakCoverage.Gap> gaps = BreakCoverage.gaps(operators, 50);

        assertEquals(1, gaps.size());
        assertEquals(Instant.parse("2026-09-07T10:00:00Z"), gaps.get(0).from());
        assertEquals(Instant.parse("2026-09-07T10:30:00Z"), gaps.get(0).to());
        assertEquals(0, gaps.get(0).present());
        assertEquals(1, gaps.get(0).required());
    }

    @Test
    void staggeredBreaksKeepEnoughOperatorsPresent() {
        List<BreakCoverage.Operator> operators = List.of(operator(240, 30, 0), operator(240, 30, 45));

        assertTrue(BreakCoverage.gaps(operators, 50).isEmpty());
    }

    @Test
    void aSingleOperatorMachineAlwaysHasAGapDuringItsBreak() {
        assertEquals(1, BreakCoverage.gaps(List.of(operator(240, 30, 0)), 50).size());
    }

    @Test
    void theRequiredShareRoundsUp() {
        // 3 operators, 50% -> 2 must stay present; two on break at the same time is a gap.
        List<BreakCoverage.Operator> operators = List.of(operator(240, 30, 0), operator(240, 30, 0),
                operator(240, 30, 60));

        List<BreakCoverage.Gap> gaps = BreakCoverage.gaps(operators, 50);

        assertEquals(1, gaps.size());
        assertEquals(1, gaps.get(0).present());
        assertEquals(2, gaps.get(0).required());
    }

    @Test
    void staggerGivesDifferentOffsetsToDifferentGroupsAndKeepsBreaksInsideTheShift() {
        List<ShiftBreakRules.Span> spans = List.of(new ShiftBreakRules.Span(240, 30));

        List<Integer> offsets = BreakCoverage.staggerOffsets(spans, 480, 4, 30, 50);

        assertEquals(4, offsets.size());
        // 4 operators, 50% present -> at most 2 absent -> 2 groups spread over [-30, +30].
        assertEquals(List.of(-30, 30, -30, 30), offsets);
    }

    @Test
    void staggerDoesNothingWhenNobodyCanLeave() {
        List<ShiftBreakRules.Span> spans = List.of(new ShiftBreakRules.Span(240, 30));

        assertEquals(List.of(0), BreakCoverage.staggerOffsets(spans, 480, 1, 30, 50));
        // 100% present: nobody may be absent, so staggering cannot help.
        assertEquals(List.of(0, 0, 0), BreakCoverage.staggerOffsets(spans, 480, 3, 30, 100));
    }

    @Test
    void staggerClampsTheOffsetSoTheBreakStaysInsideTheShift() {
        // A break at the very start (offset 5) cannot move earlier than -5.
        List<ShiftBreakRules.Span> spans = List.of(new ShiftBreakRules.Span(5, 15));

        List<Integer> offsets = BreakCoverage.staggerOffsets(spans, 480, 2, 30, 50);

        assertEquals(-5, offsets.get(0));
        assertEquals(30, offsets.get(1));
    }

    @Test
    void staggeredOperatorsLeaveNoGapForTwoOperators() {
        List<ShiftBreakRules.Span> spans = List.of(new ShiftBreakRules.Span(240, 30));
        List<Integer> offsets = BreakCoverage.staggerOffsets(spans, 480, 2, 45, 50);
        List<BreakCoverage.Operator> operators = new ArrayList<>();
        for (int offset : offsets) {
            operators.add(operator(240, 30, offset));
        }

        assertTrue(BreakCoverage.gaps(operators, 50).isEmpty());
    }

    @Test
    void assignmentBreakWindowsFollowTheShiftBreaksAndTheStaggerOffset() {
        eu.isygoit.model.ShiftTemplate shift = eu.isygoit.model.ShiftTemplate.builder()
                .startTime(java.time.LocalTime.of(6, 0)).endTime(java.time.LocalTime.of(14, 0)).pauseMinutes(0)
                .breaks(List.of(new eu.isygoit.model.ShiftBreak(java.time.LocalTime.of(10, 0),
                        java.time.LocalTime.of(10, 30)))).build();
        eu.isygoit.model.ScheduleAssignment assignment = eu.isygoit.model.ScheduleAssignment.builder()
                .shiftTemplate(shift).startAt(SHIFT_START).endAt(SHIFT_END).breakOffsetMinutes(-30).build();

        List<BreakCoverage.Window> windows = ScheduleVerifier.breakWindows(assignment);

        assertEquals(List.of(new BreakCoverage.Window(Instant.parse("2026-09-07T09:30:00Z"),
                Instant.parse("2026-09-07T10:00:00Z"))), windows);
    }
}
