package eu.isygoit.service.impl;

import eu.isygoit.dto.request.PrecedenceRef;
import eu.isygoit.dto.request.Task;
import eu.isygoit.dto.response.Assignment;
import eu.isygoit.dto.response.ResourceAssignment;
import eu.isygoit.model.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;
import eu.isygoit.dto.data.LineMachineNeedDto;
import eu.isygoit.dto.data.LineNeedMachineDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProductionModelDto;

/**
 * Turns the production tasks of a Plan Core result (runs, operators and supervisors) into Workforce data and
 * re-checks what the solver promised: every selected run is fully staffed, its predecessors are selected, and no
 * machine runs more simultaneous runs than its capacity. Planned quantities are recalculated from the matching APS
 * snapshot and selected machines. Pure: it persists nothing and throws {@link IllegalArgumentException} when the
 * result cannot be trusted.
 */
final class ProductionResultImporter {

    /** One operator of a run, resolved to Workforce objects (not yet checked against contracts and teams). */
    record OperatorDraft(String taskId, Employee employee, Team team, Machine machine, ShiftTemplate shift,
                         LocalDate workDate, Instant start, Instant end) {
    }

    static Imported importAll(String tenant, Schedule schedule, Long jobId, List<Assignment> production,
                              Map<String, Task> submittedTasks, Map<String, Employee> employeesByResource,
                              Map<String, Machine> machinesByResource, List<Team> teams,
                              Map<Long, ShiftTemplate> shifts, Set<String> lockedTaskIds,
                              ProductionModelDto productionModel) {
        return importAll(tenant, schedule, jobId, production, submittedTasks, employeesByResource,
                machinesByResource, teams, shifts, lockedTaskIds, productionModel, Map.of());
    }

