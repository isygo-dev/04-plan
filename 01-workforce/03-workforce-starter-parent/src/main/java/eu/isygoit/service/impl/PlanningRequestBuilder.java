package eu.isygoit.service.impl;

import eu.isygoit.dto.request.*;
import eu.isygoit.dto.request.params.*;
import eu.isygoit.enums.AvailabilityKind;
import eu.isygoit.enums.BreakLoadMode;
import eu.isygoit.enums.IEnumEnforcement;
import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.enums.ProductionEventStatus;
import eu.isygoit.enums.ProductionEventType;
import eu.isygoit.enums.ShiftCategory;
import eu.isygoit.model.*;
import org.springframework.stereotype.Component;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.regex.Pattern;
import eu.isygoit.dto.data.ProductionModelDto;

@Component
public class PlanningRequestBuilder {

    private eu.isygoit.config.WorkforcePlanningProperties planning = new eu.isygoit.config.WorkforcePlanningProperties();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setPlanningProperties(eu.isygoit.config.WorkforcePlanningProperties planning) {
        this.planning = planning;
    }

    eu.isygoit.config.WorkforcePlanningProperties planning() {
        return planning;
    }
    static final String NIGHT_TASK_TAG = "workforce-night";
    private static final String COMPLETE_WEEK_TASK_TAG = "workforce-complete-week";
    private static final Pattern MACHINE_TASK_ID =
            Pattern.compile("^machine-(\\d+)-(\\d{4}-\\d{2}-\\d{2})-(\\d+)$");

    private record MachineOperationWindow(Long machineId, Instant start, Instant end, List<String> taskIds) {
    }

    private Instant horizonEnd(Schedule schedule, ZoneId zone, List<CoverageRequirement> requirements,
                               List<MachineShiftRequirement> machineRequirements) {
        Instant end = schedule.getEndDate().plusDays(1).atStartOfDay(zone).toInstant();
        boolean hasOvernightOnLastDate = requirements.stream()
                .filter(Objects::nonNull)
                .anyMatch(requirement -> crossesMidnight(requirement.getShiftTemplate())
                        && (requirement.getStartDate() == null
                        || !requirement.getStartDate().isAfter(schedule.getEndDate()))
                        && (requirement.getEndDate() == null
                        || !requirement.getEndDate().isBefore(schedule.getEndDate())));
        if (!hasOvernightOnLastDate && machineRequirements != null) {
            hasOvernightOnLastDate = machineRequirements.stream()
                    .filter(Objects::nonNull)
                    .anyMatch(requirement -> crossesMidnight(requirement.getShiftTemplate())
                            && (requirement.getStartDate() == null
                            || !requirement.getStartDate().isAfter(schedule.getEndDate()))
                            && (requirement.getEndDate() == null
                            || !requirement.getEndDate().isBefore(schedule.getEndDate())));
        }
        return hasOvernightOnLastDate
                ? schedule.getEndDate().plusDays(2).atStartOfDay(zone).toInstant() : end;
    }

    private boolean crossesMidnight(ShiftTemplate shift) {
        return shift != null && shift.getStartTime() != null && shift.getEndTime() != null
                && !shift.getEndTime().isAfter(shift.getStartTime());
    }

    public record BuildResult(PlanningRequest request, List<String> warnings) {
        public BuildResult {
            warnings = List.copyOf(warnings);
        }
    }

