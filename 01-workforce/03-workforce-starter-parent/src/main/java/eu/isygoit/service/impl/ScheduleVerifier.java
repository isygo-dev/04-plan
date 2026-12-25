package eu.isygoit.service.impl;

import eu.isygoit.enums.AvailabilityKind;
import eu.isygoit.enums.BreakCoveragePolicy;
import eu.isygoit.enums.CalendarEntryType;
import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.enums.ShiftCategory;
import eu.isygoit.enums.WorkforceRuleType;
import eu.isygoit.model.*;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import eu.isygoit.dto.data.ProductionModelDto;

/**
 * Independent checks for schedule assignments that do not call Plan Core.
 */
public class ScheduleVerifier {

    private eu.isygoit.config.WorkforcePlanningProperties planning = new eu.isygoit.config.WorkforcePlanningProperties();

    void setPlanningProperties(eu.isygoit.config.WorkforcePlanningProperties planning) {
        this.planning = planning;
        productionVerifier.setPlanningProperties(planning);
    }

    private static final Pattern TASK_ID = Pattern.compile("^coverage-(\\d+)-\\d{4}-\\d{2}-\\d{2}-\\d+$");
    private static final Pattern MACHINE_TASK_ID =
            Pattern.compile("^machine-(\\d+)-(\\d{4}-\\d{2}-\\d{2})-(\\d+)$");
    private final ProductionVerifier productionVerifier = new ProductionVerifier();

    public record Violation(String code, String objectType, String objectId, String message) {
    }

    public List<Violation> verify(Schedule schedule, List<ScheduleAssignment> assignments,
                                  List<CoverageRequirement> requirements,
                                  List<EmployeeAvailability> availabilities,
                                  List<EmployeeAvailabilityBlock> blocks,
                                  List<LeaveRequest> leaves,
                                  List<EmployeeContract> contracts,
                                  List<WorkforceCalendarEntry> calendarEntries) {
        return verify(schedule, assignments, requirements, availabilities, blocks, leaves, contracts,
                calendarEntries, List.of(), List.of());
    }

    public List<Violation> verify(Schedule schedule, List<ScheduleAssignment> assignments,
                                  List<CoverageRequirement> requirements,
                                  List<EmployeeAvailability> availabilities,
                                  List<EmployeeAvailabilityBlock> blocks,
                                  List<LeaveRequest> leaves,
                                  List<EmployeeContract> contracts,
                                  List<WorkforceCalendarEntry> calendarEntries,
                                  List<MachineShiftRequirement> machineRequirements,
                                  List<Team> teams) {
        return verify(schedule, assignments, requirements, availabilities, blocks, leaves, contracts,
                calendarEntries, machineRequirements, teams, null, List.of());
    }