    static Imported importAll(String tenant, Schedule schedule, Long jobId, List<Assignment> production,
                              Map<String, Task> submittedTasks, Map<String, Employee> employeesByResource,
                              Map<String, Machine> machinesByResource, List<Team> teams,
                              Map<Long, ShiftTemplate> shifts, Set<String> lockedTaskIds,
                              ProductionModelDto productionModel,
                              Map<Long, Integer> capacityOverrides) {
        Map<String, Assignment> selected = new HashMap<>();
        production.forEach(assignment -> selected.put(assignment.taskId(), assignment));
        Map<String, Map<Integer, List<Machine>>> machinesByRun = new HashMap<>();
        List<ScheduleLineRun> runs = new ArrayList<>();
        for (Assignment assignment : production) {
            if (!ProductionTaskIds.isRun(assignment.taskId())) {
                continue;
            }
            Task task = requireTask(submittedTasks, assignment);
            Map<String, List<String>> byRole = resourcesByRole(assignment);
            Map<Integer, List<Machine>> perNeed = new TreeMap<>();
            for (var requirement : task.effectiveRequirements()) {
                List<String> chosen = byRole.getOrDefault(requirement.role(), List.of());
                if (chosen.size() != requirement.count() || new HashSet<>(chosen).size() != chosen.size()
                        || !requirement.selector().resourceIds().containsAll(chosen)) {
                    throw new IllegalArgumentException("A production run does not use the machines it asked for.");
                }
                int need = Integer.parseInt(requirement.role().substring(requirement.role().lastIndexOf('-') + 1));
                List<Machine> machines = new ArrayList<>();
                for (String resourceId : chosen) {
                    Machine machine = machinesByResource.get(resourceId);
                    if (machine == null) {
                        throw new IllegalArgumentException("A production run uses an unknown machine.");
                    }
                    machines.add(machine);
                }
                machines.sort(Comparator.comparing(Machine::getId));
                perNeed.put(need, machines);
            }
            machinesByRun.put(assignment.taskId(), perNeed);
            for (PrecedenceRef predecessor : task.predecessors()) {
                if (predecessor.presence() == PrecedenceRef.Presence.IMPLIES
                        && !selected.containsKey(predecessor.taskId())) {
                    throw new IllegalArgumentException("A production run runs without the run it depends on.");
                }
            }
            Map<String, Object> attributes = task.attributes();
            ShiftTemplate shift = shifts.get(longOf(attributes.get("shiftTemplateId")));
            if (shift == null) {
                throw new IllegalArgumentException("A production run references an unknown shift.");
            }
            ProductionLineDto line = productionModel.getLines().stream()
                    .filter(value -> Objects.equals(value.getId(), longOf(attributes.get("lineId"))))
                    .findFirst().orElseThrow(() ->
                            new IllegalArgumentException("A production run references an unknown APS line."));
            long plannedQuantity = plannedQuantity(line, perNeed);
            // Same reduction as the solver for the setup time taken out of the shift.
            if (task.duration() != null && task.release() != null && task.deadline() != null) {
                long slotMinutes = java.time.Duration.between(task.release(), task.deadline()).toMinutes();
                if (slotMinutes > 0 && task.duration() < slotMinutes) {
                    plannedQuantity = plannedQuantity * task.duration() / slotMinutes;
                }
            }
            runs.add(ScheduleLineRun.builder().tenant(tenant).schedule(schedule)
                    .lineId(longOf(attributes.get("lineId")))
                    .lineCode(text(attributes.get("lineCode"))).lineName(text(attributes.get("lineName")))
                    .projectId(zeroToNull(longOf(attributes.get("projectId"))))
                    .workDate(LocalDate.parse(String.valueOf(attributes.get("workDate")))).shiftTemplate(shift)
                    .guaranteedQuantity(longOf(attributes.get("guaranteedQuantity")))
                    .plannedQuantity(plannedQuantity).sourceJobId(jobId)
                    .sourceTaskId(assignment.taskId()).build());
        }
        checkFullyStaffed(submittedTasks, selected, productionModel);
        checkMachineCapacity(production, machinesByRun, submittedTasks, capacityOverrides);

        List<OperatorDraft> operators = new ArrayList<>();
        List<SupervisorDraft> supervisors = new ArrayList<>();
        for (Assignment assignment : production) {
            if (ProductionTaskIds.isOperator(assignment.taskId())) {
                Task task = requireTask(submittedTasks, assignment);
                Map<String, Object> attributes = task.attributes();
                String runId = String.valueOf(attributes.get("runId"));
                if (!selected.containsKey(runId)) {
                    throw new IllegalArgumentException(
                            "A production operator is assigned to a run that does not run.");
                }
                Map<String, List<String>> byRole = resourcesByRole(assignment);
                for (var requirement : task.effectiveRequirements()) {
                    List<String> chosen = byRole.getOrDefault(requirement.role(), List.of());
                    if (chosen.size() != 1 || !requirement.selector().resourceIds().contains(chosen.get(0))) {
                        throw new IllegalArgumentException(
                                "A production operator does not match the stored request.");
                    }
                }
                Employee employee = employeesByResource.get(byRole.get("employee").get(0));
                LocalDate workDate = LocalDate.parse(String.valueOf(attributes.get("workDate")));
                String teamResourceId = byRole.get("team").get(0);
                Team team = teams.stream().filter(value -> value.getId() != null && Objects.equals(
                        PlanningRequestBuilder.teamResourceId(schedule.getId(), value.getId(), workDate),
                        teamResourceId)).findFirst().orElse(null);
                int need = (int) (long) longOf(attributes.get("needIndex"));
                int perMachine = Math.max(1, (int) (long) longOf(attributes.get("operatorsPerMachine")));
                int ordinal = (int) (long) longOf(attributes.get("ordinal"));
                List<Machine> machines = machinesByRun.getOrDefault(runId, Map.of()).getOrDefault(need, List.of());
                int machineIndex = ordinal / perMachine;
                ShiftTemplate shift = shifts.get(longOf(attributes.get("shiftTemplateId")));
                if (employee == null || team == null || shift == null || machineIndex >= machines.size()) {
                    throw new IllegalArgumentException("A production operator references an unknown employee, team,"
                            + " shift or machine.");
                }
                operators.add(new OperatorDraft(assignment.taskId(), employee, team, machines.get(machineIndex), shift,
                        workDate, assignment.start(), assignment.end()));
            } else if (ProductionTaskIds.isSupervisor(assignment.taskId())) {
                Task task = requireTask(submittedTasks, assignment);
                Map<String, Object> attributes = task.attributes();
                ProductionTaskIds.SupervisorTask supervisorTask =
                        ProductionTaskIds.supervisorTask(assignment.taskId());
                String runId = String.valueOf(attributes.get("runId"));
                if (supervisorTask == null || !Objects.equals(supervisorTask.runId(), runId)
                        || !selected.containsKey(runId)
                        || !Objects.equals(supervisorTask.lineId(), longOf(attributes.get("lineId")))) {
                    throw new IllegalArgumentException(
                            "A production supervisor is assigned to an invalid or unselected run.");
                }
                Map<String, List<String>> byRole = resourcesByRole(assignment);
                for (var requirement : task.effectiveRequirements()) {
                    List<String> chosen = byRole.getOrDefault(requirement.role(), List.of());
                    if (chosen.size() != requirement.count() || new HashSet<>(chosen).size() != chosen.size()
                            || !requirement.selector().resourceIds().containsAll(chosen)) {
                        throw new IllegalArgumentException("A production supervisor does not match the stored request.");
                    }
                }
                Employee employee = employeesByResource.get(byRole.getOrDefault("employee", List.of()).stream()
                        .findFirst().orElse(null));
                LocalDate workDate = LocalDate.parse(String.valueOf(attributes.get("workDate")));
                ShiftTemplate shift = shifts.get(longOf(attributes.get("shiftTemplateId")));
                if (employee == null || shift == null || !Objects.equals(supervisorTask.workDate(), workDate)
                        || !Objects.equals(supervisorTask.shiftTemplateId(), shift.getId())) {
                    throw new IllegalArgumentException(
                            "A production supervisor references an unknown employee or shift.");
                }
                supervisors.add(new SupervisorDraft(assignment.taskId(), employee, shift, workDate,
                        assignment.start(), assignment.end()));
            }
        }
        return new Imported(runs, operators, supervisors);
    }

