package eu.isygoit.service.impl;

import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.model.*;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.data.LineDependencyDto;
import eu.isygoit.dto.data.LineNeedMachineDto;
import eu.isygoit.dto.data.LineMachineNeedDto;
import eu.isygoit.dto.data.ProductionActualDto;
import java.util.stream.Collectors;

/**
 * Independently verifies imported production runs against the APS snapshot and Workforce machine requirements.
 */
final class ProductionVerifier {

    private eu.isygoit.config.WorkforcePlanningProperties planning = new eu.isygoit.config.WorkforcePlanningProperties();

    void setPlanningProperties(eu.isygoit.config.WorkforcePlanningProperties planning) {
        this.planning = planning;
    }

    private record Slot(LocalDate day, Long shiftId) {
    }

    private record RunMachine(ScheduleLineRun run, Machine machine, Instant start, Instant end) {
    }

    List<ScheduleVerifier.Violation> verify(Schedule schedule, List<ScheduleAssignment> assignments,
                                            List<ScheduleLineRun> runs, ProductionModelDto model,
                                            List<MachineShiftRequirement> machineRequirements,
                                            List<WorkforceCalendarEntry> calendarEntries) {
        if (!Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            return List.of();
        }
        List<ScheduleVerifier.Violation> violations = new ArrayList<>();
        if (model == null) {
            return List.of(new ScheduleVerifier.Violation("APS_UNAVAILABLE", "Schedule",
                    Objects.toString(schedule.getId(), ""), "The APS snapshot is unavailable for production verification."));
        }
        List<ScheduleLineRun> safeRuns = runs == null ? List.of() : runs;
        List<ScheduleAssignment> safeAssignments = assignments == null ? List.of() : assignments;
        List<MachineShiftRequirement> safeRequirements = machineRequirements == null
                ? List.of() : machineRequirements;
        List<WorkforceCalendarEntry> safeCalendar = calendarEntries == null ? List.of() : calendarEntries;
        Map<Long, ProductionLineDto> linesById = activeLines(model, schedule);
        Map<String, ScheduleLineRun> runsByTaskId = new HashMap<>();
        safeRuns.stream().filter(run -> run.getSourceTaskId() != null)
                .forEach(run -> runsByTaskId.put(run.getSourceTaskId(), run));

        verifyDependencies(schedule, safeRuns, linesById, safeRequirements, safeCalendar,
                ProductionRequestBuilder.producedRunIds(model),
                model.getActuals() == null ? List.of() : model.getActuals(), violations);
        verifyStaffing(safeRuns, safeAssignments, linesById, safeRequirements, violations);
        verifySupervisorStaffing(schedule, safeRuns, safeAssignments, linesById, runsByTaskId, violations);
        verifyMachineCapacity(schedule, safeAssignments, runsByTaskId, violations);
        return violations.stream().distinct()
                .sorted(Comparator.comparing(ScheduleVerifier.Violation::code)
                        .thenComparing(ScheduleVerifier.Violation::objectId,
                                Comparator.nullsFirst(Comparator.naturalOrder())))
                .toList();
    }

    private Map<Long, ProductionLineDto> activeLines(ProductionModelDto model, Schedule schedule) {
        Map<Long, ProductionLineDto> lines = new HashMap<>();
        if (model.getLines() != null) {
            model.getLines().stream().filter(line -> line != null && line.getId() != null
                            && Boolean.TRUE.equals(line.getActive())
                            && Objects.equals(line.getSiteId(), schedule.getSite().getId()))
                    .forEach(line -> lines.put(line.getId(), line));
        }
        return lines;
    }