    public List<Violation> verify(Schedule schedule, List<ScheduleAssignment> assignments,
                                  List<CoverageRequirement> requirements,
                                  List<EmployeeAvailability> availabilities,
                                  List<EmployeeAvailabilityBlock> blocks,
                                  List<LeaveRequest> leaves,
                                  List<EmployeeContract> contracts,
                                  List<WorkforceCalendarEntry> calendarEntries,
                                  List<MachineShiftRequirement> machineRequirements,
                                  List<Team> teams,
                                  ProductionModelDto productionModel,
                                  List<ScheduleLineRun> productionRuns) {
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        List<Violation> violations = new ArrayList<>();
        Map<Long, CoverageRequirement> requirementsById = new HashMap<>();
        requirements.stream().filter(value -> value.getId() != null)
                .forEach(value -> requirementsById.put(value.getId(), value));
        Map<Long, MachineShiftRequirement> machineRequirementsById = new HashMap<>();
        machineRequirements.stream().filter(value -> value.getId() != null)
                .forEach(value -> machineRequirementsById.put(value.getId(), value));
        Map<Long, List<ScheduleAssignment>> byEmployee = new HashMap<>();

        for (ScheduleAssignment assignment : assignments) {
            Employee employee = assignment.getEmployee();
            if (employee == null || employee.getId() == null) {
                add(violations, "EMPLOYEE_REFERENCE_MISSING", "ScheduleAssignment", assignment.getId(),
                        "An assignment has no valid employee.");
                continue;
            }
            byEmployee.computeIfAbsent(employee.getId(), ignored -> new ArrayList<>()).add(assignment);
            LocalDate workDate = assignment.getWorkDate();
            if (!employee.isEligibleForPlanning(workDate) || employee.getSite() == null
                    || !Objects.equals(employee.getSite().getId(), schedule.getSite().getId())) {
                add(violations, "EMPLOYEE_INELIGIBLE", "Employee", employee.getId(),
                        "An assignment uses an employee who is inactive, outside their employment dates, or assigned to another site.");
            }
            if (isClosed(workDate, schedule, calendarEntries)) {
                add(violations, "SITE_CLOSED", "ScheduleAssignment", assignment.getId(),
                        "An assignment falls on a site closure.");
            }
            if (isOnApprovedLeave(employee, workDate, leaves)) {
                add(violations, "APPROVED_LEAVE_CONFLICT", "ScheduleAssignment", assignment.getId(),
                        "An assignment overlaps an approved leave.");
            }
            if (isHardUnavailable(employee, assignment, workDate, zone, availabilities, blocks)) {
                add(violations, "MANDATORY_UNAVAILABILITY", "ScheduleAssignment", assignment.getId(),
                        "An assignment overlaps a mandatory unavailability.");
            }
            if (!EmployeeAvailabilityPolicy.mandatoryAvailabilityCovers(employee, assignment.getStartAt(),
                    assignment.getEndAt(), availabilities, blocks, zone)) {
                add(violations, "MANDATORY_AVAILABILITY_WINDOW_VIOLATION", "ScheduleAssignment", assignment.getId(),
                        "An assignment falls outside the employee's mandatory availability windows.");
            }
            if (assignment.getMachine() != null && employee.getForbiddenMachineIds() != null
                    && employee.getForbiddenMachineIds().contains(assignment.getMachine().getId())) {
                add(violations, "EMPLOYEE_FORBIDDEN_MACHINE", "ScheduleAssignment", assignment.getId(),
                        "An employee is assigned to a machine listed as forbidden in their profile.");
            }
            CoverageRequirement requirement = requirementFor(assignment, requirementsById);
            if (!hasRequiredSkills(employee, assignment, requirement)) {
                add(violations, "REQUIRED_SKILL_MISSING", "ScheduleAssignment", assignment.getId(),
                        "An assigned employee does not have every required skill at the required level and validity dates.");
            }
            MachineShiftRequirement machineRequirement = machineRequirementFor(assignment, machineRequirementsById);
            if (machineRequirement != null) {
                verifyMachineAssignment(schedule, assignment, employee, machineRequirement, teams, zone, violations);
            } else if (isMachineTask(assignment.getSourceTaskId())) {
                add(violations, "MACHINE_REQUIREMENT_MISSING", "ScheduleAssignment", assignment.getId(),
                        "A machine operation references an unknown machine shift requirement.");
            }
            if (!hasActiveContract(employee, workDate, contracts)) {
                add(violations, "NO_ACTIVE_CONTRACT", "Employee", employee.getId(),
                        "An assignment uses an employee without an active contract.");
            }
        }

        for (List<ScheduleAssignment> employeeAssignments : byEmployee.values()) {
            employeeAssignments.sort(Comparator.comparing(ScheduleAssignment::getStartAt));
            verifyOverlapAndRest(schedule, employeeAssignments, violations);
            verifyDailyAndWeeklyHours(schedule, employeeAssignments, violations);
            verifyConsecutiveDays(schedule, employeeAssignments, violations);
            verifyWeeklyRest(schedule, employeeAssignments, zone, violations);
            verifyNightShiftMaximum(schedule, employeeAssignments, violations);
            verifyContractHourBounds(schedule, employeeAssignments, contracts, violations);
        }
        verifyCoverage(schedule, assignments, requirements, calendarEntries, violations);
        verifyMachineCoverage(schedule, assignments, machineRequirements, calendarEntries, violations);
        verifyMachineOverlaps(assignments, violations);
        verifyBreakCoverage(schedule, assignments, violations);
        violations.addAll(productionVerifier.verify(schedule, assignments, productionRuns, productionModel,
                machineRequirements, calendarEntries));
        return violations.stream().distinct()
                .sorted(Comparator.comparing(Violation::code).thenComparing(Violation::objectId,
                        Comparator.nullsFirst(Comparator.naturalOrder())))
                .toList();
    }

    private void verifyMachineAssignment(Schedule schedule, ScheduleAssignment assignment, Employee employee,
                                         MachineShiftRequirement requirement, List<Team> teams, ZoneId zone,
                                         List<Violation> violations) {
        Machine machine = requirement.getMachine();
        if (machine == null || machine.getId() == null || assignment.getMachine() == null
                || !Objects.equals(machine.getId(), assignment.getMachine().getId())
                || machine.getSite() == null
                || !Objects.equals(machine.getSite().getId(), schedule.getSite().getId())
                || !Boolean.TRUE.equals(machine.getActive())) {
            add(violations, "MACHINE_REFERENCE_INVALID", "ScheduleAssignment", assignment.getId(),
                    "A machine operation must use its active machine at the schedule site.");
        }
        Team team = assignment.getTeam();
        if (team == null || team.getId() == null || !teams.stream().anyMatch(value ->
                Objects.equals(value.getId(), team.getId()) && Boolean.TRUE.equals(value.getActive())
                        && value.getSite() != null
                        && Objects.equals(value.getSite().getId(), schedule.getSite().getId()))) {
            add(violations, "TEAM_REFERENCE_INVALID", "ScheduleAssignment", assignment.getId(),
                    "A machine operator must belong to an active team at the schedule site.");
        } else if (!isTeamMemberForShift(team, employee, assignment, zone)) {
            add(violations, "TEAM_MEMBERSHIP_INVALID", "ScheduleAssignment", assignment.getId(),
                    "The assigned employee is not an active member of the selected team for the full shift.");
        }
        if (requirement.getShiftTemplate() == null || assignment.getShiftTemplate() == null
                || !Objects.equals(requirement.getShiftTemplate().getId(), assignment.getShiftTemplate().getId())) {
            add(violations, "MACHINE_SHIFT_INVALID", "ScheduleAssignment", assignment.getId(),
                    "A machine operation does not use the shift configured by its requirement.");
            return;
        }
        if (!hasMachineQualifications(employee, requirement, assignment, zone)) {
            add(violations, "MACHINE_QUALIFICATION_MISSING", "ScheduleAssignment", assignment.getId(),
                    "The assigned employee lacks a required machine skill or qualification.");
        }
        Matcher parsed = MACHINE_TASK_ID.matcher(Objects.toString(assignment.getSourceTaskId(), ""));
        if (!parsed.matches() || !Objects.equals(Long.valueOf(parsed.group(1)), requirement.getId())
                || !Objects.equals(LocalDate.parse(parsed.group(2)), assignment.getWorkDate())) {
            add(violations, "MACHINE_TASK_MAPPING_INVALID", "ScheduleAssignment", assignment.getId(),
                    "A machine assignment does not match its deterministic task mapping.");
        }
        Instant expectedStart = assignment.getWorkDate()
                .atTime(requirement.getShiftTemplate().getStartTime()).atZone(zone).toInstant();
        LocalDate endDate = requirement.getShiftTemplate().getEndTime()
                .isAfter(requirement.getShiftTemplate().getStartTime())
                ? assignment.getWorkDate() : assignment.getWorkDate().plusDays(1);
        Instant expectedEnd = endDate.atTime(requirement.getShiftTemplate().getEndTime()).atZone(zone).toInstant();
        if (!expectedStart.equals(assignment.getStartAt()) || !expectedEnd.equals(assignment.getEndAt())) {
            add(violations, "MACHINE_SHIFT_TIME_INVALID", "ScheduleAssignment", assignment.getId(),
                    "A machine operation does not match the configured shift interval.");
        }
    }