    /**
     * Every staff task of a selected run is selected, and no staff task is selected without its run.
     */
    private static void checkFullyStaffed(Map<String, Task> submittedTasks, Map<String, Assignment> selected,
                                          ProductionModelDto productionModel) {
        Map<String, Integer> expected = new HashMap<>();
        for (Task task : submittedTasks.values()) {
            if (ProductionTaskIds.isOperator(task.id())) {
                expected.merge(String.valueOf(task.attributes().get("runId")), 1, Integer::sum);
            }
        }
        Map<String, Integer> actual = new HashMap<>();
        for (String taskId : selected.keySet()) {
            if (ProductionTaskIds.isOperator(taskId)) {
                Task task = submittedTasks.get(taskId);
                actual.merge(String.valueOf(task.attributes().get("runId")), 1, Integer::sum);
            }
        }
        for (String taskId : selected.keySet()) {
            if (ProductionTaskIds.isRun(taskId) && !Objects.equals(expected.getOrDefault(taskId, 0),
                    actual.getOrDefault(taskId, 0))) {
                throw new IllegalArgumentException("A production run is not fully staffed.");
            }
        }
        Map<Long, ProductionLineDto> linesById = productionModel.getLines().stream()
                .filter(Objects::nonNull).filter(line -> line.getId() != null)
                .collect(Collectors.toMap(ProductionLineDto::getId, line -> line, (left, right) -> left));
        for (String taskId : selected.keySet()) {
            if (!ProductionTaskIds.isRun(taskId)) {
                continue;
            }
            Task run = submittedTasks.get(taskId);
            Long lineId = run == null ? null : longOf(run.attributes().get("lineId"));
            ProductionLineDto line = linesById.get(lineId);
            int expectedSupervisors = line != null && line.getSupervisorSkillId() != null ? 1 : 0;
            long actualSupervisors = selected.keySet().stream().filter(ProductionTaskIds::isSupervisor)
                    .map(submittedTasks::get).filter(Objects::nonNull)
                    .filter(task -> Objects.equals(String.valueOf(task.attributes().get("runId")), taskId))
                    .count();
            if (actualSupervisors != expectedSupervisors) {
                throw new IllegalArgumentException("A production run does not have exactly one required supervisor.");
            }
        }
        for (String taskId : selected.keySet()) {
            if (!ProductionTaskIds.isSupervisor(taskId)) {
                continue;
            }
            Task task = submittedTasks.get(taskId);
            if (task == null || !selected.containsKey(String.valueOf(task.attributes().get("runId")))) {
                throw new IllegalArgumentException("A production supervisor is assigned without its run.");
            }
        }
    }

    private ProductionResultImporter() {
    }

    record SupervisorDraft(String taskId, Employee employee, ShiftTemplate shift, LocalDate workDate,
                           Instant start, Instant end) {
    }