    private void verifyDependencies(Schedule schedule, List<ScheduleLineRun> runs,
                                    Map<Long, ProductionLineDto> linesById,
                                    List<MachineShiftRequirement> machineRequirements,
                                    List<WorkforceCalendarEntry> calendarEntries,
                                    Set<String> producedRunIds,
                                    List<ProductionActualDto> actuals,
                                    List<ScheduleVerifier.Violation> violations) {
        Set<Long> productionMachineIds = new HashSet<>();
        linesById.values().stream().filter(line -> line.getNeedMachines() != null)
                .flatMap(line -> line.getNeedMachines().stream())
                .filter(machine -> machine != null && machine.getMachineId() != null)
                .forEach(machine -> productionMachineIds.add(machine.getMachineId()));
        Map<Slot, Integer> slotIndexes =
                slotIndexes(schedule, runs, machineRequirements, calendarEntries, productionMachineIds);
        for (ScheduleLineRun run : runs) {
            ProductionLineDto line = linesById.get(run.getLineId());
            if (line == null || line.getDependencies() == null) {
                continue;
            }
            Integer currentIndex = slotIndexes.get(slot(run));
            for (LineDependencyDto dependency : line.getDependencies()) {
                if (dependency == null || dependency.getType() == null) {
                    continue;
                }
                boolean violated = switch (dependency.getType()) {
                    case SIMULTANEOUS -> !hasRunAt(runs, slotIndexes,
                            dependency.getUpstreamLineId(), currentIndex)
                            && !producedAt(producedRunIds, slotIndexes, dependency.getUpstreamLineId(),
                            currentIndex);
                    case TEMPORAL -> {
                        int offset = dependency.getShiftOffset() == null ? 1 : dependency.getShiftOffset();
                        yield currentIndex == null || offset < 1
                                || !hasRunAt(runs, slotIndexes, dependency.getUpstreamLineId(),
                                currentIndex - offset)
                                && !producedAt(producedRunIds, slotIndexes, dependency.getUpstreamLineId(),
                                currentIndex - offset);
                    }
                    case CONDITIONAL -> !Boolean.TRUE.equals(dependency.getConditionSatisfied());
                    case SEQUENTIAL -> violatesFlow(runs, run, dependency, schedule, actuals)
                            || (planning.isSequentialDependencyCampaign()
                            || dependency.getShiftOffset() != null && dependency.getShiftOffset() > 0)
                            && violatesSequential(runs, run, dependency, schedule,
                            machineRequirements, productionMachineIds);
                    case QUANTITY -> false;
                };
                if (violated) {
                    add(violations, "LINE_DEPENDENCY_VIOLATED", "ProductionLine", run.getLineId(),
                            "A production run violates its " + dependency.getType()
                                    + " dependency on line " + dependency.getUpstreamLineId() + ".");
                }
            }
        }
    }

    private Map<Slot, Integer> slotIndexes(Schedule schedule, List<ScheduleLineRun> runs,
                                           List<MachineShiftRequirement> requirements,
                                           List<WorkforceCalendarEntry> calendarEntries,
                                           Set<Long> productionMachineIds) {
        Map<Long, ShiftTemplate> shiftsById = new LinkedHashMap<>();
        requirements.stream().filter(requirement -> Boolean.TRUE.equals(requirement.getActive())
                        && requirement.getMachine() != null
                        && productionMachineIds.contains(requirement.getMachine().getId())
                        && requirement.getShiftTemplate() != null
                        && Boolean.TRUE.equals(requirement.getShiftTemplate().getActive())
                        && requirement.getShiftTemplate().getId() != null)
                .forEach(requirement -> shiftsById.putIfAbsent(requirement.getShiftTemplate().getId(),
                        requirement.getShiftTemplate()));
        runs.stream().filter(run -> run.getShiftTemplate() != null && run.getShiftTemplate().getId() != null)
                .forEach(run -> shiftsById.putIfAbsent(run.getShiftTemplate().getId(), run.getShiftTemplate()));
        List<ShiftTemplate> shifts = shiftsById.values().stream()
                .sorted(Comparator.comparing(ShiftTemplate::getStartTime).thenComparing(ShiftTemplate::getId))
                .toList();
        Map<Slot, Integer> indexes = new HashMap<>();
        int index = 0;
        for (LocalDate day = schedule.getStartDate(); !day.isAfter(schedule.getEndDate()); day = day.plusDays(1)) {
            if (isClosed(day, schedule, calendarEntries)) {
                continue;
            }
            for (ShiftTemplate shift : shifts) {
                indexes.put(new Slot(day, shift.getId()), index++);
            }
        }
        return indexes;
    }

    private boolean hasRunAt(List<ScheduleLineRun> runs, Map<Slot, Integer> slotIndexes,
                             Long lineId, Integer slotIndex) {
        if (lineId == null || slotIndex == null) {
            return false;
        }
        return runs.stream().anyMatch(run -> Objects.equals(run.getLineId(), lineId)
                && Objects.equals(slotIndexes.get(slot(run)), slotIndex));
    }

