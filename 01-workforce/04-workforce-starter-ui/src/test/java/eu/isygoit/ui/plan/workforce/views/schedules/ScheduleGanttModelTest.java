package eu.isygoit.ui.plan.workforce.views.schedules;

import eu.isygoit.dto.data.ScheduleAssignmentDto;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduleGanttModelTest {
    private static final ZoneId UTC = ZoneId.of("UTC");
    private static final LocalDate DAY = LocalDate.of(2026, 9, 7);

    private ScheduleAssignmentDto assignment(long id, long employeeId, Long machineId, String start, String end) {
        return new ScheduleAssignmentDto(id, employeeId, "E" + employeeId, "First" + employeeId, "Last", null, null,
                50L, "Day", machineId, machineId == null ? null : "M" + machineId,
                machineId == null ? null : "Press " + machineId, 80L, "T1", "Team 1", DAY,
                Instant.parse(start), Instant.parse(end), 480, false, null);
    }

    @Test
    void positionsBarOnTheDayAxisAsPercentages() {
        var rows = ScheduleGanttModel.build(List.of(
                assignment(1, 1, 60L, "2026-09-07T06:00:00Z", "2026-09-07T18:00:00Z")),
                DAY, UTC, ScheduleGanttModel.GroupBy.MACHINE);

        assertEquals(1, rows.size());
        var bar = rows.get(0).lanes().get(0).get(0);
        assertEquals(25.0, bar.leftPercent(), 0.001);
        assertEquals(50.0, bar.widthPercent(), 0.001);
    }

    @Test
    void clipsOvernightShiftToTheSelectedDayAndKeepsItOnTheNextDay() {
        var overnight = assignment(1, 1, 60L, "2026-09-07T22:00:00Z", "2026-09-08T06:00:00Z");

        var first = ScheduleGanttModel.build(List.of(overnight), DAY, UTC, ScheduleGanttModel.GroupBy.MACHINE);
        var next = ScheduleGanttModel.build(List.of(overnight), DAY.plusDays(1), UTC,
                ScheduleGanttModel.GroupBy.MACHINE);

        var firstBar = first.get(0).lanes().get(0).get(0);
        assertEquals(100.0, firstBar.leftPercent() + firstBar.widthPercent(), 0.001);
        var nextBar = next.get(0).lanes().get(0).get(0);
        assertEquals(0.0, nextBar.leftPercent(), 0.001);
        assertEquals(25.0, nextBar.widthPercent(), 0.001);
    }

    @Test
    void simultaneousOperatorsOfOneMachineUseSeparateLanes() {
        var rows = ScheduleGanttModel.build(List.of(
                assignment(1, 1, 60L, "2026-09-07T08:00:00Z", "2026-09-07T16:00:00Z"),
                assignment(2, 2, 60L, "2026-09-07T08:00:00Z", "2026-09-07T16:00:00Z")),
                DAY, UTC, ScheduleGanttModel.GroupBy.MACHINE);

        assertEquals(1, rows.size());
        assertEquals(2, rows.get(0).lanes().size());
    }

    @Test
    void machineModeIgnoresPositionAssignmentsAndEmployeeModeKeepsThem() {
        var position = assignment(1, 1, null, "2026-09-07T08:00:00Z", "2026-09-07T16:00:00Z");

        assertTrue(ScheduleGanttModel.build(List.of(position), DAY, UTC,
                ScheduleGanttModel.GroupBy.MACHINE).isEmpty());
        assertEquals(1, ScheduleGanttModel.build(List.of(position), DAY, UTC,
                ScheduleGanttModel.GroupBy.EMPLOYEE).size());
    }

    @Test
    void ignoresAssignmentsOutsideTheSelectedDay() {
        var other = assignment(1, 1, 60L, "2026-09-09T08:00:00Z", "2026-09-09T16:00:00Z");

        assertTrue(ScheduleGanttModel.build(List.of(other), DAY, UTC,
                ScheduleGanttModel.GroupBy.MACHINE).isEmpty());
    }

    private ScheduleGanttModel.Options options(ScheduleGanttModel.GroupBy groupBy, int startHour, int endHour,
                                               Long shiftId, Long teamId, boolean codes) {
        return new ScheduleGanttModel.Options(groupBy, startHour, endHour, shiftId, teamId, codes);
    }

    @Test
    void narrowedTimeWindowRescalesAndClipsBars() {
        var rows = ScheduleGanttModel.build(List.of(
                assignment(1, 1, 60L, "2026-09-07T06:00:00Z", "2026-09-07T18:00:00Z")), DAY, UTC,
                options(ScheduleGanttModel.GroupBy.MACHINE, 8, 16, null, null, false));

        var bar = rows.get(0).lanes().get(0).get(0);
        assertEquals(0.0, bar.leftPercent(), 0.001);
        assertEquals(100.0, bar.widthPercent(), 0.001);
    }

    @Test
    void shiftAndTeamFiltersRemoveOtherAssignments() {
        var assignments = List.of(assignment(1, 1, 60L, "2026-09-07T08:00:00Z", "2026-09-07T16:00:00Z"));

        assertTrue(ScheduleGanttModel.build(assignments, DAY, UTC,
                options(ScheduleGanttModel.GroupBy.MACHINE, 0, 24, 999L, null, false)).isEmpty());
        assertTrue(ScheduleGanttModel.build(assignments, DAY, UTC,
                options(ScheduleGanttModel.GroupBy.MACHINE, 0, 24, null, 999L, false)).isEmpty());
        assertEquals(1, ScheduleGanttModel.build(assignments, DAY, UTC,
                options(ScheduleGanttModel.GroupBy.MACHINE, 0, 24, 50L, 80L, false)).size());
    }

    @Test
    void teamGroupingAndCodeLabelsAreSupported() {
        var rows = ScheduleGanttModel.build(List.of(
                assignment(1, 1, 60L, "2026-09-07T08:00:00Z", "2026-09-07T16:00:00Z")), DAY, UTC,
                options(ScheduleGanttModel.GroupBy.TEAM, 0, 24, null, null, true));

        assertEquals("Team 1", rows.get(0).label());
        assertEquals("E1", rows.get(0).lanes().get(0).get(0).label());
    }

    private ScheduleAssignmentDto withBreaks(String start, String end,
                                             eu.isygoit.dto.data.ScheduleAssignmentBreakDto... breaks) {
        return new ScheduleAssignmentDto(1L, 1L, "E1", "First1", "Last", null, null, 50L, "Day", 60L, "M60",
                "Press 60", 80L, "T1", "Team 1", DAY, Instant.parse(start), Instant.parse(end), 450, false, null,
                List.of(breaks));
    }

    private eu.isygoit.dto.data.ScheduleAssignmentBreakDto slot(String start, String end) {
        return new eu.isygoit.dto.data.ScheduleAssignmentBreakDto(Instant.parse(start), Instant.parse(end));
    }

    @Test
    void breaksAreExpressedAsPercentagesOfTheBarWidth() {
        // 08:00-16:00 shift with a break 12:00-13:00: starts at half the bar and covers one eighth of it.
        var rows = ScheduleGanttModel.build(List.of(withBreaks("2026-09-07T08:00:00Z", "2026-09-07T16:00:00Z",
                slot("2026-09-07T12:00:00Z", "2026-09-07T13:00:00Z"))), DAY, UTC,
                ScheduleGanttModel.GroupBy.MACHINE);

        var breaks = rows.get(0).lanes().get(0).get(0).breaks();
        assertEquals(1, breaks.size());
        assertEquals(50.0, breaks.get(0).leftPercent(), 0.001);
        assertEquals(12.5, breaks.get(0).widthPercent(), 0.001);
    }

    @Test
    void breaksOutsideTheVisibleWindowAreClippedOrDropped() {
        // Window 08:00-12:00 shows only the first half of the 06:00-14:00 shift.
        var rows = ScheduleGanttModel.build(List.of(withBreaks("2026-09-07T06:00:00Z", "2026-09-07T14:00:00Z",
                slot("2026-09-07T11:30:00Z", "2026-09-07T12:30:00Z"),
                slot("2026-09-07T13:00:00Z", "2026-09-07T13:30:00Z"))), DAY, UTC,
                options(ScheduleGanttModel.GroupBy.MACHINE, 8, 12, null, null, false));

        var bar = rows.get(0).lanes().get(0).get(0);
        assertEquals(1, bar.breaks().size());
        // Bar spans 08:00-12:00 (4h); the visible part of the break is 11:30-12:00 = last eighth.
        assertEquals(87.5, bar.breaks().get(0).leftPercent(), 0.001);
        assertEquals(12.5, bar.breaks().get(0).widthPercent(), 0.001);
    }

    @Test
    void assignmentsWithoutBreaksHaveNoHatching() {
        var rows = ScheduleGanttModel.build(List.of(
                assignment(1, 1, 60L, "2026-09-07T08:00:00Z", "2026-09-07T16:00:00Z")), DAY, UTC,
                ScheduleGanttModel.GroupBy.MACHINE);

        assertTrue(rows.get(0).lanes().get(0).get(0).breaks().isEmpty());
    }

    @Test
    void adjacentDayMovesByOneDayInEitherDirection() {
        LocalDate first = LocalDate.of(2026, 9, 7);
        LocalDate last = LocalDate.of(2026, 9, 13);

        assertEquals(LocalDate.of(2026, 9, 9), ScheduleGanttModel.adjacentDay(LocalDate.of(2026, 9, 8), 1, first, last));
        assertEquals(LocalDate.of(2026, 9, 7), ScheduleGanttModel.adjacentDay(LocalDate.of(2026, 9, 8), -1, first, last));
    }

    @Test
    void adjacentDayStaysInsideThePlanningPeriod() {
        LocalDate first = LocalDate.of(2026, 9, 7);
        LocalDate last = LocalDate.of(2026, 9, 13);

        assertEquals(first, ScheduleGanttModel.adjacentDay(first, -1, first, last));
        assertEquals(last, ScheduleGanttModel.adjacentDay(last, 1, first, last));
        assertEquals(first, ScheduleGanttModel.adjacentDay(null, 1, first, last));
    }

    @Test
    void hasAdjacentDayTellsWhenAnArrowShouldBeDisabled() {
        LocalDate first = LocalDate.of(2026, 9, 7);
        LocalDate last = LocalDate.of(2026, 9, 13);

        assertEquals(false, ScheduleGanttModel.hasAdjacentDay(first, -1, first, last));
        assertEquals(true, ScheduleGanttModel.hasAdjacentDay(first, 1, first, last));
        assertEquals(false, ScheduleGanttModel.hasAdjacentDay(last, 1, first, last));
        assertEquals(true, ScheduleGanttModel.hasAdjacentDay(last, -1, first, last));
    }
}
