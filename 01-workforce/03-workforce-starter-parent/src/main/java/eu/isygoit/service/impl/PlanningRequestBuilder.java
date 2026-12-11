package eu.isygoit.service.impl;

import eu.isygoit.dto.request.*;
import eu.isygoit.dto.request.params.*;
import eu.isygoit.enums.AvailabilityKind;
import eu.isygoit.enums.IEnumEnforcement;
import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.enums.WorkforceRuleType;
import eu.isygoit.model.*;
import org.springframework.stereotype.Component;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;

@Component
public class PlanningRequestBuilder {
    public record BuildResult(PlanningRequest request, List<String> warnings) {
        public BuildResult {
            warnings = List.copyOf(warnings);
        }
    }

    public BuildResult build(Schedule schedule, List<Employee> employees,
                             List<CoverageRequirement> requirements,
                             List<EmployeeAvailability> availabilities,
                             List<EmployeeAvailabilityBlock> blocks,
                             List<LeaveRequest> leaves,
                             List<EmployeeContract> contracts,
                             List<WorkforceCalendarEntry> calendarEntries,
                             List<EmployeePreference> preferences,
                             List<ScheduleAssignment> lockedAssignments) {
        Objects.requireNonNull(schedule, "schedule");
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        Instant horizonStart = schedule.getStartDate().atStartOfDay(zone).toInstant();
        Instant horizonEnd = schedule.getEndDate().plusDays(1).atStartOfDay(zone).toInstant();
        Horizon horizon = new Horizon(horizonStart, horizonEnd, 60);
        List<String> warnings = new ArrayList<>();
        if (preferences.stream().anyMatch(preference -> preference != null
                && Boolean.TRUE.equals(preference.getActive()) && Boolean.TRUE.equals(preference.getAvoid()))) {
            warnings.add("PREFERENCE_AVOID_UNSUPPORTED");
        }

        List<Employee> sortedEmployees = employees.stream()
                .filter(employee -> employee.getId() != null)
                .filter(employee -> employee.getSite() != null
                        && Objects.equals(employee.getSite().getId(), schedule.getSite().getId()))
                .filter(employee -> eligibleDuringSchedule(employee, schedule, contracts))
                .sorted(Comparator.comparing(Employee::getId))
                .toList();
        List<CoverageRequirement> sortedRequirements = requirements.stream()
                .filter(requirement -> Boolean.TRUE.equals(requirement.getActive()))
                .filter(requirement -> requirement.getSite() != null
                        && Objects.equals(requirement.getSite().getId(), schedule.getSite().getId()))
                .sorted(Comparator.comparing(CoverageRequirement::getId,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        List<Resource> resources = new ArrayList<>();
        Map<Long, String> resourceIds = new HashMap<>();
        for (Employee employee : sortedEmployees) {
            String resourceId = resourceId(schedule.getId(), employee.getId());
            resourceIds.put(employee.getId(), resourceId);
            resources.add(new Resource(resourceId, "employee", null, 1, skillCodes(employee, schedule),
                    Set.of(), null, unavailable(employee, schedule, zone, horizonStart, horizonEnd,
                    availabilities, blocks, leaves), 0.0, 0.0, null, null, Map.of()));
        }

        List<Task> tasks = new ArrayList<>();
        Set<String> taskIds = new HashSet<>();
        for (CoverageRequirement requirement : sortedRequirements) {
            LocalDate first = later(schedule.getStartDate(),
                    requirement.getStartDate() == null ? schedule.getStartDate() : requirement.getStartDate());
            LocalDate last = earlier(schedule.getEndDate(),
                    requirement.getEndDate() == null ? schedule.getEndDate() : requirement.getEndDate());
            if (first.isAfter(last)) {
                continue;
            }
            for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
                if (!matchesDay(requirement.getDayType(), day.getDayOfWeek())
                        || isClosed(day, schedule, calendarEntries)) {
                    continue;
                }
                ShiftTemplate shift = requirement.getShiftTemplate();
                Instant start = day.atTime(shift.getStartTime()).atZone(zone).toInstant();
                LocalDate endDay = shift.getEndTime().isAfter(shift.getStartTime())
                        ? day : day.plusDays(1);
                Instant end = endDay.atTime(shift.getEndTime()).atZone(zone).toInstant();
                long ticks = ChronoUnit.SECONDS.between(start, end) / 60;
                if (ticks <= 0 || !horizon.isAligned(start) || !horizon.isAligned(end)) {
                    warnings.add("SHIFT_TIME_NOT_REPRESENTABLE:" + requirement.getId() + ":" + day);
                    continue;
                }
                if (shift.getPauseMinutes() != null && shift.getPauseMinutes() > 0) {
                    warnings.add("SHIFT_PAUSE_NOT_MODELED:" + shift.getId());
                }
                LocalDate workDate = day;
                List<String> eligible = sortedEmployees.stream()
                        .filter(employee -> eligible(employee, workDate, contracts))
                        .filter(employee -> qualifies(employee, requirement, workDate))
                        .map(employee -> resourceIds.get(employee.getId()))
                        .toList();
                if (eligible.isEmpty()) {
                    warnings.add("NO_QUALIFIED_EMPLOYEE:" + requirement.getId() + ":" + day);
                    continue;
                }
                for (int ordinal = 0; ordinal < requirement.getMinimum(); ordinal++) {
                    addTask(tasks, taskIds, requirement, day, ordinal, start, end, (int) ticks,
                            eligible, schedule.getId(), false, 1, preferences);
                }
                int target = Math.max(requirement.getMinimum(), requirement.getTarget());
                for (int ordinal = requirement.getMinimum(); ordinal < target; ordinal++) {
                    addTask(tasks, taskIds, requirement, day, ordinal, start, end, (int) ticks,
                            eligible, schedule.getId(), true, 1, preferences);
                }
            }
        }

        List<InitialAssignment> initialAssignments = new ArrayList<>();
        if (lockedAssignments != null) {
            lockedAssignments.stream()
                    .filter(value -> value.getEmployee() != null && value.getEmployee().getId() != null)
                    .sorted(Comparator.comparing(ScheduleAssignment::getSourceTaskId,
                            Comparator.nullsLast(Comparator.naturalOrder())))
                    .filter(value -> taskIds.contains(value.getSourceTaskId()))
                    .forEach(value -> initialAssignments.add(new InitialAssignment(value.getSourceTaskId(),
                            value.getStartAt(),
                            List.of(resourceId(schedule.getId(), value.getEmployee().getId())),
                            Boolean.TRUE.equals(value.getLocked()))));
        }

        List<Constraint> constraints = constraints(schedule, warnings);
        addContractHourLimits(constraints, sortedEmployees, contracts, resourceIds, schedule, warnings);
        List<Objective> objectives = initialAssignments.isEmpty() ? List.of()
                : List.of(new Objective("workforce-plan-stability", "minimize_plan_changes", 1,
                2, null, ConstraintScope.all(),
                Map.of("startDeviationWeight", 1, "resourceChangeWeight", 20)));
        SolverOptions options = new SolverOptions(schedule.getEngine(), schedule.getMaxTimeSeconds(), 1,
                schedule.getSeed(), false, List.of(), true, null, null, null,
                null, null, true, false, null, null, null);
        String clientRef = "workforce-schedule-" + schedule.getId()
                + "-" + Objects.requireNonNullElse(schedule.getGenerationAttempt(), 0);
        PlanningRequest request = new PlanningRequest(
                new PlanningMeta(clientRef, PlanningMeta.SCHEMA_VERSION, "workforce", null, zone.getId()),
                null, horizon, null, null, null, resources, tasks, constraints, objectives,
                options, new InitialSolution(initialAssignments));
        return new BuildResult(request, warnings.stream().distinct().sorted().toList());
    }

    private void addTask(List<Task> tasks, Set<String> taskIds, CoverageRequirement requirement, LocalDate day,
                         int ordinal, Instant start, Instant end, int durationTicks, List<String> eligible,
                         Long scheduleId, boolean optional, long prize,
                         List<EmployeePreference> preferences) {
        String taskId = taskId(requirement.getId(), day, ordinal);
        if (!taskIds.add(taskId)) {
            throw new IllegalStateException("Duplicate deterministic task id.");
        }
        List<Preference> taskPreferences = new ArrayList<>();
        for (EmployeePreference preference : preferences) {
            if (preference == null || !Boolean.TRUE.equals(preference.getActive())
                    || Boolean.TRUE.equals(preference.getAvoid())
                    || preference.getEmployee() == null
                    || preference.getEmployee().getId() == null
                    || !eligible.contains(resourceId(scheduleId, preference.getEmployee().getId()))
                    || !Objects.equals(preference.getDayOfWeek(), day.getDayOfWeek().getValue())
                    || (preference.getShiftCode() != null && !preference.getShiftCode().isBlank()
                    && !preference.getShiftCode().equalsIgnoreCase(requirement.getShiftTemplate().getName()))) {
                continue;
            }
            taskPreferences.add(new Preference(Preference.Kind.RESOURCE,
                    resourceId(scheduleId, preference.getEmployee().getId()), null, preference.getWeight()));
        }
        taskPreferences.sort(Comparator.comparing(Preference::resourceId,
                Comparator.nullsLast(Comparator.naturalOrder())));
        ResourceSelector selector = new ResourceSelector(eligible, null, null, null, null, null);
        Task task = new Task(taskId, "shift", null, durationTicks, null, 1, 0, !optional, prize,
                List.of(new ResourceRequirement("employee", selector, 1, 1)),
                start, end, null, null, null, null, null, Set.of(), taskPreferences, Map.of());
        tasks.add(task);
    }

    private List<Constraint> constraints(Schedule schedule, List<String> warnings) {
        List<Constraint> result = new ArrayList<>();
        for (WorkforceRule rule : schedule.getRuleSet().getRules()) {
            if (rule == null || rule.getType() == null || rule.getValue() == null || rule.getValue() < 0) {
                continue;
            }
            Map<String, Object> params = null;
            String type = null;
            switch (rule.getType()) {
                case H05_MIN_REST_HOURS -> {
                    type = "min_rest";
                    params = Map.of("minRestTicks", Math.multiplyExact(rule.getValue(), 60));
                }
                case H06_MAX_DAILY_HOURS -> {
                    type = "max_load_per_period";
                    params = Map.of("period", new PeriodSpec(PeriodSpec.Unit.DAY, null),
                            "metric", LoadMetric.TICKS, "max", Math.multiplyExact(rule.getValue(), 60));
                }
                case H06_MAX_WEEKLY_HOURS -> {
                    type = "max_load_per_period";
                    params = Map.of("period", new PeriodSpec(PeriodSpec.Unit.WEEK, null),
                            "metric", LoadMetric.TICKS, "max", Math.multiplyExact(rule.getValue(), 60));
                }
                case H07_MAX_CONSECUTIVE_DAYS -> {
                    type = "max_consecutive";
                    params = Map.of("period", new PeriodSpec(PeriodSpec.Unit.DAY, null), "max", rule.getValue());
                }
                case H09_MIN_CONTRACT_HOURS -> {
                    if (rule.getValue() > 0) {
                        type = "max_load_per_period";
                        params = Map.of("period", new PeriodSpec(PeriodSpec.Unit.WEEK, null),
                                "metric", LoadMetric.TICKS, "min", Math.multiplyExact(rule.getValue(), 60));
                    }
                }
                case H09_MAX_CONTRACT_HOURS -> {
                    type = "max_load_per_period";
                    params = Map.of("period", new PeriodSpec(PeriodSpec.Unit.WEEK, null),
                            "metric", LoadMetric.TICKS, "max", Math.multiplyExact(rule.getValue(), 60));
                }
                default -> {
                    warnings.add("UNSUPPORTED_WORKFORCE_RULE:" + rule.getType().name());
                }
            }
            if (type != null) {
                result.add(new Constraint("workforce-" + rule.getType().name().toLowerCase(Locale.ROOT),
                        type, IEnumEnforcement.Types.STRICTLY_REQUIRED, ConstraintScope.all(), params,
                        null, 0, null));
            }
        }
        return result;
    }

    private void addContractHourLimits(List<Constraint> constraints, List<Employee> employees,
                                       List<EmployeeContract> contracts, Map<Long, String> resourceIds,
                                       Schedule schedule, List<String> warnings) {
        for (Employee employee : employees) {
            List<EmployeeContract> activeContracts = contracts.stream().filter(contract -> contract.getEmployee() != null
                            && Objects.equals(contract.getEmployee().getId(), employee.getId())
                            && Boolean.TRUE.equals(contract.getActive())
                            && !contract.getStartDate().isAfter(schedule.getEndDate())
                            && (contract.getEndDate() == null || !contract.getEndDate().isBefore(schedule.getStartDate())))
                    .toList();
            List<EmployeeContract> withLimits = activeContracts.stream()
                    .filter(contract -> contract.getMinimumHoursPerWeek() != null
                            || contract.getMaximumHoursPerWeek() != null)
                    .toList();
            if (withLimits.isEmpty()) {
                continue;
            }
            boolean coversSchedule = withLimits.size() == 1
                    && !withLimits.get(0).getStartDate().isAfter(schedule.getStartDate())
                    && (withLimits.get(0).getEndDate() == null
                    || !withLimits.get(0).getEndDate().isBefore(schedule.getEndDate()));
            if (!coversSchedule) {
                warnings.add("CONTRACT_LIMIT_PERIOD_UNSUPPORTED:" + employee.getId());
                continue;
            }
            EmployeeContract contract = withLimits.get(0);
            Map<String, Object> params = new HashMap<>();
            params.put("period", new PeriodSpec(PeriodSpec.Unit.WEEK, null));
            params.put("metric", LoadMetric.TICKS);
            try {
                if (contract.getMinimumHoursPerWeek() != null) {
                    params.put("min", contract.getMinimumHoursPerWeek()
                            .multiply(java.math.BigDecimal.valueOf(60)).intValueExact());
                }
                if (contract.getMaximumHoursPerWeek() != null) {
                    params.put("max", contract.getMaximumHoursPerWeek()
                            .multiply(java.math.BigDecimal.valueOf(60)).intValueExact());
                }
            } catch (ArithmeticException exception) {
                warnings.add("CONTRACT_MAX_NOT_REPRESENTABLE:" + employee.getId());
                continue;
            }
            constraints.add(new Constraint("contract-hours-week-" + employee.getId(),
                    "max_load_per_period", IEnumEnforcement.Types.STRICTLY_REQUIRED,
                    new ConstraintScope("resource", resourceIds.get(employee.getId())),
                    params, null, 0, null));
        }
    }

    private List<TimeWindow> unavailable(Employee employee, Schedule schedule, ZoneId zone,
                                         Instant horizonStart, Instant horizonEnd,
                                         List<EmployeeAvailability> availabilities,
                                         List<EmployeeAvailabilityBlock> blocks, List<LeaveRequest> leaves) {
        List<TimeWindow> windows = new ArrayList<>();
        for (EmployeeAvailability availability : availabilities) {
            if (availability.getEmployee() == null
                    || !Objects.equals(availability.getEmployee().getId(), employee.getId())
                    || !availability.isHardConstraint()) {
                continue;
            }
            for (LocalDate day = schedule.getStartDate(); !day.isAfter(schedule.getEndDate()); day = day.plusDays(1)) {
                if (day.getDayOfWeek().getValue() != availability.getDayOfWeek()
                        || (availability.getValidFrom() != null && day.isBefore(availability.getValidFrom()))
                        || (availability.getValidTo() != null && day.isAfter(availability.getValidTo()))) {
                    continue;
                }
                LocalDate endDay = availability.getEndTime().isAfter(availability.getStartTime())
                        ? day : day.plusDays(1);
                addWindow(windows, day.atTime(availability.getStartTime()).atZone(zone).toInstant(),
                        endDay.atTime(availability.getEndTime()).atZone(zone).toInstant(), horizonStart, horizonEnd);
            }
        }
        for (EmployeeAvailabilityBlock block : blocks) {
            if (block.getEmployee() == null || !Objects.equals(block.getEmployee().getId(), employee.getId())
                    || !block.isHardConstraint()) {
                continue;
            }
            addWindow(windows, block.getStartsAt().atZone(zone).toInstant(),
                    block.getEndsAt().atZone(zone).toInstant(), horizonStart, horizonEnd);
        }
        for (LeaveRequest leave : leaves) {
            if (leave.getEmployee() == null || !Objects.equals(leave.getEmployee().getId(), employee.getId())
                    || leave.getStatus() != LeaveRequestStatus.APPROVED) {
                continue;
            }
            addWindow(windows, leave.getStartDate().atStartOfDay(zone).toInstant(),
                    leave.getEndDate().plusDays(1).atStartOfDay(zone).toInstant(), horizonStart, horizonEnd);
        }
        return windows.stream().distinct().sorted(Comparator.comparing(TimeWindow::start)
                .thenComparing(TimeWindow::end)).toList();
    }

    private void addWindow(List<TimeWindow> windows, Instant start, Instant end, Instant horizonStart,
                           Instant horizonEnd) {
        Instant clippedStart = start.isBefore(horizonStart) ? horizonStart : start;
        Instant clippedEnd = end.isAfter(horizonEnd) ? horizonEnd : end;
        if (clippedStart.isBefore(clippedEnd)) {
            windows.add(new TimeWindow(clippedStart, clippedEnd));
        }
    }

    private boolean eligible(Employee employee, LocalDate day, List<EmployeeContract> contracts) {
        return employee.isEligibleForPlanning(day) && contracts.stream().anyMatch(contract ->
                contract.getEmployee() != null && Objects.equals(contract.getEmployee().getId(), employee.getId())
                        && Boolean.TRUE.equals(contract.getActive())
                        && (contract.getStartDate() == null || !day.isBefore(contract.getStartDate()))
                        && (contract.getEndDate() == null || !day.isAfter(contract.getEndDate())));
    }

    private boolean qualifies(Employee employee, CoverageRequirement requirement, LocalDate day) {
        if (requirement.getPosition().getRequiredSkills() != null) {
            for (Skill skill : requirement.getPosition().getRequiredSkills()) {
                if (!hasSkill(employee, skill.getId(), 1, day)) {
                    return false;
                }
            }
        }
        if (requirement.getSkillNeeds() != null) {
            for (CoverageSkillNeed need : requirement.getSkillNeeds()) {
                if (!hasSkill(employee, need.getSkill().getId(), need.getMinimumLevel(), day)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean hasSkill(Employee employee, Long skillId, int minimumLevel, LocalDate day) {
        return employee.getSkills() != null && employee.getSkills().stream().anyMatch(assignment ->
                assignment.getSkill() != null && Objects.equals(assignment.getSkill().getId(), skillId)
                        && assignment.getLevel() != null && assignment.getLevel() >= minimumLevel
                        && assignment.getValidFrom() != null && !day.isBefore(assignment.getValidFrom())
                        && (assignment.getValidTo() == null || !day.isAfter(assignment.getValidTo())));
    }

    private Set<String> skillCodes(Employee employee, Schedule schedule) {
        if (employee.getSkills() == null) {
            return Set.of();
        }
        Set<String> result = new TreeSet<>();
        employee.getSkills().stream().filter(assignment -> assignment.getSkill() != null
                        && assignment.getSkill().getCode() != null
                        && assignment.getValidFrom() != null
                        && !assignment.getValidFrom().isAfter(schedule.getEndDate())
                        && (assignment.getValidTo() == null || !assignment.getValidTo().isBefore(schedule.getStartDate())))
                .forEach(assignment -> result.add(assignment.getSkill().getCode()));
        return Collections.unmodifiableSet(result);
    }

    private boolean isClosed(LocalDate day, Schedule schedule, List<WorkforceCalendarEntry> entries) {
        return entries.stream().anyMatch(entry -> (entry.getSite() == null
                || Objects.equals(entry.getSite().getId(), schedule.getSite().getId()))
                && Boolean.TRUE.equals(entry.getExcludeFromPlanning())
                && !day.isBefore(entry.getStartDate()) && !day.isAfter(entry.getEndDate()));
    }

    private boolean matchesDay(eu.isygoit.enums.CoverageDayType type, DayOfWeek day) {
        return type == null || type == eu.isygoit.enums.CoverageDayType.EVERY_DAY
                || (type == eu.isygoit.enums.CoverageDayType.WEEKDAY
                && day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY)
                || (type == eu.isygoit.enums.CoverageDayType.WEEKEND
                && (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY));
    }

    private LocalDate later(LocalDate left, LocalDate right) {
        return left.isAfter(right) ? left : right;
    }

    private LocalDate earlier(LocalDate left, LocalDate right) {
        return left.isBefore(right) ? left : right;
    }

    public static String resourceId(Long scheduleId, Long employeeId) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest((scheduleId + ":" + employeeId).getBytes(StandardCharsets.UTF_8));
            return "wfr-" + HexFormat.of().formatHex(hash).substring(0, 24);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime.", impossible);
        }
    }

    public static String taskId(Long requirementId, LocalDate day, int ordinal) {
        return "coverage-" + requirementId + "-" + day + "-" + ordinal;
    }

    private boolean eligibleDuringSchedule(Employee employee, Schedule schedule,
                                           List<EmployeeContract> contracts) {
        for (LocalDate day = schedule.getStartDate(); !day.isAfter(schedule.getEndDate()); day = day.plusDays(1)) {
            if (eligible(employee, day, contracts)) {
                return true;
            }
        }
        return false;
    }
}