    private boolean producedAt(Set<String> producedRunIds, Map<Slot, Integer> slotIndexes,
                               Long lineId, Integer slotIndex) {
        return lineId != null && slotIndex != null && slotIndexes.entrySet().stream()
                .anyMatch(entry -> Objects.equals(entry.getValue(), slotIndex) && producedRunIds.contains(
                        ProductionTaskIds.runId(lineId, entry.getKey().day(), entry.getKey().shiftId())));
    }

    /** The downstream line never starts more than the upstream line has finished (plus the leftover actuals). */
    private boolean violatesFlow(List<ScheduleLineRun> runs, ScheduleLineRun downstream,
                                 LineDependencyDto dependency, Schedule schedule,
                                 List<ProductionActualDto> actuals) {
        if (dependency.getUpstreamLineId() == null) {
            return false;
        }
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        Instant start = runStart(downstream, zone);
        Set<String> plannedRunIds = runs.stream().map(ScheduleLineRun::getSourceTaskId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        long initial = Math.max(0, unplannedActualQuantity(actuals, dependency.getUpstreamLineId(), plannedRunIds)
                - unplannedActualQuantity(actuals, downstream.getLineId(), plannedRunIds));
        long finished = initial + runs.stream()
                .filter(run -> Objects.equals(run.getLineId(), dependency.getUpstreamLineId()))
                .filter(run -> !runEnd(run, zone).isAfter(start))
                .mapToLong(ProductionVerifier::flowQuantity)
                .sum();
        long started = runs.stream()
                .filter(run -> Objects.equals(run.getLineId(), downstream.getLineId()))
                .filter(run -> !runStart(run, zone).isAfter(start))
                .mapToLong(ProductionVerifier::flowQuantity)
                .sum();
        return started > finished;
    }

    /**
     * The quantity the solver balanced the flow with. The planned quantity depends on the machines finally selected
     * and on setup times, so comparing it would reject results that satisfy the submitted constraints.
     */
    private static long flowQuantity(ScheduleLineRun run) {
        return run.getGuaranteedQuantity() != null ? run.getGuaranteedQuantity()
                : Objects.requireNonNullElse(run.getPlannedQuantity(), 0L);
    }

    private static long unplannedActualQuantity(List<ProductionActualDto> actuals, Long lineId,
                                                Set<String> plannedRunIds) {
        return actuals.stream()
                .filter(actual -> actual != null && Objects.equals(actual.getLineId(), lineId)
                        && actual.getWorkDate() != null && actual.getShiftTemplateId() != null
                        && actual.getProducedQuantity() != null)
                .filter(actual -> !plannedRunIds.contains(ProductionTaskIds.runId(lineId, actual.getWorkDate(),
                        actual.getShiftTemplateId())))
                .mapToLong(actual -> actual.getProducedQuantity())
                .sum();
    }

    private boolean violatesSequential(List<ScheduleLineRun> runs, ScheduleLineRun downstream,
                                       LineDependencyDto dependency, Schedule schedule,
                                       List<MachineShiftRequirement> requirements,
                                       Set<Long> productionMachineIds) {
        if (dependency.getUpstreamLineId() == null) {
            return false;
        }
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        int lagMinutes = sequentialLagMinutes(schedule, runs, requirements, productionMachineIds) * Math.max(0,
                dependency.getShiftOffset() == null ? 0 : dependency.getShiftOffset());
        Instant downstreamStart = runStart(downstream, zone);
        return runs.stream().filter(run -> Objects.equals(run.getLineId(), dependency.getUpstreamLineId()))
                .anyMatch(upstream -> runEnd(upstream, zone).plusSeconds(lagMinutes * 60L)
                        .isAfter(downstreamStart));
    }

    private int sequentialLagMinutes(Schedule schedule, List<ScheduleLineRun> runs,
                                     List<MachineShiftRequirement> requirements,
                                     Set<Long> productionMachineIds) {
        ShiftTemplate firstShift = requirements.stream().filter(requirement ->
                        Boolean.TRUE.equals(requirement.getActive()) && requirement.getMachine() != null
                                && productionMachineIds.contains(requirement.getMachine().getId())
                                && requirement.getShiftTemplate() != null
                                && Boolean.TRUE.equals(requirement.getShiftTemplate().getActive()))
                .map(MachineShiftRequirement::getShiftTemplate)
                .sorted(Comparator.comparing(ShiftTemplate::getStartTime).thenComparing(ShiftTemplate::getId))
                .findFirst().orElseGet(() -> runs.stream().map(ScheduleLineRun::getShiftTemplate)
                        .filter(Objects::nonNull)
                        .sorted(Comparator.comparing(ShiftTemplate::getStartTime)
                                .thenComparing(ShiftTemplate::getId))
                        .findFirst().orElse(null));
        if (firstShift == null) {
            return 0;
        }
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        Instant start = schedule.getStartDate().atTime(firstShift.getStartTime()).atZone(zone).toInstant();
        LocalDate endDay = firstShift.getEndTime().isAfter(firstShift.getStartTime())
                ? schedule.getStartDate() : schedule.getStartDate().plusDays(1);
        Instant end = endDay.atTime(firstShift.getEndTime()).atZone(zone).toInstant();
        return (int) Duration.between(start, end).toMinutes();
    }

    private void verifyStaffing(List<ScheduleLineRun> runs, List<ScheduleAssignment> assignments,
                                Map<Long, ProductionLineDto> linesById,
                                List<MachineShiftRequirement> requirements,
                                List<ScheduleVerifier.Violation> violations) {
        Map<String, Map<Integer, Integer>> assignedByRunAndNeed = new HashMap<>();
        for (ScheduleAssignment assignment : assignments) {
            ProductionTaskIds.OperatorTask task = ProductionTaskIds.operatorTask(assignment.getSourceTaskId());
            if (task != null) {
                assignedByRunAndNeed.computeIfAbsent(task.runId(), ignored -> new HashMap<>())
                        .merge(task.needIndex(), 1, Integer::sum);
            }
        }
        for (ScheduleLineRun run : runs) {
            ProductionLineDto line = linesById.get(run.getLineId());
            if (line == null || line.getMachineNeeds() == null || line.getMachineNeeds().isEmpty()) {
                continue;
            }
            Map<Integer, Integer> assigned = assignedByRunAndNeed.getOrDefault(run.getSourceTaskId(), Map.of());
            for (int i = 0; i < line.getMachineNeeds().size(); i++) {
                LineMachineNeedDto need = line.getMachineNeeds().get(i);
                Integer expected = expectedOperators(line, need, run, requirements);
                int actual = assigned.getOrDefault(i + 1, 0);
                if (expected == null || actual < expected) {
                    violations.add(new ScheduleVerifier.Violation("RUN_UNDERSTAFFED", "ScheduleLineRun",
                            run.getSourceTaskId(), expected == null
                            ? "The required operator count for production run " + run.getSourceTaskId()
                            + " cannot be determined from the active machine requirements."
                            : "Production run " + run.getSourceTaskId() + " has " + actual
                            + " operators for need " + need.getLabel() + "; " + expected + " are required."));
                }
            }
        }
        Set<String> runIds = runs.stream().map(ScheduleLineRun::getSourceTaskId)
                .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet());
        for (ScheduleAssignment assignment : assignments) {
            ProductionTaskIds.OperatorTask task = ProductionTaskIds.operatorTask(assignment.getSourceTaskId());
            if (task != null && !runIds.contains(task.runId())) {
                add(violations, "RUN_UNDERSTAFFED", "ProductionLine", task.lineId(),
                        "A production operator assignment does not reference an imported run.");
            }
        }
    }

