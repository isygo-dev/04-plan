package eu.isygoit.service.impl;

import eu.isygoit.enums.IEnumEmployeeStatus;
import eu.isygoit.enums.ShiftCategory;
import eu.isygoit.enums.WorkforceRuleType;
import eu.isygoit.model.Employee;
import eu.isygoit.model.EmployeeContract;
import eu.isygoit.model.Position;
import eu.isygoit.model.RuleSet;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleAssignment;
import eu.isygoit.model.ShiftTemplate;
import eu.isygoit.model.Site;
import eu.isygoit.model.WorkforceRule;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ScheduleVerifierTest {

    private final ScheduleVerifier verifier = new ScheduleVerifier();

    @Test
    void rejectsOverlappingAssignmentsForTheSameEmployee() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).timezone("UTC").build();
        Schedule schedule = Schedule.builder().id(20L).site(site).ruleSet(RuleSet.builder().rules(List.of()).build())
                .startDate(day).endDate(day).build();
        Employee employee = Employee.builder().id(30L).site(site).status(IEnumEmployeeStatus.Types.ACTIVE).build();
        Position position = Position.builder().id(40L).site(site).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(50L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        ScheduleAssignment first = assignment(schedule, employee, position, shift, day,
                Instant.parse("2026-09-07T08:00:00Z"), Instant.parse("2026-09-07T16:00:00Z"), "task-1");
        ScheduleAssignment second = assignment(schedule, employee, position, shift, day,
                Instant.parse("2026-09-07T15:00:00Z"), Instant.parse("2026-09-07T23:00:00Z"), "task-2");
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true)
                .startDate(day).build();

        List<ScheduleVerifier.Violation> violations = verifier.verify(schedule, List.of(first, second),
                List.of(), List.of(), List.of(), List.of(), List.of(contract), List.of());

        assertTrue(violations.stream().anyMatch(value -> value.code().equals("SHIFT_OVERLAP")));
    }

    @Test
    void rejectsWeeklyMinimumAndNightShiftLimitViolations() {
        LocalDate monday = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).timezone("UTC").build();
        RuleSet ruleSet = RuleSet.builder().rules(List.of(
                new WorkforceRule(WorkforceRuleType.H09_MIN_CONTRACT_HOURS, 10),
                new WorkforceRule(WorkforceRuleType.MAX_NIGHT_SHIFTS_PER_WEEK, 0))).build();
        Schedule schedule = Schedule.builder().id(20L).site(site).ruleSet(ruleSet)
                .startDate(monday).endDate(monday.plusDays(6)).build();
        Employee employee = Employee.builder().id(30L).site(site).status(IEnumEmployeeStatus.Types.ACTIVE).build();
        Position position = Position.builder().id(40L).site(site).build();
        ShiftTemplate night = ShiftTemplate.builder().id(50L).site(site).name("Night")
                .category(ShiftCategory.NIGHT).startTime(LocalTime.of(8, 0))
                .endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        ScheduleAssignment assignment = assignment(schedule, employee, position, night, monday,
                Instant.parse("2026-09-07T08:00:00Z"), Instant.parse("2026-09-07T16:00:00Z"), "task-1");
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true)
                .startDate(monday).endDate(monday.plusDays(6))
                .minimumHoursPerWeek(new java.math.BigDecimal("10.00")).build();

        List<ScheduleVerifier.Violation> violations = verifier.verify(schedule, List.of(assignment),
                List.of(), List.of(), List.of(), List.of(), List.of(contract), List.of());

        assertTrue(violations.stream().anyMatch(value -> value.code().equals("RULE_MIN_CONTRACT_HOURS_NOT_MET")));
        assertTrue(violations.stream().anyMatch(value -> value.code().equals("CONTRACT_MIN_HOURS_NOT_MET")));
        assertTrue(violations.stream().anyMatch(value -> value.code().equals("MAX_NIGHT_SHIFTS_EXCEEDED")));
    }

    private ScheduleAssignment assignment(Schedule schedule, Employee employee, Position position,
                                          ShiftTemplate shift, LocalDate date, Instant start, Instant end,
                                          String taskId) {
        return ScheduleAssignment.builder().schedule(schedule).employee(employee).position(position)
                .shiftTemplate(shift).workDate(date).startAt(start).endAt(end).sourceTaskId(taskId)
                .sourceJobId(1L).locked(false).build();
    }
}