    private boolean hasMachineQualifications(Employee employee, MachineShiftRequirement requirement,
                                              ScheduleAssignment assignment, ZoneId zone) {
        LocalDate firstDate = assignment.getStartAt().atZone(zone).toLocalDate();
        LocalDate lastDate = assignment.getEndAt().minusNanos(1).atZone(zone).toLocalDate();
        if (requirement.getSkillNeeds() != null) {
            for (CoverageSkillNeed need : requirement.getSkillNeeds()) {
                if (need == null || need.getSkill() == null || employee.getSkills() == null
                        || employee.getSkills().stream().noneMatch(value -> value.getSkill() != null
                        && Objects.equals(value.getSkill().getId(), need.getSkill().getId())
                        && value.getLevel() != null && need.getMinimumLevel() != null
                        && value.getLevel() >= need.getMinimumLevel()
                        && value.getValidFrom() != null && !value.getValidFrom().isAfter(firstDate)
                        && (value.getValidTo() == null || !value.getValidTo().isBefore(lastDate)))) {
                    return false;
                }
            }
        }
        if (requirement.getQualificationNeeds() != null) {
            for (MachineQualificationNeed need : requirement.getQualificationNeeds()) {
                if (need == null || need.getQualification() == null || employee.getQualifications() == null
                        || employee.getQualifications().stream().noneMatch(value -> {
                    if (value.getQualification() == null
                            || !Objects.equals(value.getQualification().getId(), need.getQualification().getId())
                            || value.getObtainedOn() == null || value.getObtainedOn().isAfter(firstDate)) {
                        return false;
                    }
                    LocalDate expiresOn = value.getExpiresOn();
                    if (expiresOn == null && value.getQualification().getValidityDays() != null) {
                        expiresOn = value.getObtainedOn().plusDays(value.getQualification().getValidityDays());
                    }
                    return expiresOn == null || !expiresOn.isBefore(lastDate);
                })) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean isTeamMemberForShift(Team team, Employee employee, ScheduleAssignment assignment, ZoneId zone) {
        LocalDate lastDate = assignment.getEndAt().minusNanos(1).atZone(zone).toLocalDate();
        return team.getMembers() != null && team.getMembers().stream().anyMatch(membership ->
                membership.getEmployee() != null
                        && Objects.equals(membership.getEmployee().getId(), employee.getId())
                        && membership.getStartDate() != null
                        && !membership.getStartDate().isAfter(assignment.getWorkDate())
                        && (membership.getEndDate() == null || !membership.getEndDate().isBefore(lastDate)));
    }

    private void verifyMachineCoverage(Schedule schedule, List<ScheduleAssignment> assignments,
                                       List<MachineShiftRequirement> requirements,
                                       List<WorkforceCalendarEntry> calendarEntries,
                                       List<Violation> violations) {
        for (MachineShiftRequirement requirement : requirements) {
            if (requirement.getMachine() != null && schedule.getProductionMachineIds() != null
                    && schedule.getProductionMachineIds().contains(requirement.getMachine().getId())) {
                continue; // machines of production lines are covered by their runs, checked at import
            }
            if (!Boolean.TRUE.equals(requirement.getActive()) || requirement.getId() == null
                    || requirement.getMachine() == null || requirement.getShiftTemplate() == null
                    || requirement.getOperatorCount() == null || requirement.getMachine().getSite() == null
                    || !Objects.equals(requirement.getMachine().getSite().getId(), schedule.getSite().getId())) {
                continue;
            }
            LocalDate first = later(schedule.getStartDate(),
                    requirement.getStartDate() == null ? schedule.getStartDate() : requirement.getStartDate());
            LocalDate last = earlier(schedule.getEndDate(),
                    requirement.getEndDate() == null ? schedule.getEndDate() : requirement.getEndDate());
            for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
                if (!matchesDay(requirement.getDayType(), day.getDayOfWeek())
                        || isClosed(day, schedule, calendarEntries)) {
                    continue;
                }
                LocalDate workDate = day;
                List<ScheduleAssignment> matching = assignments.stream()
                        .filter(value -> value.getSourceTaskId() != null
                                && MACHINE_TASK_ID.matcher(value.getSourceTaskId()).matches())
                        .filter(value -> {
                            Matcher parsed = MACHINE_TASK_ID.matcher(value.getSourceTaskId());
                            return parsed.matches() && Objects.equals(Long.valueOf(parsed.group(1)), requirement.getId())
                                    && workDate.equals(value.getWorkDate());
                        }).toList();
                if (matching.size() < requirement.getOperatorCount()) {
                    add(violations, "MACHINE_COVERAGE_NOT_MET", "MachineShiftRequirement", requirement.getId(),
                            "Machine operator coverage is " + matching.size() + "/"
                                    + requirement.getOperatorCount() + " for " + day + ".");
                } else if (matching.size() > requirement.getOperatorCount()) {
                    add(violations, "MACHINE_COVERAGE_EXCEEDED", "MachineShiftRequirement", requirement.getId(),
                            "Machine operator coverage is " + matching.size() + "/"
                                    + requirement.getOperatorCount() + " for " + day + ".");
                }
                long distinctEmployees = matching.stream().map(value -> value.getEmployee() == null
                        ? null : value.getEmployee().getId()).filter(Objects::nonNull).distinct().count();
                if (distinctEmployees != matching.size()) {
                    add(violations, "MACHINE_OPERATOR_DUPLICATED", "MachineShiftRequirement", requirement.getId(),
                            "One employee is assigned to multiple operator slots for the same machine shift.");
                }
            }
        }
    }

    /** Code of the violation reported when too few operators stay at a machine during breaks. */
    static final String BREAK_COVERAGE_GAP = "MACHINE_BREAK_COVERAGE_GAP";

    /**
     * Level 3: while operators are on break, the share of the machine's operators set on the schedule must stay at
     * the machine. Only checked when the schedule's break coverage policy asks for it.
     */
    private void verifyBreakCoverage(Schedule schedule, List<ScheduleAssignment> assignments,
                                     List<Violation> violations) {
        BreakCoveragePolicy policy = schedule.getBreakCoveragePolicy();
        if (policy == null || policy == BreakCoveragePolicy.MACHINE_STOPS) {
            return;
        }
        int percent = schedule.getBreakMinPresentPercent() == null
                ? planning.getDefaultBreakMinPresentPercent() : schedule.getBreakMinPresentPercent();
        java.util.Map<String, List<ScheduleAssignment>> groups = new java.util.TreeMap<>();
        for (ScheduleAssignment assignment : assignments) {
            if (assignment.getSourceTaskId() == null || assignment.getStartAt() == null
                    || assignment.getEndAt() == null || assignment.getShiftTemplate() == null) {
                continue;
            }
            Matcher parsed = MACHINE_TASK_ID.matcher(assignment.getSourceTaskId());
            if (parsed.matches()) {
                groups.computeIfAbsent(parsed.group(1) + ":" + parsed.group(2), key -> new ArrayList<>())
                        .add(assignment);
            }
        }
        groups.forEach((key, group) -> {
            List<BreakCoverage.Operator> operators = group.stream().map(value -> new BreakCoverage.Operator(
                    value.getStartAt(), value.getEndAt(), breakWindows(value))).toList();
            for (BreakCoverage.Gap gap : BreakCoverage.gaps(operators, percent)) {
                add(violations, BREAK_COVERAGE_GAP, "MachineShiftRequirement", key,
                        "Only " + gap.present() + " of " + operators.size() + " operators stay at the machine between "
                                + gap.from() + " and " + gap.to() + " (" + gap.required() + " required).");
            }
        });
    }

    /** The break windows of an assignment on its date, moved by its break offset (staggering). */
    static List<BreakCoverage.Window> breakWindows(ScheduleAssignment assignment) {
        int offset = assignment.getBreakOffsetMinutes() == null ? 0 : assignment.getBreakOffsetMinutes();
        return ShiftBreakRules.effectiveSpans(assignment.getShiftTemplate()).stream()
                .map(span -> new BreakCoverage.Window(
                        assignment.getStartAt().plusSeconds((span.offsetMinutes() + offset) * 60L),
                        assignment.getStartAt().plusSeconds((span.offsetMinutes() + offset + span.durationMinutes()) * 60L)))
                .toList();
    }

    private void verifyMachineOverlaps(List<ScheduleAssignment> assignments, List<Violation> violations) {
        List<ScheduleAssignment> machineAssignments = assignments.stream()
                .filter(value -> value.getMachine() != null && value.getStartAt() != null && value.getEndAt() != null)
                .sorted(Comparator.comparing(ScheduleAssignment::getStartAt)).toList();
        for (int i = 0; i < machineAssignments.size(); i++) {
            ScheduleAssignment first = machineAssignments.get(i);
            for (int j = i + 1; j < machineAssignments.size(); j++) {
                ScheduleAssignment second = machineAssignments.get(j);
                if (!second.getStartAt().isBefore(first.getEndAt())) {
                    break;
                }
                if (Objects.equals(first.getMachine().getId(), second.getMachine().getId())
                        && !sameMachineOperation(first, second)) {
                    add(violations, "MACHINE_OVERLAP", "Machine", first.getMachine().getId(),
                            "A machine is assigned to overlapping operations.");
                }
            }
        }
    }

    private boolean sameMachineOperation(ScheduleAssignment first, ScheduleAssignment second) {
        if (ProductionTaskIds.isOperator(first.getSourceTaskId())
                && ProductionTaskIds.isOperator(second.getSourceTaskId())) {
            return true; // operators of runs share their machines; the import checks the machine capacity
        }
        Matcher firstTask = MACHINE_TASK_ID.matcher(Objects.toString(first.getSourceTaskId(), ""));
        Matcher secondTask = MACHINE_TASK_ID.matcher(Objects.toString(second.getSourceTaskId(), ""));
        return firstTask.matches() && secondTask.matches()
                && firstTask.group(1).equals(secondTask.group(1))
                && firstTask.group(2).equals(secondTask.group(2));
    }

    private boolean isMachineTask(String taskId) {
        return taskId != null && MACHINE_TASK_ID.matcher(taskId).matches();
    }

    private MachineShiftRequirement machineRequirementFor(ScheduleAssignment assignment,
                                                           Map<Long, MachineShiftRequirement> requirements) {
        if (!isMachineTask(assignment.getSourceTaskId())) {
            return null;
        }
        Matcher parsed = MACHINE_TASK_ID.matcher(assignment.getSourceTaskId());
        return parsed.matches() ? requirements.get(Long.valueOf(parsed.group(1))) : null;
    }

    private void verifyOverlapAndRest(Schedule schedule, List<ScheduleAssignment> assignments,
                                      List<Violation> violations) {
        Integer minimumRest = ruleValue(schedule, WorkforceRuleType.H05_MIN_REST_HOURS);
        for (int i = 1; i < assignments.size(); i++) {
            ScheduleAssignment previous = assignments.get(i - 1);
            ScheduleAssignment current = assignments.get(i);
            if (current.getStartAt().isBefore(previous.getEndAt())) {
                add(violations, "SHIFT_OVERLAP", "ScheduleAssignment", current.getId(),
                        "An employee is assigned to overlapping shifts.");
            } else if (minimumRest != null
                    && Duration.between(previous.getEndAt(), current.getStartAt()).toHours() < minimumRest) {
                add(violations, "MINIMUM_REST_VIOLATION", "ScheduleAssignment", current.getId(),
                        "The rest period between consecutive shifts is below the configured minimum.");
            }
        }
    }

    private void verifyDailyAndWeeklyHours(Schedule schedule, List<ScheduleAssignment> assignments,
                                           List<Violation> violations) {
        Integer dailyLimit = ruleValue(schedule, WorkforceRuleType.H06_MAX_DAILY_HOURS);
        Integer weeklyLimit = ruleValue(schedule, WorkforceRuleType.H06_MAX_WEEKLY_HOURS);
        Map<LocalDate, Double> dailyHours = new HashMap<>();
        Map<LocalDate, Double> weeklyHours = new HashMap<>();
        for (ScheduleAssignment assignment : assignments) {
            LocalDate date = assignment.getWorkDate();
            double hours = workedHours(assignment);
            dailyHours.merge(date, hours, Double::sum);
            weeklyHours.merge(date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                    hours, Double::sum);
        }
        if (dailyLimit != null) {
            dailyHours.forEach((date, hours) -> {
                if (hours > dailyLimit) {
                    add(violations, "MAX_DAILY_HOURS_EXCEEDED", "Employee", employeeId(assignments),
                            "An employee exceeds the configured daily hours limit on " + date + ".");
                }
            });
        }
        if (weeklyLimit != null) {
            weeklyHours.forEach((week, hours) -> {
                if (isCompleteScheduleWeek(week, schedule) && hours > weeklyLimit) {
                    add(violations, "MAX_WEEKLY_HOURS_EXCEEDED", "Employee", employeeId(assignments),
                            "An employee exceeds the configured weekly hours limit for the week of " + week + ".");
                }
            });
        }
    }

    private void verifyConsecutiveDays(Schedule schedule, List<ScheduleAssignment> assignments,
                                       List<Violation> violations) {
        Integer maximum = ruleValue(schedule, WorkforceRuleType.H07_MAX_CONSECUTIVE_DAYS);
        if (maximum == null) {
            return;
        }
        Set<LocalDate> workDays = new HashSet<>();
        assignments.forEach(value -> workDays.add(value.getWorkDate()));
        List<LocalDate> sorted = workDays.stream().sorted().toList();
        int consecutive = 0;
        LocalDate previous = null;
        for (LocalDate day : sorted) {
            consecutive = previous != null && previous.plusDays(1).equals(day) ? consecutive + 1 : 1;
            if (consecutive > maximum) {
                add(violations, "MAX_CONSECUTIVE_DAYS_EXCEEDED", "Employee", employeeId(assignments),
                        "An employee exceeds the configured maximum consecutive work days.");
                return;
            }
            previous = day;
        }
    }

    private void verifyWeeklyRest(Schedule schedule, List<ScheduleAssignment> assignments, ZoneId zone,
                                 List<Violation> violations) {
        Integer minimumRest = ruleValue(schedule, WorkforceRuleType.H08_MIN_WEEKLY_REST_HOURS);
        if (minimumRest == null) {
            return;
        }
        LocalDate week = schedule.getStartDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.MONDAY));
        while (!week.plusDays(6).isAfter(schedule.getEndDate())) {
            Instant start = week.atStartOfDay(zone).toInstant();
            Instant end = week.plusWeeks(1).atStartOfDay(zone).toInstant();
            List<ScheduleAssignment> ordered = assignments.stream()
                    .filter(value -> value.getStartAt().isBefore(end) && value.getEndAt().isAfter(start))
                    .sorted(Comparator.comparing(ScheduleAssignment::getStartAt)).toList();
            if (ordered.isEmpty()) {
                week = week.plusWeeks(1);
                continue;
            }
            Instant cursor = start;
            Duration longestRest = Duration.ZERO;
            for (ScheduleAssignment assignment : ordered) {
                Instant shiftStart = assignment.getStartAt().isBefore(start) ? start : assignment.getStartAt();
                Instant shiftEnd = assignment.getEndAt().isAfter(end) ? end : assignment.getEndAt();
                if (shiftStart.isAfter(cursor)) {
                    longestRest = max(longestRest, Duration.between(cursor, shiftStart));
                }
                if (shiftEnd.isAfter(cursor)) {
                    cursor = shiftEnd;
                }
            }
            longestRest = max(longestRest, Duration.between(cursor, end));
            if (longestRest.toHours() < minimumRest) {
                add(violations, "MIN_WEEKLY_REST_VIOLATION", "Employee", employeeId(assignments),
                        "An employee does not receive the configured weekly rest period for the week of "
                                + week + ".");
            }
            week = week.plusWeeks(1);
        }
    }