    private void verifySupervisorStaffing(Schedule schedule, List<ScheduleLineRun> runs,
                                          List<ScheduleAssignment> assignments,
                                          Map<Long, ProductionLineDto> linesById,
                                          Map<String, ScheduleLineRun> runsByTaskId,
                                          List<ScheduleVerifier.Violation> violations) {
        Map<String, List<ScheduleAssignment>> byRun = new HashMap<>();
        for (ScheduleAssignment assignment : assignments) {
            ProductionTaskIds.SupervisorTask task =
                    ProductionTaskIds.supervisorTask(assignment.getSourceTaskId());
            if (task == null) {
                continue;
            }
            ScheduleLineRun run = runsByTaskId.get(task.runId());
            if (run == null || !Objects.equals(run.getLineId(), task.lineId())) {
                violations.add(new ScheduleVerifier.Violation("RUN_SUPERVISOR_INVALID", "ProductionLine",
                        Objects.toString(task.lineId(), ""), "A supervisor assignment does not reference its run."));
                continue;
            }
            byRun.computeIfAbsent(task.runId(), ignored -> new ArrayList<>()).add(assignment);
        }
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        for (ScheduleLineRun run : runs) {
            ProductionLineDto line = linesById.get(run.getLineId());
            List<ScheduleAssignment> supervisors = byRun.getOrDefault(run.getSourceTaskId(), List.of());
            if (line == null || line.getSupervisorSkillId() == null) {
                if (!supervisors.isEmpty()) {
                    violations.add(new ScheduleVerifier.Violation("RUN_SUPERVISOR_INVALID", "ScheduleLineRun",
                            run.getSourceTaskId(), "A run has a supervisor but its APS line has no supervisor skill."));
                }
                continue;
            }
            if (supervisors.size() != 1) {
                violations.add(new ScheduleVerifier.Violation("RUN_SUPERVISOR_MISSING", "ScheduleLineRun",
                        run.getSourceTaskId(), "A run with a supervisor skill must have exactly one supervisor."));
                continue;
            }
            ScheduleAssignment assignment = supervisors.get(0);
            ProductionTaskIds.SupervisorTask task =
                    ProductionTaskIds.supervisorTask(assignment.getSourceTaskId());
            boolean mappingValid = task != null && Objects.equals(task.lineId(), run.getLineId())
                    && Objects.equals(task.workDate(), run.getWorkDate())
                    && run.getShiftTemplate() != null
                    && Objects.equals(task.shiftTemplateId(), run.getShiftTemplate().getId())
                    && Objects.equals(assignment.getWorkDate(), run.getWorkDate())
                    && assignment.getShiftTemplate() != null
                    && Objects.equals(assignment.getShiftTemplate().getId(), run.getShiftTemplate().getId());
            Integer minimumLevel = line.getSupervisorMinLevel();
            if (!mappingValid || minimumLevel == null || minimumLevel < 1 || minimumLevel > 5
                    || !hasSupervisorSkill(assignment.getEmployee(), line.getSupervisorSkillId(), minimumLevel,
                    assignment, zone)) {
                violations.add(new ScheduleVerifier.Violation("RUN_SUPERVISOR_UNQUALIFIED", "ScheduleLineRun",
                        run.getSourceTaskId(),
                        "The assigned supervisor does not have the required skill and level for the full shift."));
            }
        }
    }