    private static long plannedQuantity(ProductionLineDto line, Map<Integer, List<Machine>> machinesByNeed) {
        if (line.getRatePerShift() == null || line.getRatePerShift() < 1
                || line.getMachineNeeds() == null || line.getMachineNeeds().isEmpty()
                || line.getNeedMachines() == null || machinesByNeed.size() != line.getMachineNeeds().size()) {
            throw new IllegalArgumentException("A production line lacks the data required to calculate its output.");
        }
        int slowest = 100;
        for (Map.Entry<Integer, List<Machine>> entry : machinesByNeed.entrySet()) {
            int needIndex = entry.getKey() - 1;
            if (needIndex < 0 || needIndex >= line.getMachineNeeds().size()) {
                throw new IllegalArgumentException("A production run references an unknown machine need.");
            }
            LineMachineNeedDto need = line.getMachineNeeds().get(needIndex);
            if (need.getMachineCount() == null || need.getMachineCount() != entry.getValue().size()) {
                throw new IllegalArgumentException("A production run does not satisfy its APS machine need.");
            }
            for (Machine machine : entry.getValue()) {
                LineNeedMachineDto selected = line.getNeedMachines().stream()
                        .filter(value -> Objects.equals(value.getMachineId(), machine.getId())
                                && value.getNeedLabel() != null && need.getLabel() != null
                                && value.getNeedLabel().equalsIgnoreCase(need.getLabel()))
                        .findFirst().orElseThrow(() -> new IllegalArgumentException(
                                "A selected machine is not compatible with its APS machine need."));
                if (selected.getSpeedPercent() != null) {
                    slowest = Math.min(slowest, selected.getSpeedPercent());
                }
            }
        }
        int yield = line.getYieldPercent() == null ? 100 : line.getYieldPercent();
        return (long) Math.floor(line.getRatePerShift() * (slowest / 100.0) * (yield / 100.0));
    }

    record Imported(List<ScheduleLineRun> runs, List<OperatorDraft> operators,
                    List<SupervisorDraft> supervisors) {
    }

    private static void checkMachineCapacity(List<Assignment> production,
                                             Map<String, Map<Integer, List<Machine>>> machinesByRun,
                                             Map<String, Task> submittedTasks,
                                             Map<Long, Integer> capacityOverrides) {
        Map<Long, List<Assignment>> byMachine = new HashMap<>();
        for (Assignment assignment : production) {
            if (!ProductionTaskIds.isRun(assignment.taskId())) {
                continue;
            }
            machinesByRun.get(assignment.taskId()).values().stream().flatMap(List::stream)
                    .map(Machine::getId).collect(Collectors.toSet())
                    .forEach(id -> byMachine.computeIfAbsent(id, key -> new ArrayList<>()).add(assignment));
        }
        for (Map.Entry<Long, List<Assignment>> entry : byMachine.entrySet()) {
            Machine machine = machinesByRun.values().stream().flatMap(value -> value.values().stream())
                    .flatMap(List::stream).filter(value -> Objects.equals(value.getId(), entry.getKey()))
                    .findFirst().orElseThrow();
            int capacity = capacityOverrides.getOrDefault(machine.getId(),
                    machine.getCapacity() == null ? 1 : Math.max(1, machine.getCapacity()));
            for (Assignment left : entry.getValue()) {
                long overlapping = entry.getValue().stream().filter(right ->
                        right.start().isBefore(left.end()) && right.end().isAfter(left.start())).count();
                if (overlapping > capacity) {
                    throw new IllegalArgumentException("A machine runs more simultaneous runs than its capacity.");
                }
            }
        }
    }

    private static Task requireTask(Map<String, Task> submittedTasks, Assignment assignment) {
        Task task = submittedTasks.get(assignment.taskId());
        if (task == null || assignment.resources() == null) {
            throw new IllegalArgumentException("Plan Core result does not match the stored production request.");
        }
        return task;
    }

    private static Map<String, List<String>> resourcesByRole(Assignment assignment) {
        Map<String, List<String>> result = new HashMap<>();
        for (ResourceAssignment resource : assignment.resources()) {
            if (resource.role() == null) {
                throw new IllegalArgumentException("Plan Core result has a resource without a role.");
            }
            result.computeIfAbsent(resource.role(), key -> new ArrayList<>()).add(resource.resourceId());
        }
        return result;
    }

    private static Long longOf(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.valueOf(String.valueOf(value));
            } catch (NumberFormatException ignored) {
                // falls through
            }
        }
        throw new IllegalArgumentException("A production task lacks a required attribute.");
    }

    private static Long zeroToNull(Long value) {
        return value == null || value == 0L ? null : value;
    }

    private static String text(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
