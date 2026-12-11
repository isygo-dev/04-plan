package eu.isygoit.service.impl;

import eu.isygoit.enums.AvailabilityKind;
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

/**
 * Independent checks for schedule assignments that do not call Plan Core.
 */
public class ScheduleVerifier {

    private static final Pattern TASK_ID = Pattern.compile("^coverage-(\\d+)-\\d{4}-\\d{2}-\\d{2}-\\d+$");

    public record Violation(String code, String objectType, String objectId, String message) {
    }

    public List<Violation> verify(Schedule schedule, List<ScheduleAssignment> assignments,
                                  List<CoverageRequirement> requirements,
                                  List<EmployeeAvailability> availabilities,
                                  List<EmployeeAvailabilityBlock> blocks,
                                  List<LeaveRequest> leaves,
                                  List<EmployeeContract> contracts,
                                  List<WorkforceCalendarEntry> calendarEntries) {
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        List<Violation> violations = new ArrayList<>();
        Map<Long, CoverageRequirement> requirementsById = new HashMap<>();
        requirements.stream().filter(value -> value.getId() != null)
                .forEach(value -> requirementsById.put(value.getId(), value));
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
            CoverageRequirement requirement = requirementFor(assignment, requirementsById);
            if (!hasRequiredSkills(employee, assignment, requirement)) {
                add(violations, "REQUIRED_SKILL_MISSING", "ScheduleAssignment", assignment.getId(),
                        "An assigned employee does not have every required skill at the required level and validity dates.");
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
        return violations.stream().distinct()
                .sorted(Comparator.comparing(Violation::code).thenComparing(Violation::objectId,
                        Comparator.nullsFirst(Comparator.naturalOrder())))
                .toList();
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
                if (hours > weeklyLimit) {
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
        Map<LocalDate, List<ScheduleAssignment>> weeks = new HashMap<>();
        assignments.forEach(value -> weeks.computeIfAbsent(
                value.getWorkDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                ignored -> new ArrayList<>()).add(value));
        for (Map.Entry<LocalDate, List<ScheduleAssignment>> entry : weeks.entrySet()) {
            Instant start = entry.getKey().atStartOfDay(zone).toInstant();
            Instant end = entry.getKey().plusWeeks(1).atStartOfDay(zone).toInstant();
            List<ScheduleAssignment> ordered = entry.getValue().stream()
                    .sorted(Comparator.comparing(ScheduleAssignment::getStartAt)).toList();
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
                                + entry.getKey() + ".");
            }
        }
    }

    private void verifyNightShiftMaximum(Schedule schedule, List<ScheduleAssignment> assignments,
                                         List<Violation> violations) {
        Integer maximum = ruleValue(schedule, WorkforceRuleType.MAX_NIGHT_SHIFTS_PER_WEEK);
        if (maximum == null) {
            return;
        }
        Map<LocalDate, Long> weeklyNightShifts = new HashMap<>();
        assignments.stream()
                .filter(value -> value.getShiftTemplate() != null
                        && value.getShiftTemplate().getCategory() == ShiftCategory.NIGHT)
                .forEach(value -> weeklyNightShifts.merge(
                        value.getWorkDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)),
                        1L, Long::sum));
        weeklyNightShifts.forEach((week, count) -> {
            if (count > maximum) {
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
            if (week.getKey().isBefore(schedule.getStartDate()) || weekEnd.isAfter(schedule.getEndDate())) {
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
                            "The minimum coverage is not met for " + date + ".");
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