    private void verifyNightShiftMaximum(Schedule schedule, List<ScheduleAssignment> assignments,
                                         List<Violation> violations) {
        Integer maximum = ruleValue(schedule, WorkforceRuleType.MAX_NIGHT_SHIFTS_PER_WEEK);
        if (maximum == null) {
            return;
        }
        Map<LocalDate, Set<String>> weeklyNightShifts = new HashMap<>();
        assignments.stream()
                .filter(value -> value.getShiftTemplate() != null
                        && value.getShiftTemplate().getCategory() == ShiftCategory.NIGHT)
                .forEach(value -> weeklyNightShifts.computeIfAbsent(
                        value.getWorkDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                        ignored -> new HashSet<>()).add(value.getWorkDate() + ":"
                        + Objects.toString(value.getShiftTemplate().getId(), value.getStartAt().toString())));
        weeklyNightShifts.forEach((week, shifts) -> {
            if (shifts.size() > maximum) {
                add(violations, "MAX_NIGHT_SHIFTS_EXCEEDED", "Employee", employeeId(assignments),
                        "An employee exceeds the configured maximum night shifts for the week of " + week + ".");
            }
        });
    }

    private void verifyContractHourBounds(Schedule schedule, List<ScheduleAssignment> assignments,
                                          List<EmployeeContract> contracts, List<Violation> violations) {
        Map<LocalDate, Double> weeklyHours = new HashMap<>();
        assignments.forEach(value -> weeklyHours.merge(
                value.getWorkDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                workedHours(value), Double::sum));
        Integer configuredMinimum = ruleValue(schedule, WorkforceRuleType.H09_MIN_CONTRACT_HOURS);
        Integer configuredMaximum = ruleValue(schedule, WorkforceRuleType.H09_MAX_CONTRACT_HOURS);
        for (Map.Entry<LocalDate, Double> week : weeklyHours.entrySet()) {
            LocalDate weekEnd = week.getKey().plusDays(6);
            if (!isCompleteScheduleWeek(week.getKey(), schedule)) {
                continue;
            }
            if (configuredMinimum != null && week.getValue() < configuredMinimum) {
                add(violations, "RULE_MIN_CONTRACT_HOURS_NOT_MET", "Employee", employeeId(assignments),
                        "An employee is below the configured weekly minimum for the week of " + week.getKey() + ".");
            }
            if (configuredMaximum != null && week.getValue() > configuredMaximum) {
                add(violations, "RULE_MAX_CONTRACT_HOURS_EXCEEDED", "Employee", employeeId(assignments),
                        "An employee exceeds the configured weekly maximum for the week of " + week.getKey() + ".");
            }
            EmployeeContract contract = contracts.stream()
                    .filter(value -> value.getEmployee() != null
                            && Objects.equals(value.getEmployee().getId(), employeeId(assignments))
                            && Boolean.TRUE.equals(value.getActive())
                            && (value.getStartDate() == null || !value.getStartDate().isAfter(week.getKey()))
                            && (value.getEndDate() == null || !value.getEndDate().isBefore(weekEnd)))
                    .findFirst().orElse(null);
            if (contract != null && contract.getMinimumHoursPerWeek() != null
                    && week.getValue() < contract.getMinimumHoursPerWeek().doubleValue()) {
                add(violations, "CONTRACT_MIN_HOURS_NOT_MET", "EmployeeContract", contract.getId(),
                        "An employee is below the active contract's weekly minimum hours.");
            }
            if (contract != null && contract.getMaximumHoursPerWeek() != null
                    && week.getValue() > contract.getMaximumHoursPerWeek().doubleValue()) {
                add(violations, "CONTRACT_MAX_HOURS_EXCEEDED", "EmployeeContract", contract.getId(),
                        "An employee exceeds the active contract's weekly maximum hours.");
            }
        }
    }