    private boolean hasSupervisorSkill(Employee employee, Long skillId, int minimumLevel,
                                       ScheduleAssignment assignment, ZoneId zone) {
        if (employee == null || employee.getSkills() == null || assignment.getStartAt() == null
                || assignment.getEndAt() == null || !assignment.getStartAt().isBefore(assignment.getEndAt())) {
            return false;
        }
        LocalDate firstDate = assignment.getStartAt().atZone(zone).toLocalDate();
        LocalDate lastDate = assignment.getEndAt().minusNanos(1).atZone(zone).toLocalDate();
        return employee.getSkills().stream().anyMatch(value -> value.getSkill() != null
                && Boolean.TRUE.equals(value.getSkill().getActive())
                && Objects.equals(value.getSkill().getId(), skillId)
                && value.getLevel() != null && value.getLevel() >= minimumLevel
                && value.getValidFrom() != null && !value.getValidFrom().isAfter(firstDate)
                && (value.getValidTo() == null || !value.getValidTo().isBefore(lastDate)));
    }

    private Integer expectedOperators(ProductionLineDto line, LineMachineNeedDto need, ScheduleLineRun run,
                                      List<MachineShiftRequirement> requirements) {
        if (need == null || need.getMachineCount() == null || need.getMachineCount() < 1
                || line.getNeedMachines() == null) {
            return null;
        }
        Set<Long> candidateMachineIds = new HashSet<>();
        for (LineNeedMachineDto machine : line.getNeedMachines()) {
            if (machine != null && machine.getMachineId() != null && machine.getNeedLabel() != null
                    && need.getLabel() != null && need.getLabel().equalsIgnoreCase(machine.getNeedLabel())) {
                candidateMachineIds.add(machine.getMachineId());
            }
        }
        var maximum = requirements.stream().filter(requirement -> Boolean.TRUE.equals(requirement.getActive())
                        && requirement.getOperatorCount() != null && requirement.getMachine() != null
                        && candidateMachineIds.contains(requirement.getMachine().getId())
                        && requirement.getShiftTemplate() != null && run.getShiftTemplate() != null
                        && Objects.equals(requirement.getShiftTemplate().getId(), run.getShiftTemplate().getId())
                        && (requirement.getStartDate() == null || !run.getWorkDate().isBefore(requirement.getStartDate()))
                        && (requirement.getEndDate() == null || !run.getWorkDate().isAfter(requirement.getEndDate()))
                        && matchesDay(requirement.getDayType(), run.getWorkDate()))
                .mapToInt(requirement -> need.getMachineCount() * requirement.getOperatorCount())
                .max();
        return maximum.isPresent() ? maximum.getAsInt() : null;
    }