    record ReoptimizationScope(LocalDate startDate, LocalDate endDate, Long employeeId, Long projectId,
                              Long lineId, Long machineId, Long orderId, Set<String> existingTaskIds,
                              Set<String> existingProductionRunIds, Set<String> selectedOrderRunIds) {
        ReoptimizationScope {
            existingTaskIds = Set.copyOf(existingTaskIds);
            existingProductionRunIds = Set.copyOf(existingProductionRunIds);
            selectedOrderRunIds = Set.copyOf(selectedOrderRunIds);
        }

        boolean allowsWorkforceTask(String taskId, LocalDate workDate, Long machineResourceId) {
            if (existingTaskIds.contains(taskId)) {
                return true;
            }
            if (workDate.isBefore(startDate) || workDate.isAfter(endDate)
                    || employeeId != null || projectId != null || lineId != null || orderId != null) {
                return false;
            }
            return machineId == null || Objects.equals(machineId, machineResourceId);
        }

        boolean allowsWorkforceRequirement(LocalDate workDate, Long machineResourceId, String taskPrefix) {
            if (existingTaskIds.stream().anyMatch(taskId -> taskId.startsWith(taskPrefix))) {
                return true;
            }
            if (workDate.isBefore(startDate) || workDate.isAfter(endDate)
                    || employeeId != null || projectId != null || lineId != null || orderId != null) {
                return false;
            }
            return machineId == null || Objects.equals(machineId, machineResourceId);
        }

        boolean allowsProductionRun(String runTaskId, LocalDate workDate, Long lineId, Long projectId,
                                    boolean selectedMachineCandidate) {
            if (existingProductionRunIds.contains(runTaskId)) {
                return true;
            }
            if (workDate.isBefore(startDate) || workDate.isAfter(endDate) || employeeId != null
                    || this.lineId != null && !Objects.equals(this.lineId, lineId)
                    || this.projectId != null && !Objects.equals(this.projectId, projectId)) {
                return false;
            }
            if (orderId != null) {
                return selectedOrderRunIds.contains(runTaskId);
            }
            return machineId == null || selectedMachineCandidate;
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
        return build(schedule, employees, requirements, List.of(), List.of(), availabilities, blocks, leaves,
                contracts, calendarEntries, preferences, lockedAssignments);
    }

    public BuildResult build(Schedule schedule, List<Employee> employees,
                             List<CoverageRequirement> requirements,
                             List<MachineShiftRequirement> machineRequirements,
                             List<Team> teams,
                             List<EmployeeAvailability> availabilities,
                             List<EmployeeAvailabilityBlock> blocks,
                             List<LeaveRequest> leaves,
                             List<EmployeeContract> contracts,
                             List<WorkforceCalendarEntry> calendarEntries,
                             List<EmployeePreference> preferences,
                             List<ScheduleAssignment> lockedAssignments) {
        return build(schedule, employees, requirements, machineRequirements, teams, availabilities, blocks, leaves,
                contracts, calendarEntries, preferences, lockedAssignments, null);
    }

    /**
     * Same as the classic build, plus the production lines of the APS snapshot when it is not {@code null}: the
     * machines of those lines are driven by their line runs instead of the fixed machine needs.
     */
    public BuildResult build(Schedule schedule, List<Employee> employees,
                             List<CoverageRequirement> requirements,
                             List<MachineShiftRequirement> machineRequirements,
                             List<Team> teams,
                             List<EmployeeAvailability> availabilities,
                             List<EmployeeAvailabilityBlock> blocks,
                             List<LeaveRequest> leaves,
                             List<EmployeeContract> contracts,
                             List<WorkforceCalendarEntry> calendarEntries,
                             List<EmployeePreference> preferences,
                             List<ScheduleAssignment> lockedAssignments,
                             ProductionModelDto productionModel) {
        return build(schedule, employees, requirements, machineRequirements, teams, availabilities, blocks, leaves,
                contracts, calendarEntries, preferences, lockedAssignments, productionModel, List.of());
    }

    public BuildResult build(Schedule schedule, List<Employee> employees,
                             List<CoverageRequirement> requirements,
                             List<MachineShiftRequirement> machineRequirements,
                             List<Team> teams,
                             List<EmployeeAvailability> availabilities,
                             List<EmployeeAvailabilityBlock> blocks,
                             List<LeaveRequest> leaves,
                             List<EmployeeContract> contracts,
                             List<WorkforceCalendarEntry> calendarEntries,
                             List<EmployeePreference> preferences,
                             List<ScheduleAssignment> lockedAssignments,
                             ProductionModelDto productionModel,
                             List<ProductionEvent> productionEvents) {
        return build(schedule, employees, requirements, machineRequirements, teams, availabilities, blocks, leaves,
                contracts, calendarEntries, preferences, lockedAssignments, productionModel, productionEvents,
                List.of());
    }

    public BuildResult build(Schedule schedule, List<Employee> employees,
                             List<CoverageRequirement> requirements,
                             List<MachineShiftRequirement> machineRequirements,
                             List<Team> teams,
                             List<EmployeeAvailability> availabilities,
                             List<EmployeeAvailabilityBlock> blocks,
                             List<LeaveRequest> leaves,
                             List<EmployeeContract> contracts,
                             List<WorkforceCalendarEntry> calendarEntries,
                             List<EmployeePreference> preferences,
                             List<ScheduleAssignment> lockedAssignments,
                             ProductionModelDto productionModel,
                             List<ProductionEvent> productionEvents,
                             List<ScheduleMaterialReservation> materialReservations) {
        return build(schedule, employees, requirements, machineRequirements, teams, availabilities, blocks, leaves,
                contracts, calendarEntries, preferences, lockedAssignments, productionModel, productionEvents,
                materialReservations, List.of());
    }

    public BuildResult build(Schedule schedule, List<Employee> employees,
                             List<CoverageRequirement> requirements,
                             List<MachineShiftRequirement> machineRequirements,
                             List<Team> teams,
                             List<EmployeeAvailability> availabilities,
                             List<EmployeeAvailabilityBlock> blocks,
                             List<LeaveRequest> leaves,
                             List<EmployeeContract> contracts,
                             List<WorkforceCalendarEntry> calendarEntries,
                             List<EmployeePreference> preferences,
                             List<ScheduleAssignment> lockedAssignments,
                             ProductionModelDto productionModel,
                             List<ProductionEvent> productionEvents,
                             List<ScheduleMaterialReservation> materialReservations,
                             List<MachineUnavailability> machineUnavailabilities) {
        return build(schedule, employees, requirements, machineRequirements, teams, availabilities, blocks, leaves,
                contracts, calendarEntries, preferences, lockedAssignments, productionModel, productionEvents,
                materialReservations, machineUnavailabilities, null);
    }

    BuildResult build(Schedule schedule, List<Employee> employees,
                      List<CoverageRequirement> requirements,
                      List<MachineShiftRequirement> machineRequirements,
                      List<Team> teams,
                      List<EmployeeAvailability> availabilities,
                      List<EmployeeAvailabilityBlock> blocks,
                      List<LeaveRequest> leaves,
                      List<EmployeeContract> contracts,
                      List<WorkforceCalendarEntry> calendarEntries,
                      List<EmployeePreference> preferences,
                      List<ScheduleAssignment> lockedAssignments,
                      ProductionModelDto productionModel,
                      List<ProductionEvent> productionEvents,
                      List<ScheduleMaterialReservation> materialReservations,
                      List<MachineUnavailability> machineUnavailabilities,
                      ReoptimizationScope reoptimizationScope) {
        Objects.requireNonNull(schedule, "schedule");
        Set<Long> chainMachineIds = ProductionRequestBuilder.chainMachineIds(productionModel,
                schedule.getSite().getId());
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        Instant horizonStart = schedule.getStartDate().atStartOfDay(zone).toInstant();
        Instant horizonEnd = horizonEnd(schedule, zone, requirements, machineRequirements);
        Horizon horizon = new Horizon(horizonStart, horizonEnd, 60);
        List<String> warnings = new ArrayList<>();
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
        List<MachineShiftRequirement> sortedMachineRequirements = machineRequirements.stream()
                .filter(requirement -> Boolean.TRUE.equals(requirement.getActive()))
                .filter(requirement -> requirement.getMachine() == null
                        || !chainMachineIds.contains(requirement.getMachine().getId()))
                .filter(requirement -> requirement.getMachine() != null
                        && Boolean.TRUE.equals(requirement.getMachine().getActive())
                        && requirement.getMachine().getSite() != null
                        && Objects.equals(requirement.getMachine().getSite().getId(), schedule.getSite().getId()))
                .sorted(Comparator.comparing(MachineShiftRequirement::getId,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        List<Team> sortedTeams = teams.stream()
                .filter(team -> team.getId() != null && Boolean.TRUE.equals(team.getActive()))
                .filter(team -> team.getSite() != null
                        && Objects.equals(team.getSite().getId(), schedule.getSite().getId()))
                .sorted(Comparator.comparing(Team::getId))
                .toList();

        List<Resource> resources = new ArrayList<>();
        Map<Long, String> resourceIds = new HashMap<>();
        for (Employee employee : sortedEmployees) {
            String resourceId = resourceId(schedule.getId(), employee.getId());
            resourceIds.put(employee.getId(), resourceId);
            resources.add(new Resource(resourceId, "employee", null, 1, skillCodes(employee, schedule),
                    Set.of(), null, unavailable(employee, schedule, zone, horizonStart, horizonEnd,
                    availabilities, blocks, leaves), resourceCostPerTick(employee, contracts, schedule), 0.0, null, null,
                    Map.of("workforceFteMilli", fteMilli(employee, contracts, schedule))));
        }
        Map<Long, String> machineResourceIds = new HashMap<>();
        Map<Long, Machine> machinesById = new TreeMap<>();
        Map<Long, Integer> machineCapacities = new HashMap<>();
        sortedMachineRequirements.stream().map(MachineShiftRequirement::getMachine)
                .filter(machine -> machine.getId() != null)
                .forEach(machine -> machinesById.putIfAbsent(machine.getId(), machine));
        sortedMachineRequirements.forEach(requirement -> {
            Machine machine = requirement.getMachine();
            if (machine != null && machine.getId() != null) {
                int machineCapacity = machine.getCapacity() == null ? 1 : Math.max(1, machine.getCapacity());
                int operatorSlots = requirement.getOperatorCount() == null
                        ? 1 : Math.max(1, requirement.getOperatorCount());
                machineCapacities.merge(machine.getId(), Math.max(machineCapacity, operatorSlots), Math::max);
            }
        });
        machinesById.values().forEach(machine -> {
                    String id = machineResourceId(schedule.getId(), machine.getId());
                    machineResourceIds.put(machine.getId(), id);
                    int capacity = machineCapacities.getOrDefault(machine.getId(),
                            machine.getCapacity() == null ? 1 : Math.max(1, machine.getCapacity()));
                    resources.add(new Resource(id, "machine", null, capacity,
                            Set.of(), Set.of(), null,
                            machineUnavailableWindows(productionEvents, machine.getId(), zone,
                                   horizonStart, horizonEnd, machineUnavailabilities), 0.0, 0.0, null, null, Map.of()));
                });
        int teamCapacity = Math.max(1, sortedMachineRequirements.stream()
                .map(MachineShiftRequirement::getOperatorCount).filter(Objects::nonNull)
                .mapToInt(Integer::intValue).sum());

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
                        || isClosed(day, schedule, calendarEntries)
                        || reoptimizationScope != null && !reoptimizationScope.allowsWorkforceRequirement(
                        day, null, "coverage-" + requirement.getId() + "-" + day + "-")) {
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
                if (!modelsBreaks(schedule) && shift.getPauseMinutes() != null && shift.getPauseMinutes() > 0) {
                    warnings.add("SHIFT_PAUSE_NOT_MODELED:" + shift.getId());
                }
                LocalDate workDate = day;
                LocalDate shiftEndDate = end.minusNanos(1).atZone(zone).toLocalDate();
                List<Employee> qualifiedEmployees = sortedEmployees.stream()
                        .filter(employee -> eligibleForShift(employee, workDate, shiftEndDate, contracts))
                        .filter(employee -> qualifies(employee, requirement, start, end, zone))
                        .toList();
                List<String> eligible = qualifiedEmployees.stream()
                        .filter(employee -> EmployeeAvailabilityPolicy.mandatoryAvailabilityCovers(employee, start, end,
                                availabilities, blocks, zone))
                        .map(employee -> resourceIds.get(employee.getId()))
                        .toList();
                if (eligible.size() < requirement.getMinimum()) {
                    warnings.add((qualifiedEmployees.size() < requirement.getMinimum()
                            ? "NO_QUALIFIED_EMPLOYEE:" : "NO_AVAILABLE_EMPLOYEE:")
                            + requirement.getId() + ":" + day);
                    continue;
                }
                for (int ordinal = 0; ordinal < requirement.getMinimum(); ordinal++) {
                    String taskId = taskId(requirement.getId(), day, ordinal);
                    if (reoptimizationScope == null
                            || reoptimizationScope.allowsWorkforceTask(taskId, day, null)) {
                        addTask(tasks, taskIds, requirement, day, ordinal, start, end, (int) ticks,
                                eligible, schedule.getId(), false, 1, preferences, availabilities, zone,
                                taskBreaks(schedule, requirement.getShiftTemplate()));
                    }
                }
                int target = Math.max(requirement.getMinimum(), requirement.getTarget());
                for (int ordinal = requirement.getMinimum(); ordinal < target; ordinal++) {
                    String taskId = taskId(requirement.getId(), day, ordinal);
                    if (reoptimizationScope == null
                            || reoptimizationScope.allowsWorkforceTask(taskId, day, null)) {
                        addTask(tasks, taskIds, requirement, day, ordinal, start, end, (int) ticks,
                                eligible, schedule.getId(), true, 1, preferences, availabilities, zone,
                                taskBreaks(schedule, requirement.getShiftTemplate()));
                    }
                }
            }
        }
        List<Map<String, String>> forbiddenTeamEmployeePairs = new ArrayList<>();
        List<Map<String, String>> forbiddenMachineTaskPairs = new ArrayList<>();
        List<Map<String, String>> forbiddenEmployeeMachinePairs = new ArrayList<>();
        List<MachineOperationWindow> operationWindows = new ArrayList<>();
        Set<String> addedTeamResourceIds = new HashSet<>();
        for (MachineShiftRequirement requirement : sortedMachineRequirements) {
            if (requirement.getId() == null || requirement.getMachine().getId() == null) {
                warnings.add("MACHINE_REQUIREMENT_REFERENCE_MISSING");
                continue;
            }
            LocalDate first = later(schedule.getStartDate(),
                    requirement.getStartDate() == null ? schedule.getStartDate() : requirement.getStartDate());
            LocalDate last = earlier(schedule.getEndDate(),
                    requirement.getEndDate() == null ? schedule.getEndDate() : requirement.getEndDate());
            if (first.isAfter(last)) {
                continue;
            }
            ShiftTemplate shift = requirement.getShiftTemplate();
            if (shift == null || !Boolean.TRUE.equals(shift.getActive())) {
                warnings.add("MACHINE_SHIFT_UNAVAILABLE:" + requirement.getId());
                continue;
            }
            for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
                LocalDate shiftStartDate = day;
                if (!matchesDay(requirement.getDayType(), day.getDayOfWeek())
                        || isClosed(day, schedule, calendarEntries)
                        || reoptimizationScope != null && !reoptimizationScope.allowsWorkforceRequirement(
                        day, requirement.getMachine().getId(),
                        "machine-" + requirement.getId() + "-" + day + "-")) {
                    continue;
                }
                Instant start = day.atTime(shift.getStartTime()).atZone(zone).toInstant();
                LocalDate endDay = shift.getEndTime().isAfter(shift.getStartTime()) ? day : day.plusDays(1);
                Instant end = endDay.atTime(shift.getEndTime()).atZone(zone).toInstant();
                long ticks = ChronoUnit.SECONDS.between(start, end) / 60;
                if (ticks <= 0 || !horizon.isAligned(start) || !horizon.isAligned(end)) {
                    warnings.add("SHIFT_TIME_NOT_REPRESENTABLE:" + requirement.getId() + ":" + day);
                    continue;
                }
                // A machine shift is one uninterrupted task: a maintenance or breakdown inside it makes the task
                // impossible (Plan Core would refuse the whole job with "all candidates were pruned (CALENDAR)").
                // The shift is left out and reported instead, so the rest of the schedule can still be solved.
                if (machineUnavailableWindows(productionEvents, requirement.getMachine().getId(), zone,
                        horizonStart, horizonEnd, machineUnavailabilities).stream()
                        .anyMatch(window -> window.start().isBefore(end) && window.end().isAfter(start))) {
                    warnings.add("MACHINE_UNAVAILABLE_DURING_SHIFT:" + requirement.getId() + ":" + day);
                    continue;
                }
                if (!modelsBreaks(schedule) && shift.getPauseMinutes() != null && shift.getPauseMinutes() > 0) {
                    warnings.add("SHIFT_PAUSE_NOT_MODELED:" + shift.getId());
                }
                LocalDate shiftEndDate = end.minusNanos(1).atZone(zone).toLocalDate();
                List<Team> validTeams = sortedTeams.stream()
                        .filter(team -> teamHasEligibleMember(team, sortedEmployees, shiftStartDate, shiftEndDate,
                                contracts, requirement, start, end, zone, availabilities, blocks))
                        .toList();
                if (validTeams.isEmpty()) {
                    warnings.add("NO_TEAM_AVAILABLE:" + requirement.getId() + ":" + day);
                    continue;
                }
                List<Employee> qualifiedEmployees = sortedEmployees.stream()
                        .filter(employee -> eligibleForShift(employee, shiftStartDate, shiftEndDate, contracts))
                        .filter(employee -> qualifies(employee, requirement, start, end, zone))
                        .filter(employee -> EmployeeAvailabilityPolicy.mandatoryAvailabilityCovers(employee, start, end,
                                availabilities, blocks, zone))
                        .filter(employee -> validTeams.stream().anyMatch(team ->
                                isTeamMemberForShift(team, employee, shiftStartDate, shiftEndDate)))
                        .toList();
                if (qualifiedEmployees.size() < requirement.getOperatorCount()) {
                    warnings.add("NO_QUALIFIED_MACHINE_OPERATOR:" + requirement.getId() + ":" + day);
                    continue;
                }
                List<String> eligibleEmployeeIds = qualifiedEmployees.stream()
                        .map(employee -> resourceIds.get(employee.getId())).toList();
                List<String> eligibleTeamIds = validTeams.stream()
                        .map(team -> teamResourceId(schedule.getId(), team.getId(), shiftStartDate)).toList();
                for (Team team : validTeams) {
                    String teamId = teamResourceId(schedule.getId(), team.getId(), shiftStartDate);
                    if (addedTeamResourceIds.add(teamId)) {
                        resources.add(new Resource(teamId, "team", null, teamCapacity, Set.of(), Set.of(), null,
                                List.of(), 0.0, 0.0, null, null, Map.of()));
                    }
                    for (Employee employee : sortedEmployees) {
                        if (!isTeamMemberForShift(team, employee, shiftStartDate, shiftEndDate)) {
                            forbiddenTeamEmployeePairs.add(Map.of("a", teamId,
                                    "b", resourceIds.get(employee.getId())));
                        }
                    }
                }
                List<String> operationTaskIds = new ArrayList<>();
                for (int ordinal = 0; ordinal < requirement.getOperatorCount(); ordinal++) {
                    String taskId = machineTaskId(requirement.getId(), day, ordinal);
                    if (reoptimizationScope == null
                            || reoptimizationScope.allowsWorkforceTask(taskId, day,
                            requirement.getMachine().getId())) {
                        addMachineTask(tasks, taskIds, taskId, requirement, day, ordinal, start, end, (int) ticks,
                                eligibleEmployeeIds, eligibleTeamIds,
                                machineResourceIds.get(requirement.getMachine().getId()), schedule.getId(), preferences,
                                availabilities, zone, taskBreaks(schedule, requirement.getShiftTemplate()));
                        operationTaskIds.add(taskId);
                    }
                }
                for (MachineOperationWindow previous : operationWindows) {
                    if (Objects.equals(previous.machineId(), requirement.getMachine().getId())
                            && previous.start().isBefore(end) && previous.end().isAfter(start)) {
                        for (String previousTaskId : previous.taskIds()) {
                            for (String currentTaskId : operationTaskIds) {
                                forbiddenMachineTaskPairs.add(Map.of("a", previousTaskId, "b", currentTaskId));
                            }
                        }
                    }
                }
                operationWindows.add(new MachineOperationWindow(requirement.getMachine().getId(), start, end,
                        List.copyOf(operationTaskIds)));
            }
        }

        List<InitialAssignment> initialAssignments = new ArrayList<>();
        if (lockedAssignments != null) {
            lockedAssignments.stream()
                    .filter(value -> value.getEmployee() != null && value.getEmployee().getId() != null)
                    .sorted(Comparator.comparing(ScheduleAssignment::getSourceTaskId,
                            Comparator.nullsLast(Comparator.naturalOrder())))
                    .filter(value -> taskIds.contains(value.getSourceTaskId()))
                    .forEach(value -> {
                        List<String> assignedResources = new ArrayList<>();
                        assignedResources.add(resourceId(schedule.getId(), value.getEmployee().getId()));
                        if (MACHINE_TASK_ID.matcher(Objects.toString(value.getSourceTaskId(), "")).matches()) {
                            if (value.getMachine() == null || value.getMachine().getId() == null
                                    || value.getTeam() == null || value.getTeam().getId() == null) {
                                warnings.add("LOCKED_MACHINE_ASSIGNMENT_REFERENCE_MISSING:"
                                        + value.getSourceTaskId());
                                return;
                            }
                            assignedResources.add(machineResourceId(schedule.getId(), value.getMachine().getId()));
                            assignedResources.add(teamResourceId(schedule.getId(), value.getTeam().getId(),
                                    value.getWorkDate()));
                        }
                        initialAssignments.add(new InitialAssignment(value.getSourceTaskId(), value.getStartAt(),
                                assignedResources, Boolean.TRUE.equals(value.getLocked())));
                    });
        }

        List<Constraint> constraints = constraints(schedule, warnings);
        List<Objective> productionObjectives = new ArrayList<>();
        List<SetupMatrix> setupMatrices = setupMatrices(productionModel, schedule.getSite().getId());
        if (productionModel != null) {
            List<MachineShiftRequirement> productionRequirements = machineRequirements.stream()
                    .filter(requirement -> Boolean.TRUE.equals(requirement.getActive()))
                    .filter(requirement -> requirement.getMachine() != null
                            && chainMachineIds.contains(requirement.getMachine().getId()))
                    .sorted(Comparator.comparing(MachineShiftRequirement::getId,
                            Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();
            new ProductionRequestBuilder(this).build(new ProductionRequestBuilder.Input(schedule, productionModel,
                    zone, horizon, horizonEnd, sortedEmployees, resourceIds, sortedTeams, contracts, availabilities,
                    blocks, calendarEntries, preferences, productionRequirements, resources, tasks, taskIds,
                    constraints, productionObjectives, warnings, forbiddenTeamEmployeePairs, addedTeamResourceIds,
                    productionEvents, materialReservations, machineUnavailabilities, setupMatrices,
                    reoptimizationScope));
        }
        tagCompleteWeekTasks(tasks, schedule, zone);
        if (!forbiddenTeamEmployeePairs.isEmpty()) {
            constraints.add(new Constraint("workforce-team-membership", "forbidden_pair",
                    IEnumEnforcement.Types.STRICTLY_REQUIRED, ConstraintScope.all(),
                    Map.of("kind", "RESOURCE_RESOURCE", "pairs", forbiddenTeamEmployeePairs.stream().distinct().toList()),
                    null, 0, null));
        }
        if (!forbiddenMachineTaskPairs.isEmpty()) {
            constraints.add(new Constraint("workforce-machine-exclusivity", "forbidden_pair",
                    IEnumEnforcement.Types.STRICTLY_REQUIRED, ConstraintScope.all(),
                    Map.of("kind", "TASK_TASK", "relation", "TIME_OVERLAP",
                            "pairs", forbiddenMachineTaskPairs.stream().distinct().toList()),
                    null, 0, null));
        }
        for (Employee employee : sortedEmployees) {
            if (employee.getId() == null || employee.getForbiddenMachineIds() == null) {
                continue;
            }
            String employeeResourceId = resourceIds.get(employee.getId());
            if (employeeResourceId == null) {
                continue;
            }
            for (Long machineId : employee.getForbiddenMachineIds()) {
                String machineResourceId = machineResourceIds.get(machineId);
                if (machineResourceId != null) {
                    forbiddenEmployeeMachinePairs.add(Map.of("a", employeeResourceId, "b", machineResourceId));
                }
            }
        }
        if (!forbiddenEmployeeMachinePairs.isEmpty()) {
            constraints.add(new Constraint("workforce-forbidden-employee-machine", "forbidden_pair",
                    IEnumEnforcement.Types.STRICTLY_REQUIRED, ConstraintScope.all(),
                    Map.of("kind", "RESOURCE_RESOURCE", "relation", "OVERLAPPING_TASKS",
                            "pairs", forbiddenEmployeeMachinePairs.stream().distinct().toList()),
                    null, 0, null));
        }
        addContractHourLimits(constraints, sortedEmployees, contracts, resourceIds, schedule, warnings);
        OptimizationProfile optimizationProfile = schedule.getOptimizationProfile();
        if (optimizationProfile != null) {
            int overtimeWeight = optimizationProfile.getOvertime();
            constraints.removeIf(constraint -> constraint.id() != null
                    && constraint.id().startsWith("contract-overtime-week-")
                    && overtimeWeight == 0);
            if (overtimeWeight > 0) {
                for (int index = 0; index < constraints.size(); index++) {
                    Constraint constraint = constraints.get(index);
                    if (constraint.id() != null && constraint.id().startsWith("contract-overtime-week-")) {
                        constraints.set(index, new Constraint(constraint.id(), constraint.type(),
                                constraint.enforcement(), constraint.scope(), constraint.params(),
                                constraint.relaxation(), overtimeWeight, constraint.tier()));
                    }
                }
            }
        }
        List<Objective> objectives = new ArrayList<>(productionObjectives);
        if (optimizationProfile != null) {
            if (optimizationProfile.getDeadlines() > 0 && tasks.stream().anyMatch(task -> task.dueDate() != null)) {
                objectives.add(new Objective("workforce-profile-deadlines", "minimize_total_tardiness",
                        optimizationProfile.getDeadlines(), 4, null, ConstraintScope.all(),
                        Map.of("weightBy", "PRIORITY")));
            }
            if (optimizationProfile.getMachineUse() > 0 && resources.stream()
                    .anyMatch(resource -> "machine".equals(resource.typeId()) && resource.capacity() == 1)) {
                objectives.add(new Objective("workforce-profile-machine-use", "minimize_idle",
                        optimizationProfile.getMachineUse(), 4, null,
                        new ConstraintScope("resourceType", "machine"), Map.of()));
            }
            if (optimizationProfile.getSetups() > 0 && resources.stream()
                    .anyMatch(resource -> resource.setupMatrixId() != null)) {
                objectives.add(new Objective("workforce-profile-setups", "minimize_setup",
                        optimizationProfile.getSetups(), 4, null,
                        new ConstraintScope("resourceType", "machine"), Map.of()));
            }
            if (optimizationProfile.getCost() > 0 && resources.stream()
                    .anyMatch(resource -> resource.costPerTick() > 0 || resource.costPerUse() > 0)) {
                objectives.add(new Objective("workforce-profile-cost", "minimize_resource_cost",
                        optimizationProfile.getCost(), 4, null, ConstraintScope.all(), Map.of()));
            }
        }
        if (tasks.stream().anyMatch(task -> !task.preferences().isEmpty())) {
            objectives.add(new Objective("workforce-preference-penalty", "minimize_preference_penalty",
                    planning.getPreferenceObjectiveWeight(), 1, null, ConstraintScope.all(), Map.of()));
        }
        if (!tasks.isEmpty() && !sortedEmployees.isEmpty()) {
            objectives.add(new Objective("workforce-load-balance", "minimize_max_normalized_load",
                    planning.getLoadBalanceObjectiveWeight(),
                    2, null, new ConstraintScope("resourceType", "employee"),
                    Map.of("metric", loadMetric(schedule).name())));
        }
        if (!initialAssignments.isEmpty()) {
            objectives.add(new Objective("workforce-plan-stability", "minimize_plan_changes",
                    planning.getStabilityObjectiveWeight(),
                    3, null, ConstraintScope.all(),
                    Map.of("startDeviationWeight", planning.getStabilityStartDeviationWeight(),
                            "resourceChangeWeight", planning.getStabilityResourceChangeWeight())));
        }
        SolverOptions options = solverOptions(schedule);
        // Plan Core is idempotent on the client reference: an already used reference returns the OLD job instead of
        // creating a new one. A schedule id and attempt number alone repeat after a database reinstall (ids restart
        // while Plan Core keeps its jobs), so the schedule creation time makes the reference unique per schedule.
        String clientRef = "workforce-schedule-" + schedule.getId()
                + (schedule.getCreateDate() == null ? ""
                : "-" + schedule.getCreateDate().format(java.time.format.DateTimeFormatter.ofPattern("yyMMddHHmmss")))
                + "-" + Objects.requireNonNullElse(schedule.getGenerationAttempt(), 0);
        PlanningRequest request = new PlanningRequest(
                new PlanningMeta(clientRef, PlanningMeta.SCHEMA_VERSION, "workforce", null, zone.getId()),
                null, horizon, null, null, setupMatrices, resources, tasks, constraints, objectives,
                options, new InitialSolution(initialAssignments));
        return new BuildResult(request, warnings.stream().distinct().sorted().toList());
    }

    /** Plan Core tuning chosen by the user on the schedule (generation options); nothing is imposed here. */
    private static SolverOptions solverOptions(Schedule schedule) {
        return new SolverOptions(schedule.getEngine(), schedule.getMaxTimeSeconds(), schedule.getSolverNumWorkers(),
                schedule.getSeed(), schedule.getSolverLogSearch(), List.of(), schedule.getSolverDeterministic(),
                schedule.getSolverObjectiveScale(), schedule.getSolverGapTolerance(),
                SolverOptions.LexicographicMode.valueOf(schedule.getSolverLexicographicMode()),
                schedule.getSolverExplainInfeasibility(), schedule.getSolverExplainSeconds(),
                schedule.getSolverKeepIncumbentOnStop(), schedule.getSolverFallbackToTimefold(),
                SolverOptions.FeasibilityMode.valueOf(schedule.getSolverFeasibilityMode()),
                schedule.getSolverMaxConflicts(), SolverOptions.SolverProfile.valueOf(schedule.getSolverProfile()));
    }

    private void addMachineTask(List<Task> tasks, Set<String> taskIds, String taskId,
                                MachineShiftRequirement requirement, LocalDate day, int ordinal,
                                Instant start, Instant end,
                                int durationTicks, List<String> eligibleEmployees, List<String> eligibleTeams,
                                String machineResourceId, Long scheduleId,
                                List<EmployeePreference> preferences,
                                List<EmployeeAvailability> availabilities, ZoneId zone,
                                List<TaskBreak> breaks) {
        if (!taskIds.add(taskId)) {
            throw new IllegalStateException("Duplicate deterministic task id.");
        }
        Set<String> tags = new TreeSet<>();
        tags.add("workforce-shift-" + day + "-" + requirement.getShiftTemplate().getId());
        if (requirement.getShiftTemplate().getCategory() == ShiftCategory.NIGHT) {
            tags.add(NIGHT_TASK_TAG);
        }
        List<ResourceRequirement> resourceRequirements = List.of(
                new ResourceRequirement("employee",
                        new ResourceSelector(eligibleEmployees, null, null, null, null, null),
                        1, 1),
                new ResourceRequirement("machine",
                        new ResourceSelector(List.of(machineResourceId), null, null, null, null, null), 1, 1),
                new ResourceRequirement("team",
                        new ResourceSelector(eligibleTeams, null, null, null, null, null), 1, 1));
        List<Preference> taskPreferences = new ArrayList<>();
        for (EmployeePreference preference : preferences) {
            if (preference == null || !Boolean.TRUE.equals(preference.getActive())
                    || preference.getEmployee() == null || preference.getEmployee().getId() == null
                    || !eligibleEmployees.contains(resourceId(scheduleId, preference.getEmployee().getId()))
                    || !Objects.equals(preference.getDayOfWeek(), day.getDayOfWeek().getValue())
                    || (preference.getShiftCode() != null && !preference.getShiftCode().isBlank()
                    && !preference.getShiftCode().equalsIgnoreCase(requirement.getShiftTemplate().getName()))) {
                continue;
            }
            taskPreferences.add(new Preference(Boolean.TRUE.equals(preference.getAvoid())
                    ? Preference.Kind.AVOID_RESOURCE : Preference.Kind.RESOURCE,
                    resourceId(scheduleId, preference.getEmployee().getId()), null, preference.getWeight()));
        }
        addSoftAvailabilityPreferences(taskPreferences, eligibleEmployees, scheduleId, day, start, end,
                availabilities, zone);
        taskPreferences.sort(Comparator.comparing(Preference::resourceId,
                Comparator.nullsLast(Comparator.naturalOrder())));
        tasks.add(new Task(taskId, "machine-operation", null, durationTicks, null, 1, 0, true, 1L,
                resourceRequirements, start, end, null, null, null, null, null, tags, taskPreferences, Map.of(
                "machineShiftRequirementId", requirement.getId(),
                "operatorOrdinal", ordinal,
                "scheduleId", scheduleId,
                "workDate", day.toString()), breaks));
    }

    boolean teamHasEligibleMember(Team team, List<Employee> employees, LocalDate shiftStartDate,
                                           LocalDate shiftEndDate, List<EmployeeContract> contracts,
                                           MachineShiftRequirement requirement, Instant start, Instant end,
                                           ZoneId zone, List<EmployeeAvailability> availabilities,
                                           List<EmployeeAvailabilityBlock> blocks) {
        long count = employees.stream()
                .filter(employee -> eligibleForShift(employee, shiftStartDate, shiftEndDate, contracts))
                .filter(employee -> qualifies(employee, requirement, start, end, zone))
                .filter(employee -> EmployeeAvailabilityPolicy.mandatoryAvailabilityCovers(employee, start, end,
                        availabilities, blocks, zone))
                .filter(employee -> isTeamMemberForShift(team, employee, shiftStartDate, shiftEndDate))
                .map(Employee::getId).distinct().count();
        return count > 0;
    }

    boolean isTeamMemberForShift(Team team, Employee employee, LocalDate start, LocalDate end) {
        return team.getMembers() != null && team.getMembers().stream().anyMatch(membership ->
                membership.getEmployee() != null && Objects.equals(membership.getEmployee().getId(), employee.getId())
                        && membership.getStartDate() != null && !membership.getStartDate().isAfter(start)
                        && (membership.getEndDate() == null || !membership.getEndDate().isBefore(end)));
    }

    boolean eligibleForShift(Employee employee, LocalDate firstDate, LocalDate lastDate,
                                     List<EmployeeContract> contracts) {
        return employee.isEligibleForPlanning(firstDate) && employee.isEligibleForPlanning(lastDate)
                && contracts.stream().anyMatch(contract ->
                contract.getEmployee() != null && Objects.equals(contract.getEmployee().getId(), employee.getId())
                        && Boolean.TRUE.equals(contract.getActive())
                        && (contract.getStartDate() == null || !contract.getStartDate().isAfter(firstDate))
                        && (contract.getEndDate() == null || !contract.getEndDate().isBefore(lastDate)));
    }

    boolean qualifies(Employee employee, MachineShiftRequirement requirement,
                              Instant shiftStart, Instant shiftEnd, ZoneId zone) {
        LocalDate firstShiftDate = shiftStart.atZone(zone).toLocalDate();
        LocalDate lastShiftDate = shiftEnd.minusNanos(1).atZone(zone).toLocalDate();
        if (requirement.getSkillNeeds() != null) {
            for (CoverageSkillNeed need : requirement.getSkillNeeds()) {
                if (need == null || need.getSkill() == null || !hasSkill(employee, need.getSkill().getId(),
                        need.getMinimumLevel(), firstShiftDate, lastShiftDate)) {
                    return false;
                }
            }
        }
        if (requirement.getQualificationNeeds() != null) {
            for (MachineQualificationNeed need : requirement.getQualificationNeeds()) {
                if (need == null || need.getQualification() == null
                        || !hasQualification(employee, need.getQualification().getId(), firstShiftDate, lastShiftDate)) {
                    return false;
                }
            }
        }
        return true;
    }

    boolean hasSkill(Employee employee, Long skillId, int minimumLevel,
                     LocalDate firstShiftDate, LocalDate lastShiftDate) {
        return employee.getSkills() != null && employee.getSkills().stream().anyMatch(assignment ->
                assignment.getSkill() != null && Objects.equals(assignment.getSkill().getId(), skillId)
                        && assignment.getLevel() != null && assignment.getLevel() >= minimumLevel
                        && assignment.getValidFrom() != null && !assignment.getValidFrom().isAfter(firstShiftDate)
                        && (assignment.getValidTo() == null || !assignment.getValidTo().isBefore(lastShiftDate)));
    }

    private boolean hasQualification(Employee employee, Long qualificationId,
                                     LocalDate firstShiftDate, LocalDate lastShiftDate) {
        return employee.getQualifications() != null && employee.getQualifications().stream().anyMatch(assignment -> {
            if (assignment.getQualification() == null
                    || !Objects.equals(assignment.getQualification().getId(), qualificationId)
                    || assignment.getObtainedOn() == null
                    || assignment.getObtainedOn().isAfter(firstShiftDate)) {
                return false;
            }
            LocalDate expiresOn = assignment.getExpiresOn();
            if (expiresOn == null && assignment.getQualification().getValidityDays() != null) {
                expiresOn = assignment.getObtainedOn().plusDays(assignment.getQualification().getValidityDays());
            }
            return expiresOn == null || !expiresOn.isBefore(lastShiftDate);
        });
    }

    public static String machineResourceId(Long scheduleId, Long machineId) {
        return stableId("wfm-", "machine:" + scheduleId + ":" + machineId);
    }

    private static List<SetupMatrix> setupMatrices(
            ProductionModelDto model, Long siteId) {
        if (model == null || model.getSetupMatrixEntries() == null) {
            return List.of();
        }
        List<SetupEntry> entries = model.getSetupMatrixEntries().stream()
                .filter(Objects::nonNull)
                .filter(value -> Objects.equals(value.getSiteId(), siteId)
                        && value.getFromClass() != null && value.getToClass() != null
                        && value.getSetupMinutes() != null && value.getSetupMinutes() > 0)
                .map(value -> new SetupEntry(normalizeSetupClass(value.getFromClass()),
                       normalizeSetupClass(value.getToClass()), value.getSetupMinutes()))
                .toList();
        return entries.isEmpty() ? List.of()
                : List.of(new SetupMatrix(setupMatrixId(siteId), 0, 0, entries));
    }

    static String normalizeSetupClass(String value) {
        return value == null || value.isBlank() ? null : value.trim().toUpperCase(Locale.ROOT);
    }

    static String setupMatrixId(Long siteId) {
        return "workforce-setup-site-" + siteId;
    }

    static List<TimeWindow> machineUnavailableWindows(List<ProductionEvent> events, Long machineId, ZoneId zone,
                                                       Instant horizonStart, Instant horizonEnd) {
        if (events == null || machineId == null) {
            return List.of();
        }
        return events.stream()
                .filter(Objects::nonNull)
                .filter(event -> event.getType() == ProductionEventType.MACHINE_BREAKDOWN
                        || event.getType() == ProductionEventType.UNEXPECTED_MAINTENANCE)
                .filter(event -> event.getStatus() == ProductionEventStatus.APPLIED
                        && Objects.equals(event.getMachineId(), machineId)
                        && event.getStartsAt() != null && event.getEndsAt() != null)
                .map(event -> {
                    Instant starts = event.getStartsAt().atZone(zone).toInstant();
                    Instant ends = event.getEndsAt().atZone(zone).toInstant();
                    return new TimeWindow(starts.isAfter(horizonStart) ? starts : horizonStart,
                            ends.isBefore(horizonEnd) ? ends : horizonEnd);
                })
                .filter(window -> window.start().isBefore(window.end()))
                .sorted(Comparator.comparing(TimeWindow::start))
                .toList();
    }

    static List<TimeWindow> machineUnavailableWindows(List<ProductionEvent> events, Long machineId, ZoneId zone,
                                                       Instant horizonStart, Instant horizonEnd,
                                                       List<MachineUnavailability> machineUnavailabilities) {
        List<TimeWindow> windows = new ArrayList<>(
                machineUnavailableWindows(events, machineId, zone, horizonStart, horizonEnd));
        if (machineUnavailabilities != null && machineId != null) {
            for (MachineUnavailability value : machineUnavailabilities) {
                if (value == null || value.getMachine() == null
                        || !Objects.equals(value.getMachine().getId(), machineId)
                        || value.getStartsAt() == null || value.getEndsAt() == null) {
                    continue;
                }
                Instant starts = value.getStartsAt().atZone(zone).toInstant();
                Instant ends = value.getEndsAt().atZone(zone).toInstant();
                Instant clippedStart = starts.isAfter(horizonStart) ? starts : horizonStart;
                Instant clippedEnd = ends.isBefore(horizonEnd) ? ends : horizonEnd;
                if (clippedStart.isBefore(clippedEnd)) {
                    windows.add(new TimeWindow(clippedStart, clippedEnd));
                }
            }
        }
        return windows.stream().distinct().sorted(Comparator.comparing(TimeWindow::start)
                .thenComparing(TimeWindow::end)).toList();
    }

    public static String teamResourceId(Long scheduleId, Long teamId, LocalDate day) {
        return stableId("wft-", "team:" + scheduleId + ":" + teamId + ":" + day);
    }

    public static String machineTaskId(Long requirementId, LocalDate day, int ordinal) {
        return "machine-" + requirementId + "-" + day + "-" + ordinal;
    }

    private static String stableId(String prefix, String input) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8));
            return prefix + HexFormat.of().formatHex(hash).substring(0, 24);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java runtime.", impossible);
        }
    }

    private void addTask(List<Task> tasks, Set<String> taskIds, CoverageRequirement requirement, LocalDate day,
                         int ordinal, Instant start, Instant end, int durationTicks, List<String> eligible,
                         Long scheduleId, boolean optional, long prize,
                         List<EmployeePreference> preferences, List<EmployeeAvailability> availabilities,
                         ZoneId zone, List<TaskBreak> breaks) {
        String taskId = taskId(requirement.getId(), day, ordinal);
        if (!taskIds.add(taskId)) {
            throw new IllegalStateException("Duplicate deterministic task id.");
        }
        List<Preference> taskPreferences = new ArrayList<>();
        for (EmployeePreference preference : preferences) {
            if (preference == null || !Boolean.TRUE.equals(preference.getActive())
                    || preference.getEmployee() == null
                    || preference.getEmployee().getId() == null
                    || !eligible.contains(resourceId(scheduleId, preference.getEmployee().getId()))
                    || !Objects.equals(preference.getDayOfWeek(), day.getDayOfWeek().getValue())
                    || (preference.getShiftCode() != null && !preference.getShiftCode().isBlank()
                    && !preference.getShiftCode().equalsIgnoreCase(requirement.getShiftTemplate().getName()))) {
                continue;
            }
            taskPreferences.add(new Preference(Boolean.TRUE.equals(preference.getAvoid())
                    ? Preference.Kind.AVOID_RESOURCE : Preference.Kind.RESOURCE,
                    resourceId(scheduleId, preference.getEmployee().getId()), null, preference.getWeight()));
        }
        addSoftAvailabilityPreferences(taskPreferences, eligible, scheduleId, day, start, end, availabilities, zone);
        taskPreferences.sort(Comparator.comparing(Preference::resourceId,
                Comparator.nullsLast(Comparator.naturalOrder())));
        ResourceSelector selector = new ResourceSelector(eligible, null, null, null, null, null);
        Task task = new Task(taskId, "shift", null, durationTicks, null, 1, 0, !optional, prize,
                List.of(new ResourceRequirement("employee", selector, 1, 1)),
                start, end, null, null, null, null, null, Set.of(), taskPreferences, Map.of(), breaks);
        tasks.add(task);
    }

    void addSoftAvailabilityPreferences(List<Preference> preferences, List<String> eligibleResourceIds,
                                                Long scheduleId, LocalDate workDate, Instant taskStart,
                                                Instant taskEnd, List<EmployeeAvailability> availabilities,
                                                ZoneId zone) {
        Map<Long, List<EmployeeAvailability>> byEmployee = new HashMap<>();
        for (EmployeeAvailability availability : availabilities) {
            if (availability == null || availability.isHardConstraint()
                    || availability.getEmployee() == null || availability.getEmployee().getId() == null
                    || availability.getDayOfWeek() == null || availability.getStartTime() == null
                    || availability.getEndTime() == null) {
                continue;
            }
            byEmployee.computeIfAbsent(availability.getEmployee().getId(), ignored -> new ArrayList<>())
                    .add(availability);
        }
        for (Map.Entry<Long, List<EmployeeAvailability>> entry : byEmployee.entrySet()) {
            String employeeResourceId = resourceId(scheduleId, entry.getKey());
            if (!eligibleResourceIds.contains(employeeResourceId)) {
                continue;
            }
            boolean hasPreferredAvailabilityForDay = false;
            boolean taskFitsPreferredAvailability = false;
            boolean overlapsSoftUnavailability = false;
            for (EmployeeAvailability availability : entry.getValue()) {
                if (!isAvailabilityEffective(availability, workDate)) {
                    continue;
                }
                Instant windowStart = workDate.atTime(availability.getStartTime()).atZone(zone).toInstant();
                LocalDate windowEndDate = availability.getEndTime().isAfter(availability.getStartTime())
                        ? workDate : workDate.plusDays(1);
                Instant windowEnd = windowEndDate.atTime(availability.getEndTime()).atZone(zone).toInstant();
                if (availability.getKind() == AvailabilityKind.AVAILABLE) {
                    hasPreferredAvailabilityForDay = true;
                    taskFitsPreferredAvailability |= !taskStart.isBefore(windowStart) && !taskEnd.isAfter(windowEnd);
                } else if (availability.getKind() == AvailabilityKind.UNAVAILABLE
                        && overlaps(windowStart, windowEnd, taskStart, taskEnd)) {
                    overlapsSoftUnavailability = true;
                }
            }
            if (hasPreferredAvailabilityForDay) {
                preferences.add(new Preference(taskFitsPreferredAvailability
                        ? Preference.Kind.RESOURCE : Preference.Kind.AVOID_RESOURCE,
                        employeeResourceId, null, 1));
            }
            if (overlapsSoftUnavailability) {
                preferences.add(new Preference(Preference.Kind.AVOID_RESOURCE, employeeResourceId, null, 1));
            }
        }
        preferences.sort(Comparator.comparing(Preference::resourceId,
                Comparator.nullsLast(Comparator.naturalOrder())).thenComparing(value -> value.kind().name()));
    }

    private boolean isAvailabilityEffective(EmployeeAvailability availability, LocalDate workDate) {
        return Objects.equals(availability.getDayOfWeek(), workDate.getDayOfWeek().getValue())
                && (availability.getValidFrom() == null || !workDate.isBefore(availability.getValidFrom()))
                && (availability.getValidTo() == null || !workDate.isAfter(availability.getValidTo()))
                && !Boolean.TRUE.equals(availability.getMandatory());
    }

    private boolean overlaps(Instant leftStart, Instant leftEnd, Instant rightStart, Instant rightEnd) {
        return leftStart.isBefore(rightEnd) && leftEnd.isAfter(rightStart);
    }

    private static BreakLoadMode breakMode(Schedule schedule) {
        return schedule.getBreakLoadMode() == null ? BreakLoadMode.IGNORE : schedule.getBreakLoadMode();
    }

    private static boolean modelsBreaks(Schedule schedule) {
        return breakMode(schedule) != BreakLoadMode.IGNORE;
    }

    /** Load metric of the hour limits and fairness for the schedule's break mode (level 1 or 2 when not IGNORE). */
    private static LoadMetric loadMetric(Schedule schedule) {
        return switch (breakMode(schedule)) {
            case IGNORE -> LoadMetric.TICKS;
            case NET_DURATION -> LoadMetric.NET_TICKS;
            case SPLIT_BY_PERIOD -> LoadMetric.NET_TICKS_SPLIT;
        };
    }

    /** Breaks of a shift in ticks (one tick = one minute on the Workforce horizon); none when breaks are ignored. */
    static List<TaskBreak> taskBreaks(Schedule schedule, ShiftTemplate shift) {
        if (!modelsBreaks(schedule) || shift == null) {
            return List.of();
        }
        return ShiftBreakRules.effectiveSpans(shift).stream()
                .map(span -> new TaskBreak(span.offsetMinutes(), span.durationMinutes())).toList();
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
                            "metric", loadMetric(schedule), "max", Math.multiplyExact(rule.getValue(), 60));
                }
                case H06_MAX_WEEKLY_HOURS -> {
                    type = "max_load_per_period";
                    params = Map.of("period", new PeriodSpec(PeriodSpec.Unit.WEEK, null),
                            "metric", loadMetric(schedule), "max", Math.multiplyExact(rule.getValue(), 60),
                            "taskScope", new ConstraintScope("tag", COMPLETE_WEEK_TASK_TAG));
                }
                case H07_MAX_CONSECUTIVE_DAYS -> {
                    type = "max_consecutive";
                    params = Map.of("period", new PeriodSpec(PeriodSpec.Unit.DAY, null), "max", rule.getValue());
                }
                case H08_MIN_WEEKLY_REST_HOURS -> {
                    if (rule.getValue() > 0) {
                        type = "min_weekly_rest";
                        params = Map.of("minRestTicks", Math.multiplyExact(rule.getValue(), 60));
                    }
                }
                case MAX_NIGHT_SHIFTS_PER_WEEK -> {
                    type = "max_load_per_period";
                    params = Map.of("period", new PeriodSpec(PeriodSpec.Unit.WEEK, null),
                            "metric", LoadMetric.COUNT, "max", rule.getValue(),
                            "taskScope", new ConstraintScope("tag", NIGHT_TASK_TAG));
                }
                case H09_MIN_CONTRACT_HOURS -> {
                    if (rule.getValue() > 0) {
                        type = "max_load_per_period";
                        params = Map.of("period", new PeriodSpec(PeriodSpec.Unit.WEEK, null),
                                "metric", loadMetric(schedule), "min", Math.multiplyExact(rule.getValue(), 60),
                                "taskScope", new ConstraintScope("tag", COMPLETE_WEEK_TASK_TAG));
                    }
                }
                case H09_MAX_CONTRACT_HOURS -> {
                    type = "max_load_per_period";
                    params = Map.of("period", new PeriodSpec(PeriodSpec.Unit.WEEK, null),
                            "metric", loadMetric(schedule), "max", Math.multiplyExact(rule.getValue(), 60),
                            "taskScope", new ConstraintScope("tag", COMPLETE_WEEK_TASK_TAG));
                }
                default -> {
                    warnings.add("UNSUPPORTED_WORKFORCE_RULE:" + rule.getType().name());
                }
            }
            if (type != null) {
                result.add(new Constraint("workforce-" + rule.getType().name().toLowerCase(Locale.ROOT),
                        type, IEnumEnforcement.Types.STRICTLY_REQUIRED,
                        // Rules are about people: machines and teams are resources too (and not unary), so they
                        // must never fall inside a rule's scope.
                        new ConstraintScope("resourceType", "employee"), params,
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
            params.put("metric", loadMetric(schedule));
            try {
                if (contract.getMinimumHoursPerWeek() != null) {
                    int minimumTicks = contract.getMinimumHoursPerWeek()
                            .multiply(java.math.BigDecimal.valueOf(60)).intValueExact();
                    if (planning.isContractMinimumHoursStrict()) {
                        params.put("min", minimumTicks);
                    } else if (minimumTicks > 0) {
                        constraints.add(new Constraint("contract-minimum-week-" + employee.getId(),
                                "max_load_per_period", IEnumEnforcement.Types.SOFT,
                                new ConstraintScope("resource", resourceIds.get(employee.getId())),
                                Map.of("period", new PeriodSpec(PeriodSpec.Unit.WEEK, null),
                                        "metric", loadMetric(schedule), "min", minimumTicks,
                                        "taskScope", new ConstraintScope("tag", COMPLETE_WEEK_TASK_TAG)),
                                null, planning.getContractMinimumHoursWeight(),
                                planning.getContractMinimumHoursTier()));
                    }
                    if (minimumTicks > 0) {
                        constraints.add(new Constraint("contract-overtime-week-" + employee.getId(),
                                "max_load_per_period", IEnumEnforcement.Types.SOFT,
                                new ConstraintScope("resource", resourceIds.get(employee.getId())),
                                Map.of("period", new PeriodSpec(PeriodSpec.Unit.WEEK, null),
                                        "metric", loadMetric(schedule), "max", minimumTicks,
                                        "taskScope", new ConstraintScope("tag", COMPLETE_WEEK_TASK_TAG)),
                                null, 1, 4));
                    }
                }
                if (contract.getMaximumHoursPerWeek() != null) {
                    params.put("max", contract.getMaximumHoursPerWeek()
                            .multiply(java.math.BigDecimal.valueOf(60)).intValueExact());
                }
                params.put("taskScope", new ConstraintScope("tag", COMPLETE_WEEK_TASK_TAG));
            } catch (ArithmeticException exception) {
                warnings.add("CONTRACT_MAX_NOT_REPRESENTABLE:" + employee.getId());
                continue;
            }
            // A minimum-only contract has no hard bound left when the minimum is not strict.
            if (!params.containsKey("min") && !params.containsKey("max")) {
                continue;
            }
            constraints.add(new Constraint("contract-hours-week-" + employee.getId(),
                    "max_load_per_period", IEnumEnforcement.Types.STRICTLY_REQUIRED,
                    new ConstraintScope("resource", resourceIds.get(employee.getId())),
                    params, null, 0, null));
        }
    }

    private void tagCompleteWeekTasks(List<Task> tasks, Schedule schedule, ZoneId zone) {
        for (int index = 0; index < tasks.size(); index++) {
            Task task = tasks.get(index);
            if (task.release() == null) {
                continue;
            }
            LocalDate weekStart = task.release().atZone(zone).toLocalDate()
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            if (weekStart.isBefore(schedule.getStartDate())
                    || weekStart.plusDays(6).isAfter(schedule.getEndDate())) {
                continue;
            }
            Set<String> tags = new TreeSet<>(task.tags());
            tags.add(COMPLETE_WEEK_TASK_TAG);
            tasks.set(index, new Task(task.id(), task.typeId(), task.name(), task.duration(),
                    task.resourceDurations(), task.demand(), task.priority(), task.required(), task.prize(),
                    task.requirements(), task.release(), task.deadline(), task.dueDate(), task.startSlots(),
                    task.pin(), task.predecessors(), task.setupClass(), tags, task.preferences(),
                    task.attributes(), task.breaks()));
        }
    }

    private double resourceCostPerTick(Employee employee, List<EmployeeContract> contracts, Schedule schedule) {
        java.math.BigDecimal hourlyRate = contracts.stream()
                .filter(contract -> contract.getEmployee() != null
                        && Objects.equals(contract.getEmployee().getId(), employee.getId())
                        && Boolean.TRUE.equals(contract.getActive())
                        && contract.getHourlyRate() != null
                        && contract.getHourlyRate().signum() >= 0
                        && !contract.getStartDate().isAfter(schedule.getEndDate())
                        && (contract.getEndDate() == null
                        || !contract.getEndDate().isBefore(schedule.getStartDate())))
                .map(EmployeeContract::getHourlyRate)
                .max(java.util.Comparator.naturalOrder())
                .orElse(java.math.BigDecimal.ZERO);
        return hourlyRate.divide(java.math.BigDecimal.valueOf(60), 6,
                java.math.RoundingMode.HALF_UP).doubleValue();
    }

    private int fteMilli(Employee employee, List<EmployeeContract> contracts, Schedule schedule) {
        long fteMilliSum = 0;
        long eligibleDays = 0;
        for (LocalDate day = schedule.getStartDate(); !day.isAfter(schedule.getEndDate()); day = day.plusDays(1)) {
            LocalDate contractDate = day;
            EmployeeContract contract = contracts.stream()
                    .filter(value -> value.getEmployee() != null
                            && Objects.equals(value.getEmployee().getId(), employee.getId())
                            && Boolean.TRUE.equals(value.getActive())
                            && (value.getStartDate() == null || !value.getStartDate().isAfter(contractDate))
                            && (value.getEndDate() == null || !value.getEndDate().isBefore(contractDate)))
                    .max(Comparator.comparing(EmployeeContract::getStartDate,
                                    Comparator.nullsFirst(Comparator.naturalOrder()))
                            .thenComparing(EmployeeContract::getId,
                                    Comparator.nullsFirst(Comparator.naturalOrder())))
                    .orElse(null);
            if (contract != null) {
                java.math.BigDecimal fte = contract.getFte() == null
                        ? java.math.BigDecimal.ONE : contract.getFte();
                fteMilliSum += fte.multiply(java.math.BigDecimal.valueOf(1000))
                        .setScale(0, java.math.RoundingMode.HALF_UP).longValueExact();
                eligibleDays++;
            }
        }
        if (eligibleDays == 0) {
            return 1000;
        }
        return Math.toIntExact((fteMilliSum + eligibleDays / 2) / eligibleDays);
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

    private boolean qualifies(Employee employee, CoverageRequirement requirement, Instant shiftStart,
                              Instant shiftEnd, ZoneId zone) {
        LocalDate firstShiftDate = shiftStart.atZone(zone).toLocalDate();
        LocalDate lastShiftDate = shiftEnd.minusNanos(1).atZone(zone).toLocalDate();
        if (requirement.getPosition().getRequiredSkills() != null) {
            for (Skill skill : requirement.getPosition().getRequiredSkills()) {
                if (!hasSkill(employee, skill.getId(), 1, firstShiftDate, lastShiftDate)) {
                    return false;
                }
            }
        }
        if (requirement.getSkillNeeds() != null) {
            for (CoverageSkillNeed need : requirement.getSkillNeeds()) {
                if (need == null || need.getSkill() == null
                        || !hasSkill(employee, need.getSkill().getId(), need.getMinimumLevel(),
                        firstShiftDate, lastShiftDate)) {
                    return false;
                }
            }
        }
        return true;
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

    boolean isClosed(LocalDate day, Schedule schedule, List<WorkforceCalendarEntry> entries) {
        return entries.stream().anyMatch(entry -> (entry.getSite() == null
                || Objects.equals(entry.getSite().getId(), schedule.getSite().getId()))
                && Boolean.TRUE.equals(entry.getExcludeFromPlanning())
                && !day.isBefore(entry.getStartDate()) && !day.isAfter(entry.getEndDate()));
    }

    boolean matchesDay(eu.isygoit.enums.CoverageDayType type, DayOfWeek day) {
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