    private boolean isCompleteScheduleWeek(LocalDate weekStart, Schedule schedule) {
        return !weekStart.isBefore(schedule.getStartDate())
                && !weekStart.plusDays(6).isAfter(schedule.getEndDate());
    }

    private void verifyCoverage(Schedule schedule, List<ScheduleAssignment> assignments,
                                List<CoverageRequirement> requirements,
                                List<WorkforceCalendarEntry> calendarEntries, List<Violation> violations) {
        for (CoverageRequirement requirement : requirements) {
            if (!Boolean.TRUE.equals(requirement.getActive()) || requirement.getSite() == null
                    || !Objects.equals(requirement.getSite().getId(), schedule.getSite().getId())) {
                continue;
            }
            LocalDate first = later(schedule.getStartDate(),
                    requirement.getStartDate() == null ? schedule.getStartDate() : requirement.getStartDate());
            LocalDate last = earlier(schedule.getEndDate(),
                    requirement.getEndDate() == null ? schedule.getEndDate() : requirement.getEndDate());
            for (LocalDate date = first; !date.isAfter(last); date = date.plusDays(1)) {
                if (!matchesDay(requirement.getDayType(), date.getDayOfWeek())
                        || isClosed(date, schedule, calendarEntries)) {
                    continue;
                }
                LocalDate coverageDate = date;
                long assigned = assignments.stream().filter(value -> value.getWorkDate().equals(coverageDate)
                        && value.getPosition() != null && requirement.getPosition() != null
                        && Objects.equals(value.getPosition().getId(), requirement.getPosition().getId())
                        && value.getShiftTemplate() != null && requirement.getShiftTemplate() != null
                        && Objects.equals(value.getShiftTemplate().getId(), requirement.getShiftTemplate().getId()))
                        .count();
                if (assigned < requirement.getMinimum()) {
                    add(violations, "MINIMUM_COVERAGE_NOT_MET", "CoverageRequirement", requirement.getId(),
                            "Coverage is " + assigned + "/" + requirement.getMinimum() + " for " + date + ".");
                }
            }
        }
    }