    private void verifyMachineCapacity(Schedule schedule, List<ScheduleAssignment> assignments,
                                      Map<String, ScheduleLineRun> runsByTaskId,
                                      List<ScheduleVerifier.Violation> violations) {
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        Map<Long, Map<String, RunMachine>> byMachine = new HashMap<>();
        for (ScheduleAssignment assignment : assignments) {
            ProductionTaskIds.OperatorTask task = ProductionTaskIds.operatorTask(assignment.getSourceTaskId());
            if (task == null || assignment.getMachine() == null || assignment.getMachine().getId() == null) {
                continue;
            }
            ScheduleLineRun run = runsByTaskId.get(task.runId());
            if (run == null) {
                continue;
            }
            Machine machine = assignment.getMachine();
            byMachine.computeIfAbsent(machine.getId(), ignored -> new HashMap<>()).putIfAbsent(run.getSourceTaskId(),
                    new RunMachine(run, machine, runStart(run, zone), runEnd(run, zone)));
        }
        byMachine.forEach((machineId, machineRuns) -> {
            List<RunMachine> ordered = machineRuns.values().stream()
                    .sorted(Comparator.comparing(RunMachine::start)).toList();
            int capacity = Math.max(1, ordered.get(0).machine().getCapacity() == null
                    ? 1 : ordered.get(0).machine().getCapacity());
            for (RunMachine run : ordered) {
                long overlapping = ordered.stream().filter(other -> other.start().isBefore(run.end())
                        && other.end().isAfter(run.start())).count();
                if (overlapping > capacity) {
                    add(violations, "MACHINE_CAPACITY_EXCEEDED", "Machine", machineId,
                            "Machine " + machineId + " is used by " + overlapping + " overlapping production runs; "
                                    + capacity + " are allowed.");
                    break;
                }
            }
        });
    }

    private Slot slot(ScheduleLineRun run) {
        return new Slot(run.getWorkDate(), run.getShiftTemplate() == null
                ? null : run.getShiftTemplate().getId());
    }

    private Instant runStart(ScheduleLineRun run, ZoneId zone) {
        return run.getWorkDate().atTime(run.getShiftTemplate().getStartTime()).atZone(zone).toInstant();
    }

    private Instant runEnd(ScheduleLineRun run, ZoneId zone) {
        LocalDate endDate = run.getShiftTemplate().getEndTime().isAfter(run.getShiftTemplate().getStartTime())
                ? run.getWorkDate() : run.getWorkDate().plusDays(1);
        return endDate.atTime(run.getShiftTemplate().getEndTime()).atZone(zone).toInstant();
    }

    private boolean isClosed(LocalDate day, Schedule schedule, List<WorkforceCalendarEntry> entries) {
        return entries.stream().anyMatch(entry -> (entry.getSite() == null
                || Objects.equals(entry.getSite().getId(), schedule.getSite().getId()))
                && Boolean.TRUE.equals(entry.getExcludeFromPlanning())
                && !day.isBefore(entry.getStartDate()) && !day.isAfter(entry.getEndDate()));
    }

    private boolean matchesDay(CoverageDayType type, LocalDate day) {
        return type == null || type == CoverageDayType.EVERY_DAY
                || (type == CoverageDayType.WEEKDAY && day.getDayOfWeek().getValue() <= 5)
                || (type == CoverageDayType.WEEKEND && day.getDayOfWeek().getValue() >= 6);
    }

    private void add(List<ScheduleVerifier.Violation> violations, String code, String objectType,
                     Long objectId, String message) {
        violations.add(new ScheduleVerifier.Violation(code, objectType,
                objectId == null ? null : String.valueOf(objectId), message));
    }
}
