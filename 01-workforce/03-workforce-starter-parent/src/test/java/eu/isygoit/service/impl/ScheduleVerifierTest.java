package eu.isygoit.service.impl;

import eu.isygoit.enums.IEnumEmployeeStatus;
import eu.isygoit.enums.AvailabilityKind;
import eu.isygoit.enums.ShiftCategory;
import eu.isygoit.enums.WorkforceRuleType;
import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.model.Machine;
import eu.isygoit.model.MachineShiftRequirement;
import eu.isygoit.model.Employee;
import eu.isygoit.model.EmployeeAvailability;
import eu.isygoit.model.EmployeeContract;
import eu.isygoit.model.Position;
import eu.isygoit.model.RuleSet;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleAssignment;
import eu.isygoit.model.ShiftTemplate;
import eu.isygoit.model.Site;
import eu.isygoit.model.Team;
import eu.isygoit.model.WorkforceRule;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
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

    @Test
    void countsNightShiftsByOccurrenceRatherThanTemplate() {
        LocalDate monday = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).timezone("UTC").build();
        Schedule schedule = Schedule.builder().id(20L).site(site)
                .ruleSet(RuleSet.builder().rules(List.of(
                        new WorkforceRule(WorkforceRuleType.MAX_NIGHT_SHIFTS_PER_WEEK, 1))).build())
                .startDate(monday).endDate(monday.plusDays(6)).build();
        Employee employee = Employee.builder().id(30L).site(site).status(IEnumEmployeeStatus.Types.ACTIVE).build();
        Position position = Position.builder().id(40L).site(site).build();
        ShiftTemplate night = ShiftTemplate.builder().id(50L).site(site).name("Night")
                .category(ShiftCategory.NIGHT).startTime(LocalTime.of(22, 0))
                .endTime(LocalTime.of(6, 0)).pauseMinutes(0).build();
        ScheduleAssignment first = assignment(schedule, employee, position, night, monday,
                Instant.parse("2026-09-07T22:00:00Z"), Instant.parse("2026-09-08T06:00:00Z"), "task-1");
        ScheduleAssignment second = assignment(schedule, employee, position, night, monday.plusDays(1),
                Instant.parse("2026-09-08T22:00:00Z"), Instant.parse("2026-09-09T06:00:00Z"), "task-2");
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true)
                .startDate(monday).endDate(monday.plusDays(6)).build();

        List<ScheduleVerifier.Violation> violations = verifier.verify(schedule, List.of(first, second),
                List.of(), List.of(), List.of(), List.of(), List.of(contract), List.of());

        assertTrue(violations.stream().anyMatch(value -> value.code().equals("MAX_NIGHT_SHIFTS_EXCEEDED")));
    }

    @Test
    void doesNotApplyWeeklyRestRuleToAPartialCalendarWeek() {
        LocalDate wednesday = LocalDate.of(2026, 9, 9);
        Site site = Site.builder().id(10L).timezone("UTC").build();
        Schedule schedule = Schedule.builder().id(20L).site(site)
                .ruleSet(RuleSet.builder().rules(List.of(
                        new WorkforceRule(WorkforceRuleType.H08_MIN_WEEKLY_REST_HOURS, 168))).build())
                .startDate(wednesday).endDate(wednesday.plusDays(4)).build();
        Employee employee = Employee.builder().id(30L).site(site).status(IEnumEmployeeStatus.Types.ACTIVE).build();
        Position position = Position.builder().id(40L).site(site).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(50L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        ScheduleAssignment assignment = assignment(schedule, employee, position, shift, wednesday,
                Instant.parse("2026-09-09T08:00:00Z"), Instant.parse("2026-09-09T16:00:00Z"), "task-1");
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true)
                .startDate(wednesday).endDate(wednesday.plusDays(4)).build();

        List<ScheduleVerifier.Violation> violations = verifier.verify(schedule, List.of(assignment),
                List.of(), List.of(), List.of(), List.of(), List.of(contract), List.of());

        assertFalse(violations.stream().anyMatch(value -> value.code().equals("MIN_WEEKLY_REST_VIOLATION")));
    }

    @Test
    void rejectsAssignmentsOutsideMandatoryPositiveAvailability() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).timezone("UTC").build();
        Schedule schedule = Schedule.builder().id(20L).site(site).ruleSet(RuleSet.builder().rules(List.of()).build())
                .startDate(day).endDate(day).build();
        Employee employee = Employee.builder().id(30L).site(site).status(IEnumEmployeeStatus.Types.ACTIVE).build();
        Position position = Position.builder().id(40L).site(site).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(50L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        ScheduleAssignment assignment = assignment(schedule, employee, position, shift, day,
                Instant.parse("2026-09-07T08:00:00Z"), Instant.parse("2026-09-07T16:00:00Z"), "task-1");
        EmployeeAvailability availability = EmployeeAvailability.builder().employee(employee)
                .dayOfWeek(day.getDayOfWeek().getValue()).startTime(LocalTime.of(9, 0))
                .endTime(LocalTime.of(17, 0)).kind(AvailabilityKind.AVAILABLE).mandatory(true).build();
        EmployeeContract contract = EmployeeContract.builder().employee(employee).active(true)
                .startDate(day).build();

        List<ScheduleVerifier.Violation> violations = verifier.verify(schedule, List.of(assignment),
                List.of(), List.of(availability), List.of(), List.of(), List.of(contract), List.of());

        assertTrue(violations.stream()
                .anyMatch(value -> value.code().equals("MANDATORY_AVAILABILITY_WINDOW_VIOLATION")));
    }

    @Test
    void rejectsMachineShiftWithoutItsRequiredOperatorCoverage() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).timezone("UTC").build();
        Schedule schedule = Schedule.builder().id(20L).site(site).ruleSet(RuleSet.builder().rules(List.of()).build())
                .startDate(day).endDate(day).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(50L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        Machine machine = Machine.builder().id(60L).site(site).active(true).build();
        MachineShiftRequirement requirement = MachineShiftRequirement.builder().id(70L).machine(machine)
                .shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY).operatorCount(1).active(true).build();

        List<ScheduleVerifier.Violation> violations = verifier.verify(schedule, List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(requirement), List.of(Team.builder().id(80L).site(site).active(true).build()));

        assertTrue(violations.stream().anyMatch(value ->
                value.code().equals("MACHINE_COVERAGE_NOT_MET")
                        && value.objectId().equals("70")));
    }

    @Test
    void acceptsDifferentTeamsForOperatorsOnTheSameShift() {
        LocalDate day = LocalDate.of(2026, 9, 7);
        Site site = Site.builder().id(10L).timezone("UTC").build();
        Schedule schedule = Schedule.builder().id(20L).site(site).ruleSet(RuleSet.builder().rules(List.of()).build())
                .startDate(day).endDate(day).build();
        ShiftTemplate shift = ShiftTemplate.builder().id(50L).site(site).name("Day")
                .startTime(LocalTime.of(8, 0)).endTime(LocalTime.of(16, 0)).pauseMinutes(0).build();
        Machine firstMachine = Machine.builder().id(60L).site(site).active(true).build();
        Machine secondMachine = Machine.builder().id(61L).site(site).active(true).build();
        MachineShiftRequirement firstRequirement = MachineShiftRequirement.builder().id(70L)
                .machine(firstMachine).shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY)
                .operatorCount(1).active(true).build();
        MachineShiftRequirement secondRequirement = MachineShiftRequirement.builder().id(71L)
                .machine(secondMachine).shiftTemplate(shift).dayType(CoverageDayType.EVERY_DAY)
                .operatorCount(1).active(true).build();
        Employee firstEmployee = Employee.builder().id(30L).site(site).status(IEnumEmployeeStatus.Types.ACTIVE).build();
        Employee secondEmployee = Employee.builder().id(31L).site(site).status(IEnumEmployeeStatus.Types.ACTIVE).build();
        Team firstTeam = Team.builder().id(80L).site(site).active(true)
                .members(List.of(new eu.isygoit.model.TeamMembership(firstEmployee, day, null))).build();
        Team secondTeam = Team.builder().id(81L).site(site).active(true)
                .members(List.of(new eu.isygoit.model.TeamMembership(secondEmployee, day, null))).build();
        ScheduleAssignment first = machineAssignment(schedule, firstEmployee, firstMachine, firstTeam, shift, day, 70L);
        ScheduleAssignment second = machineAssignment(schedule, secondEmployee, secondMachine, secondTeam, shift, day, 71L);
        List<EmployeeContract> contracts = List.of(
                EmployeeContract.builder().employee(firstEmployee).active(true).startDate(day).build(),
                EmployeeContract.builder().employee(secondEmployee).active(true).startDate(day).build());

        List<ScheduleVerifier.Violation> violations = verifier.verify(schedule, List.of(first, second),
                List.of(), List.of(), List.of(), List.of(), contracts, List.of(),
                List.of(firstRequirement, secondRequirement), List.of(firstTeam, secondTeam));

        assertFalse(violations.stream().anyMatch(value -> value.code().equals("TEAM_SHIFT_INCONSISTENT")));
    }

    private ScheduleAssignment machineAssignment(Schedule schedule, Employee employee, Machine machine,
                                                 Team team, ShiftTemplate shift, LocalDate day,
                                                 Long requirementId) {
        return ScheduleAssignment.builder().schedule(schedule).employee(employee).machine(machine).team(team)
                .shiftTemplate(shift).workDate(day).startAt(Instant.parse(day + "T08:00:00Z"))
                .endAt(Instant.parse(day + "T16:00:00Z"))
                .sourceTaskId(PlanningRequestBuilder.machineTaskId(requirementId, day, 0))
                .sourceJobId(1L).locked(false).build();
    }

    private ScheduleAssignment assignment(Schedule schedule, Employee employee, Position position,
                                          ShiftTemplate shift, LocalDate date, Instant start, Instant end,
                                          String taskId) {
        return ScheduleAssignment.builder().schedule(schedule).employee(employee).position(position)
                .shiftTemplate(shift).workDate(date).startAt(start).endAt(end).sourceTaskId(taskId)
                .sourceJobId(1L).locked(false).build();
    }
}