    private boolean hasRequiredSkills(Employee employee, ScheduleAssignment assignment,
                                      CoverageRequirement requirement) {
        Set<Skill> required = new HashSet<>();
        if (assignment.getPosition() != null && assignment.getPosition().getRequiredSkills() != null) {
            required.addAll(assignment.getPosition().getRequiredSkills());
        }
        if (requirement != null && requirement.getSkillNeeds() != null) {
            requirement.getSkillNeeds().stream().map(CoverageSkillNeed::getSkill)
                    .filter(Objects::nonNull).forEach(required::add);
        }
        for (Skill skill : required) {
            if (skill.getId() == null || employee.getSkills() == null || employee.getSkills().stream()
                    .noneMatch(value -> value.getSkill() != null
                            && Objects.equals(value.getSkill().getId(), skill.getId())
                            && validForShift(value.getValidFrom(), value.getValidTo(), assignment))) {
                return false;
            }
        }
        if (requirement == null || requirement.getSkillNeeds() == null) {
            return true;
        }
        return requirement.getSkillNeeds().stream().allMatch(need -> employee.getSkills() != null
                && employee.getSkills().stream().anyMatch(value -> value.getSkill() != null
                && need.getSkill() != null && Objects.equals(value.getSkill().getId(), need.getSkill().getId())
                && value.getLevel() != null && need.getMinimumLevel() != null
                && value.getLevel() >= need.getMinimumLevel()
                && validForShift(value.getValidFrom(), value.getValidTo(), assignment)));
    }

    private boolean validForShift(LocalDate validFrom, LocalDate validTo, ScheduleAssignment assignment) {
        String timezone = assignment.getSchedule() == null || assignment.getSchedule().getSite() == null
                ? null : assignment.getSchedule().getSite().getTimezone();
        ZoneId zone = timezone == null || timezone.isBlank() ? ZoneId.of("UTC") : ZoneId.of(timezone);
        LocalDate lastShiftDay = assignment.getEndAt().minusNanos(1).atZone(zone).toLocalDate();
        return (validFrom == null || !validFrom.isAfter(assignment.getWorkDate()))
                && (validTo == null || !validTo.isBefore(lastShiftDay));
    }

    private CoverageRequirement requirementFor(ScheduleAssignment assignment,
                                                Map<Long, CoverageRequirement> requirements) {
        if (assignment.getSourceTaskId() == null) {
            return null;
        }
        Matcher matcher = TASK_ID.matcher(assignment.getSourceTaskId());
        return matcher.matches() ? requirements.get(Long.valueOf(matcher.group(1))) : null;
    }

    private boolean isHardUnavailable(Employee employee, ScheduleAssignment assignment, LocalDate workDate,
                                     ZoneId zone, List<EmployeeAvailability> availabilities,
                                     List<EmployeeAvailabilityBlock> blocks) {
        boolean weeklyUnavailable = availabilities.stream().anyMatch(value -> value.getEmployee() != null
                && Objects.equals(value.getEmployee().getId(), employee.getId())
                && value.getKind() == AvailabilityKind.UNAVAILABLE
                && Boolean.TRUE.equals(value.getMandatory())
                && Objects.equals(value.getDayOfWeek(), workDate.getDayOfWeek().getValue())
                && (value.getValidFrom() == null || !workDate.isBefore(value.getValidFrom()))
                && (value.getValidTo() == null || !workDate.isAfter(value.getValidTo()))
                && overlapsWeekly(value.getStartTime(), value.getEndTime(), assignment, workDate, zone));
        if (weeklyUnavailable) {
            return true;
        }
        return blocks.stream().filter(value -> value.getEmployee() != null
                        && Objects.equals(value.getEmployee().getId(), employee.getId()))
                .filter(EmployeeAvailabilityBlock::isHardConstraint)
                .anyMatch(value -> {
                    Instant starts = value.getStartsAt().atZone(zone).toInstant();
                    Instant ends = value.getEndsAt().atZone(zone).toInstant();
                    return overlaps(starts, ends, assignment.getStartAt(), assignment.getEndAt());
                });
    }

    private boolean overlapsWeekly(LocalTime start, LocalTime end, ScheduleAssignment assignment,
                                  LocalDate date, ZoneId zone) {
        if (start == null || end == null) {
            return false;
        }
        LocalDate endDate = end.isAfter(start) ? date : date.plusDays(1);
        Instant unavailableStart = date.atTime(start).atZone(zone).toInstant();
        Instant unavailableEnd = endDate.atTime(end).atZone(zone).toInstant();
        return overlaps(unavailableStart, unavailableEnd, assignment.getStartAt(), assignment.getEndAt());
    }

    private boolean isOnApprovedLeave(Employee employee, LocalDate date, List<LeaveRequest> leaves) {
        return leaves.stream().anyMatch(value -> value.getEmployee() != null
                && Objects.equals(value.getEmployee().getId(), employee.getId())
                && value.getStatus() == LeaveRequestStatus.APPROVED
                && value.getStartDate() != null && value.getEndDate() != null
                && !date.isBefore(value.getStartDate()) && !date.isAfter(value.getEndDate()));
    }

    private boolean hasActiveContract(Employee employee, LocalDate date, List<EmployeeContract> contracts) {
        return contracts.stream().anyMatch(value -> value.getEmployee() != null
                && Objects.equals(value.getEmployee().getId(), employee.getId())
                && Boolean.TRUE.equals(value.getActive())
                && (value.getStartDate() == null || !date.isBefore(value.getStartDate()))
                && (value.getEndDate() == null || !date.isAfter(value.getEndDate())));
    }

    private boolean isClosed(LocalDate date, Schedule schedule, List<WorkforceCalendarEntry> calendarEntries) {
        return calendarEntries.stream().anyMatch(value -> Boolean.TRUE.equals(value.getExcludeFromPlanning())
                && (value.getSite() == null || Objects.equals(value.getSite().getId(), schedule.getSite().getId()))
                && value.getType() == CalendarEntryType.CLOSURE
                && value.getStartDate() != null && value.getEndDate() != null
                && !date.isBefore(value.getStartDate()) && !date.isAfter(value.getEndDate()));
    }

    private boolean matchesDay(CoverageDayType type, DayOfWeek day) {
        return type == null || type == CoverageDayType.EVERY_DAY
                || (type == CoverageDayType.WEEKDAY && day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY)
                || (type == CoverageDayType.WEEKEND && (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY));
    }

    private boolean overlaps(Instant leftStart, Instant leftEnd, Instant rightStart, Instant rightEnd) {
        return leftStart.isBefore(rightEnd) && rightStart.isBefore(leftEnd);
    }

    private double workedHours(ScheduleAssignment assignment) {
        long minutes = ChronoUnit.MINUTES.between(assignment.getStartAt(), assignment.getEndAt());
        Integer pause = assignment.getShiftTemplate() == null ? null : assignment.getShiftTemplate().getPauseMinutes();
        return Math.max(0, minutes - (pause == null ? 0 : pause)) / 60.0;
    }

    private Long employeeId(List<ScheduleAssignment> assignments) {
        return assignments.isEmpty() || assignments.get(0).getEmployee() == null
                ? null : assignments.get(0).getEmployee().getId();
    }

    private Integer ruleValue(Schedule schedule, WorkforceRuleType type) {
        if (schedule.getRuleSet() == null || schedule.getRuleSet().getRules() == null) {
            return null;
        }
        return schedule.getRuleSet().getRules().stream().filter(Objects::nonNull)
                .filter(rule -> rule.getType() == type).map(WorkforceRule::getValue)
                .filter(Objects::nonNull).findFirst().orElse(null);
    }

    private LocalDate later(LocalDate left, LocalDate right) {
        return left.isAfter(right) ? left : right;
    }

    private LocalDate earlier(LocalDate left, LocalDate right) {
        return left.isBefore(right) ? left : right;
    }

    private Duration max(Duration left, Duration right) {
        return left.compareTo(right) >= 0 ? left : right;
    }

    private void add(List<Violation> violations, String code, String type, Object id, String message) {
        violations.add(new Violation(code, type, id == null ? null : String.valueOf(id), message));
    }
}
