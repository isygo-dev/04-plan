package eu.isygoit.service.impl;

import eu.isygoit.dto.data.ScheduleDependencyGraphDto;
import eu.isygoit.dto.data.ScheduleFindingDto;
import eu.isygoit.dto.data.ScheduleMetricsDto;
import eu.isygoit.dto.data.ScheduleProductionDashboardDto;
import eu.isygoit.dto.data.ScheduleProductionEmployeeDto;
import eu.isygoit.dto.data.ScheduleProductionGlobalDto;
import eu.isygoit.dto.data.ScheduleProductionLineMetricDto;
import eu.isygoit.dto.data.ScheduleProductionMachineSlotDto;
import eu.isygoit.dto.data.ScheduleProductionOrderMetricDto;
import eu.isygoit.dto.data.ScheduleProductionProjectDto;
import eu.isygoit.dto.data.ScheduleProductionRunDto;
import eu.isygoit.dto.data.ScheduleSetupChecklistDto;
import eu.isygoit.enums.ProductionEventType;
import eu.isygoit.enums.ScheduleFindingSeverity;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.EmployeeContract;
import eu.isygoit.model.Machine;
import eu.isygoit.model.ProductionEvent;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleAssignment;
import eu.isygoit.model.ScheduleFinding;
import eu.isygoit.model.ScheduleLineRun;
import eu.isygoit.model.ScheduleOrderAllocation;
import eu.isygoit.model.ScheduleProductionLineSnapshot;
import eu.isygoit.model.ShiftTemplate;
import eu.isygoit.remote.aps.ApsLineDependency;
import eu.isygoit.remote.aps.ApsProductionLine;
import eu.isygoit.remote.aps.ApsProductionModel;
import eu.isygoit.remote.aps.ApsProject;
import eu.isygoit.repository.EmployeeContractRepository;
import eu.isygoit.repository.MachineRepository;
import eu.isygoit.repository.ProductionEventRepository;
import eu.isygoit.repository.ScheduleAssignmentRepository;
import eu.isygoit.repository.ScheduleFindingRepository;
import eu.isygoit.repository.ScheduleLineRunRepository;
import eu.isygoit.repository.ScheduleOrderAllocationRepository;
import eu.isygoit.repository.ScheduleProductionLineSnapshotRepository;
import eu.isygoit.repository.ScheduleRepository;
import eu.isygoit.repository.ShiftTemplateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ScheduleProductionAnalyticsService {

    private record Data(Schedule schedule, List<ScheduleProductionLineSnapshot> lines,
                        List<ScheduleLineRun> runs, List<ScheduleOrderAllocation> orders,
                        List<ScheduleAssignment> assignments, List<ScheduleFinding> findings,
                        ScheduleMetricsDto metrics) {
    }

    private record ProjectKey(Long id, String name) {
    }

    private record MachineShiftKey(Long machineId, LocalDate date, Long shiftId) {
    }

    private record EmployeeRowKey(Long employeeId, Long lineId, Long projectId, Long machineId,
                                  LocalDate date, Long shiftId) {
    }

    private final ScheduleRepository schedules;
    private final ScheduleAssignmentRepository assignments;
    private final ScheduleFindingRepository findings;
    private final ScheduleLineRunRepository lineRuns;
    private final ScheduleOrderAllocationRepository orderAllocations;
    private final ScheduleProductionLineSnapshotRepository lineSnapshots;
    private final EmployeeContractRepository contracts;
    private final MachineRepository machines;
    private final ShiftTemplateRepository shiftTemplates;
    private final ProductionEventRepository productionEvents;
    private final ProductionModelClient productionModels;
    private final ScheduleService scheduleService;

    public ScheduleProductionAnalyticsService(ScheduleRepository schedules,
                                              ScheduleAssignmentRepository assignments,
                                              ScheduleFindingRepository findings,
                                              ScheduleLineRunRepository lineRuns,
                                              ScheduleOrderAllocationRepository orderAllocations,
                                              ScheduleProductionLineSnapshotRepository lineSnapshots,
                                              EmployeeContractRepository contracts,
                                              MachineRepository machines,
                                              ShiftTemplateRepository shiftTemplates,
                                              ProductionEventRepository productionEvents,
                                              ProductionModelClient productionModels,
                                              ScheduleService scheduleService) {
        this.schedules = schedules;
        this.assignments = assignments;
        this.findings = findings;
        this.lineRuns = lineRuns;
        this.orderAllocations = orderAllocations;
        this.lineSnapshots = lineSnapshots;
        this.contracts = contracts;
        this.machines = machines;
        this.shiftTemplates = shiftTemplates;
        this.productionEvents = productionEvents;
        this.productionModels = productionModels;
        this.scheduleService = scheduleService;
    }

    public ScheduleProductionGlobalDto global(String tenant, Long scheduleId) {
        Data data = load(tenant, scheduleId);
        List<ScheduleProductionMachineSlotDto> machineSlots = machineSlots(tenant, data);
        List<ScheduleProductionProjectDto> projects = projectMetrics(tenant, data);
        List<ScheduleProductionRunDto> runs = runDtos(data);
        long planned = projects.stream().mapToLong(ScheduleProductionProjectDto::plannedQuantity).sum();
        long target = projects.stream().mapToLong(ScheduleProductionProjectDto::targetQuantity).sum();
        long lateOrders = data.metrics().productionOrders().stream()
                .filter(ScheduleProductionOrderMetricDto::late).count();
        long orderCount = data.metrics().productionOrders().size();
        return new ScheduleProductionGlobalDto(planned, target,
                percent(planned, target), lateOrders, orderCount, machineUtilization(machineSlots),
                data.metrics().estimatedCost(), projects, runs);
    }

    public List<ScheduleProductionMachineSlotDto> machines(String tenant, Long scheduleId) {
        return machineSlots(tenant, load(tenant, scheduleId));
    }

    public List<ScheduleProductionEmployeeDto> employees(String tenant, Long scheduleId) {
        Data data = load(tenant, scheduleId);
        Map<String, ScheduleLineRun> runsByTask = data.runs().stream()
                .filter(run -> run.getSourceTaskId() != null)
                .collect(Collectors.toMap(ScheduleLineRun::getSourceTaskId, run -> run, (left, right) -> left));
        List<EmployeeContract> employeeContracts = contracts.findByTenantIgnoreCase(tenant);
        Map<Long, ProjectKey> projectsById = projectNames(data);
        List<ScheduleAssignment> ordered = data.assignments().stream()
                .sorted(Comparator.comparing((ScheduleAssignment value) ->
                                value.getEmployee() == null ? null : value.getEmployee().getId(),
                                Comparator.nullsLast(Long::compareTo))
                        .thenComparing(ScheduleAssignment::getStartAt,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        Map<String, Double> remainingRegularMinutes = new HashMap<>();
        Map<EmployeeRowKey, ScheduleProductionEmployeeDto> rows = new LinkedHashMap<>();
        for (ScheduleAssignment assignment : ordered) {
            if (assignment.getEmployee() == null || assignment.getWorkDate() == null
                    || assignment.getShiftTemplate() == null) {
                continue;
            }
            int minutes = paidMinutes(assignment);
            EmployeeContract contract = activeContract(employeeContracts, assignment.getEmployee().getId(),
                    assignment.getWorkDate());
            String weekKey = assignment.getEmployee().getId() + ":"
                    + assignment.getWorkDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            double overtimeMinutes = 0;
            if (isCompleteWeek(data.schedule(), assignment.getWorkDate(), contract)) {
                double remaining = remainingRegularMinutes.computeIfAbsent(weekKey, ignored ->
                        contract == null || contract.getMinimumHoursPerWeek() == null ? 0
                                : contract.getMinimumHoursPerWeek().doubleValue() * 60);
                double regularMinutes = Math.min(minutes, remaining);
                overtimeMinutes = minutes - regularMinutes;
                remainingRegularMinutes.put(weekKey, remaining - regularMinutes);
            }
            ScheduleLineRun run = runsByTask.get(assignment.getSourceTaskId());
            Long projectId = run == null ? null : run.getProjectId();
            Long lineId = run == null ? null : run.getLineId();
            ProjectKey project = projectsById.get(projectId);
            Long machineId = assignment.getMachine() == null ? null : assignment.getMachine().getId();
            EmployeeRowKey key = new EmployeeRowKey(assignment.getEmployee().getId(), lineId, projectId,
                    machineId, assignment.getWorkDate(), assignment.getShiftTemplate().getId());
            double rate = contract == null || contract.getHourlyRate() == null
                    ? 0 : contract.getHourlyRate().doubleValue();
            double hours = minutes / 60.0;
            ScheduleProductionEmployeeDto current = rows.get(key);
            rows.put(key, new ScheduleProductionEmployeeDto(assignment.getEmployee().getId(),
                    assignment.getEmployee().getCode(), employeeName(assignment),
                    lineId, run == null ? null : run.getLineName(), projectId,
                    project == null ? null : project.name(), machineId,
                    assignment.getMachine() == null ? null : assignment.getMachine().getName(),
                    assignment.getWorkDate(), assignment.getShiftTemplate().getId(),
                    assignment.getShiftTemplate().getName(),
                    (current == null ? 0 : current.assignmentCount()) + 1,
                    (current == null ? 0 : current.plannedHours()) + hours,
                    (current == null ? 0 : current.overtimeHours()) + overtimeMinutes / 60.0,
                    (current == null ? 0 : current.estimatedCost()) + rate * hours));
        }
        return rows.values().stream().sorted(Comparator.comparing(ScheduleProductionEmployeeDto::workDate)
                .thenComparing(ScheduleProductionEmployeeDto::employeeName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(ScheduleProductionEmployeeDto::shiftName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))).toList();
    }

    public ScheduleDependencyGraphDto dependencyGraph(String tenant, Long scheduleId) {
        Data data = load(tenant, scheduleId);
        ApsProductionModel model = productionModels.snapshot(data.schedule().getSite().getId());
        return graph(data, model);
    }

    public ScheduleProductionDashboardDto dashboard(String tenant, Long scheduleId) {
        Data data = load(tenant, scheduleId);
        ApsProductionModel model = productionModels.snapshot(data.schedule().getSite().getId());
        List<ScheduleFindingDto> alerts = data.findings().stream()
                .filter(finding -> finding.getSeverity() == ScheduleFindingSeverity.BLOCKING
                        || finding.getSeverity() == ScheduleFindingSeverity.WARNING)
                .sorted(Comparator.comparingInt((ScheduleFinding finding) ->
                                finding.getSeverity() == ScheduleFindingSeverity.BLOCKING ? 0 : 1)
                        .thenComparing(ScheduleFinding::getCode, Comparator.nullsLast(String::compareTo)))
                .map(finding -> new ScheduleFindingDto(finding.getCode(), finding.getSeverity(),
                        finding.getMessage(), finding.getObjectType(), finding.getObjectId(), null))
                .toList();
        List<ScheduleSetupChecklistDto> checklist = List.of(
                new ScheduleSetupChecklistDto("projects", "aps/projects",
                        model.getProjects() != null && !model.getProjects().isEmpty()),
                new ScheduleSetupChecklistDto("lines", "aps/production-lines",
                        model.getLines() != null && !model.getLines().isEmpty()),
                new ScheduleSetupChecklistDto("dependencies", "aps/production-lines",
                        model.getLines() != null && model.getLines().stream()
                                .allMatch(line -> line.getDependencies() != null)),
                new ScheduleSetupChecklistDto("orders", "aps/production-orders",
                        model.getOrders() != null && !model.getOrders().isEmpty()),
                new ScheduleSetupChecklistDto("materials", "aps/materials",
                        model.getMaterials() != null && !model.getMaterials().isEmpty()));
        return new ScheduleProductionDashboardDto(global(tenant, scheduleId), alerts, checklist);
    }

    private Data load(String tenant, Long scheduleId) {
        Schedule schedule = schedules.findByTenantIgnoreCaseAndId(tenant, scheduleId)
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
        if (!Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            throw new BadRequestException("Production analytics require a production schedule.");
        }
        List<ScheduleProductionLineSnapshot> savedLines =
                lineSnapshots.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        List<ScheduleLineRun> savedRuns = lineRuns.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        List<ScheduleOrderAllocation> savedOrders =
                orderAllocations.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        List<ScheduleAssignment> savedAssignments =
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        List<ScheduleFinding> savedFindings = findings.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        return new Data(schedule, savedLines, savedRuns, savedOrders, savedAssignments, savedFindings,
                scheduleService.metrics(tenant, scheduleId));
    }

    private List<ScheduleProductionProjectDto> projectMetrics(String tenant, Data data) {
        Map<Long, ProjectAccumulator> projects = new LinkedHashMap<>();
        Map<Long, ProjectKey> projectNames = projectNames(data);
        data.lines().forEach(line -> accumulator(projects, line.getProjectId(), line.getProjectName()));
        data.metrics().productionLines().forEach(lineMetric -> {
            ScheduleProductionLineSnapshot line = data.lines().stream()
                    .filter(value -> Objects.equals(value.getLineId(), lineMetric.lineId()))
                    .findFirst().orElse(null);
            if (line != null) {
                ProjectAccumulator project = accumulator(projects, line.getProjectId(), line.getProjectName());
                project.planned += number(lineMetric.plannedQuantity());
                project.target += number(lineMetric.targetQuantity());
            }
        });
        Map<Long, ScheduleOrderAllocation> allocationByOrder = data.orders().stream()
                .collect(Collectors.toMap(ScheduleOrderAllocation::getOrderId, value -> value,
                        (left, right) -> left));
        for (ScheduleOrderAllocation order : data.orders()) {
            ProjectAccumulator project = accumulator(projects, order.getProjectId(), order.getProjectName());
            project.orderTarget += number(order.getRequestedQuantity());
            int rank = priorityRank(order.getPriority());
            if (rank < project.priorityRank) {
                project.priorityRank = rank;
                project.priority = order.getPriority();
            }
        }
        for (ScheduleProductionOrderMetricDto orderMetric : data.metrics().productionOrders()) {
            ScheduleOrderAllocation allocation = allocationByOrder.get(orderMetric.orderId());
            if (allocation != null && orderMetric.late()) {
                accumulator(projects, allocation.getProjectId(), allocation.getProjectName()).lateOrders++;
            }
        }
        Map<String, ScheduleLineRun> runsByTask = data.runs().stream()
                .filter(run -> run.getSourceTaskId() != null)
                .collect(Collectors.toMap(ScheduleLineRun::getSourceTaskId, run -> run, (left, right) -> left));
        List<EmployeeContract> employeeContracts = contracts.findByTenantIgnoreCase(tenant);
        for (ScheduleAssignment assignment : data.assignments()) {
            ScheduleLineRun run = runsByTask.get(assignment.getSourceTaskId());
            if (run == null || run.getProjectId() == null || assignment.getEmployee() == null
                    || assignment.getWorkDate() == null) {
                continue;
            }
            EmployeeContract contract = activeContract(employeeContracts, assignment.getEmployee().getId(),
                    assignment.getWorkDate());
            if (contract != null && contract.getHourlyRate() != null) {
                accumulator(projects, run.getProjectId(),
                        projectNames.get(run.getProjectId()) == null ? null : projectNames.get(run.getProjectId()).name())
                        .cost += contract.getHourlyRate().doubleValue() * paidMinutes(assignment) / 60.0;
            }
        }
        return projects.values().stream().map(ProjectAccumulator::toDto)
                .sorted(Comparator.comparingInt((ScheduleProductionProjectDto value) ->
                                priorityRank(value.priority()))
                        .thenComparing(ScheduleProductionProjectDto::projectName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))).toList();
    }

    private List<ScheduleProductionRunDto> runDtos(Data data) {
        Map<Long, ProjectKey> projects = projectNames(data);
        Map<String, List<ScheduleAssignment>> assignmentsByTask = data.assignments().stream()
                .filter(value -> value.getSourceTaskId() != null)
                .collect(Collectors.groupingBy(ScheduleAssignment::getSourceTaskId));
        Set<Long> blockedLines = data.findings().stream()
                .filter(value -> value.getObjectType() != null && value.getObjectType().equals("ProductionLine"))
                .filter(value -> value.getCode() != null && (value.getCode().contains("BLOCKED")
                        || value.getCode().contains("DEPENDENCY") || value.getCode().contains("UNDERSTAFFED")))
                .map(value -> parseId(value.getObjectId())).filter(Objects::nonNull).collect(Collectors.toSet());
        return data.runs().stream().sorted(Comparator.comparing(ScheduleLineRun::getWorkDate)
                        .thenComparing(value -> value.getShiftTemplate().getStartTime())
                        .thenComparing(ScheduleLineRun::getLineCode, Comparator.nullsLast(String::compareTo)))
                .map(run -> {
                    ProjectKey project = projects.get(run.getProjectId());
                    List<ScheduleAssignment> runAssignments = assignmentsByTask.getOrDefault(
                            run.getSourceTaskId(), List.of());
                    List<Long> machineIds = runAssignments.stream().map(ScheduleAssignment::getMachine)
                            .filter(Objects::nonNull).map(Machine::getId).filter(Objects::nonNull).distinct().sorted().toList();
                    List<String> machineNames = runAssignments.stream().map(ScheduleAssignment::getMachine)
                            .filter(Objects::nonNull).map(Machine::getName).filter(Objects::nonNull).distinct().sorted().toList();
                    List<String> teamNames = runAssignments.stream().map(ScheduleAssignment::getTeam)
                            .filter(Objects::nonNull).map(value -> value.getName())
                            .filter(Objects::nonNull).distinct().sorted().toList();
                    return new ScheduleProductionRunDto(run.getLineId(), run.getLineCode(), run.getLineName(),
                            run.getProjectId(), project == null ? null : project.name(), run.getWorkDate(),
                            run.getShiftTemplate().getId(), run.getShiftTemplate().getName(),
                            run.getPlannedQuantity(), machineIds, machineNames, teamNames,
                            blockedLines.contains(run.getLineId()));
                }).toList();
    }

    private List<ScheduleProductionMachineSlotDto> machineSlots(String tenant, Data data) {
        List<Machine> siteMachines = machines.findByTenantIgnoreCase(tenant).stream()
                .filter(machine -> Boolean.TRUE.equals(machine.getActive()) && machine.getSite() != null
                        && Objects.equals(machine.getSite().getId(), data.schedule().getSite().getId()))
                .sorted(Comparator.comparing(Machine::getName, Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
        Map<Long, ShiftTemplate> shiftsById = shiftTemplates.findByTenantIgnoreCase(tenant).stream()
                .filter(shift -> Boolean.TRUE.equals(shift.getActive()) && shift.getSite() != null
                        && Objects.equals(shift.getSite().getId(), data.schedule().getSite().getId()))
                .collect(Collectors.toMap(ShiftTemplate::getId, shift -> shift, (left, right) -> left));
        data.runs().stream().map(ScheduleLineRun::getShiftTemplate).filter(Objects::nonNull)
                .forEach(shift -> shiftsById.putIfAbsent(shift.getId(), shift));
        data.assignments().stream().map(ScheduleAssignment::getShiftTemplate).filter(Objects::nonNull)
                .forEach(shift -> shiftsById.putIfAbsent(shift.getId(), shift));
        if (shiftsById.isEmpty() || siteMachines.isEmpty()) {
            return List.of();
        }
        Map<String, ScheduleLineRun> runsByTask = data.runs().stream()
                .filter(run -> run.getSourceTaskId() != null)
                .collect(Collectors.toMap(ScheduleLineRun::getSourceTaskId, run -> run, (left, right) -> left));
        Map<MachineShiftKey, Set<String>> tasksByMachineShift = new HashMap<>();
        data.assignments().stream().filter(value -> value.getMachine() != null && value.getShiftTemplate() != null
                        && runsByTask.containsKey(value.getSourceTaskId()))
                .forEach(value -> tasksByMachineShift.computeIfAbsent(
                        new MachineShiftKey(value.getMachine().getId(), value.getWorkDate(),
                                value.getShiftTemplate().getId()), ignored -> new HashSet<>())
                        .add(value.getSourceTaskId()));
        List<ProductionEvent> unavailability = productionEvents
                .findByTenantIgnoreCaseAndScheduleIdOrderByOccurredAtDesc(tenant, data.schedule().getId()).stream()
                .filter(event -> event.getMachineId() != null && event.getStartsAt() != null
                        && event.getEndsAt() != null && (event.getType() == ProductionEventType.MACHINE_BREAKDOWN
                        || event.getType() == ProductionEventType.UNEXPECTED_MAINTENANCE))
                .toList();
        List<ScheduleProductionMachineSlotDto> rows = new ArrayList<>();
        double usedCapacity = 0;
        double availableCapacity = 0;
        boolean hasRuns = !data.runs().isEmpty() || !data.assignments().isEmpty();
        if (!hasRuns) {
            return List.of();
        }
        for (LocalDate date = data.schedule().getStartDate();
             !date.isAfter(data.schedule().getEndDate()); date = date.plusDays(1)) {
            LocalDate slotDate = date;
            for (ShiftTemplate shift : shiftsById.values()) {
                for (Machine machine : siteMachines) {
                    MachineShiftKey key = new MachineShiftKey(machine.getId(), slotDate, shift.getId());
                    Set<String> taskIds = tasksByMachineShift.getOrDefault(key, Set.of());
                    List<ScheduleLineRun> slotRuns = taskIds.stream().map(runsByTask::get)
                            .filter(Objects::nonNull).toList();
                    List<ProductionEvent> events = unavailability.stream()
                            .filter(event -> Objects.equals(event.getMachineId(), machine.getId()))
                            .filter(event -> overlaps(event, slotDate, shift)).toList();
                    String status = events.stream().anyMatch(value ->
                            value.getType() == ProductionEventType.MACHINE_BREAKDOWN) ? "BREAKDOWN"
                            : events.isEmpty() ? (slotRuns.isEmpty() ? "AVAILABLE" : "IN_USE") : "MAINTENANCE";
                    int capacity = Math.max(1, Objects.requireNonNullElse(machine.getCapacity(), 1));
                    int used = Math.min(capacity, slotRuns.size());
                    if (!"BREAKDOWN".equals(status) && !"MAINTENANCE".equals(status)) {
                        availableCapacity += capacity;
                        usedCapacity += used;
                    }
                    Set<Long> projectIds = slotRuns.stream().map(ScheduleLineRun::getProjectId)
                            .filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
                    Set<String> projectNames = data.lines().stream()
                            .filter(value -> projectIds.contains(value.getProjectId()))
                            .map(ScheduleProductionLineSnapshot::getProjectName).filter(Objects::nonNull)
                            .collect(Collectors.toCollection(LinkedHashSet::new));
                    Set<Long> lineIds = slotRuns.stream().map(ScheduleLineRun::getLineId).filter(Objects::nonNull)
                            .collect(Collectors.toCollection(LinkedHashSet::new));
                    Set<String> lineNames = slotRuns.stream().map(ScheduleLineRun::getLineName)
                            .filter(Objects::nonNull).collect(Collectors.toCollection(LinkedHashSet::new));
                    rows.add(new ScheduleProductionMachineSlotDto(machine.getId(), machine.getCode(), machine.getName(),
                            slotDate, shift.getId(), shift.getName(), status, List.copyOf(projectIds),
                            List.copyOf(projectNames), List.copyOf(lineIds), List.copyOf(lineNames), used,
                            capacity, capacity == 0 ? 0 : used * 100.0 / capacity));
                }
            }
        }
        rows.sort(Comparator.comparing(ScheduleProductionMachineSlotDto::workDate)
                .thenComparing(ScheduleProductionMachineSlotDto::shiftName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(ScheduleProductionMachineSlotDto::machineName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)));
        return rows;
    }

    private ScheduleDependencyGraphDto graph(Data data, ApsProductionModel model) {
        List<ApsProductionLine> lines = model.getLines() == null ? List.of() : model.getLines();
        Set<Long> scheduledLines = data.runs().stream().map(ScheduleLineRun::getLineId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> blockedLines = data.findings().stream()
                .filter(value -> "ProductionLine".equals(value.getObjectType())
                        && value.getCode() != null && value.getCode().contains("DEPENDENCY"))
                .map(value -> parseId(value.getObjectId())).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Integer> depths = graphDepths(lines);
        List<ScheduleDependencyGraphDto.Node> nodes = lines.stream()
                .map(line -> {
                    ApsProject project = line.getProject();
                    return new ScheduleDependencyGraphDto.Node(line.getId(), line.getCode(), line.getName(),
                            project == null ? null : project.getId(), project == null ? null : project.getName(),
                            project == null ? null : project.getColor(), depths.getOrDefault(line.getId(), 0),
                            scheduledLines.contains(line.getId()), blockedLines.contains(line.getId()));
                })
                .sorted(Comparator.comparingInt((ScheduleDependencyGraphDto.Node node) -> node.depth())
                        .thenComparing(ScheduleDependencyGraphDto.Node::lineCode,
                                Comparator.nullsLast(String::compareTo))).toList();
        List<ScheduleDependencyGraphDto.Edge> edges = new ArrayList<>();
        for (ApsProductionLine downstream : lines) {
            if (downstream.getDependencies() == null) {
                continue;
            }
            for (ApsLineDependency dependency : downstream.getDependencies()) {
                if (dependency == null || dependency.getUpstreamLineId() == null) {
                    continue;
                }
                boolean violated = blockedLines.contains(downstream.getId())
                        || (dependency.getType() == eu.isygoit.remote.aps.ApsLineDependencyType.CONDITIONAL
                        && !Boolean.TRUE.equals(dependency.getConditionSatisfied()));
                edges.add(new ScheduleDependencyGraphDto.Edge(dependency.getUpstreamLineId(), downstream.getId(),
                        dependency.getType() == null ? "UNKNOWN" : dependency.getType().name(),
                        dependencyLabel(dependency), violated));
            }
        }
        return new ScheduleDependencyGraphDto(nodes, edges);
    }

    private Map<Long, Integer> graphDepths(List<ApsProductionLine> lines) {
        Map<Long, Integer> depths = new HashMap<>();
        Map<Long, Integer> indegrees = new HashMap<>();
        Map<Long, List<Long>> children = new HashMap<>();
        Set<Long> lineIds = lines.stream().map(ApsProductionLine::getId).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        lines.forEach(line -> {
            if (line.getId() != null) {
                indegrees.putIfAbsent(line.getId(), 0);
                depths.putIfAbsent(line.getId(), 0);
            }
            if (line.getDependencies() == null || line.getId() == null) {
                return;
            }
            line.getDependencies().stream().filter(Objects::nonNull)
                    .map(ApsLineDependency::getUpstreamLineId).filter(lineIds::contains).forEach(upstream -> {
                        children.computeIfAbsent(upstream, ignored -> new ArrayList<>()).add(line.getId());
                        indegrees.merge(line.getId(), 1, Integer::sum);
                    });
        });
        Queue<Long> ready = new ArrayDeque<>();
        indegrees.forEach((id, degree) -> {
            if (degree == 0) {
                ready.add(id);
            }
        });
        while (!ready.isEmpty()) {
            Long parent = ready.remove();
            for (Long child : children.getOrDefault(parent, List.of())) {
                depths.put(child, Math.max(depths.getOrDefault(child, 0), depths.getOrDefault(parent, 0) + 1));
                int remaining = indegrees.merge(child, -1, Integer::sum);
                if (remaining == 0) {
                    ready.add(child);
                }
            }
        }
        return depths;
    }

    private Map<Long, ProjectKey> projectNames(Data data) {
        Map<Long, ProjectKey> names = new HashMap<>();
        data.lines().stream().filter(value -> value.getProjectId() != null)
                .forEach(value -> names.putIfAbsent(value.getProjectId(),
                        new ProjectKey(value.getProjectId(), value.getProjectName())));
        data.orders().stream().filter(value -> value.getProjectId() != null)
                .forEach(value -> names.putIfAbsent(value.getProjectId(),
                        new ProjectKey(value.getProjectId(), value.getProjectName())));
        return names;
    }

    private ProjectAccumulator accumulator(Map<Long, ProjectAccumulator> projects, Long id, String name) {
        Long key = id == null ? Long.MIN_VALUE : id;
        ProjectAccumulator project = projects.computeIfAbsent(key,
                ignored -> new ProjectAccumulator(id, name));
        if ((project.name == null || project.name.isBlank()) && name != null) {
            project.name = name;
        }
        return project;
    }

    private static double machineUtilization(List<ScheduleProductionMachineSlotDto> slots) {
        double available = slots.stream().filter(value -> !"BREAKDOWN".equals(value.status())
                        && !"MAINTENANCE".equals(value.status()))
                .mapToDouble(ScheduleProductionMachineSlotDto::capacity).sum();
        double used = slots.stream().filter(value -> !"BREAKDOWN".equals(value.status())
                        && !"MAINTENANCE".equals(value.status()))
                .mapToDouble(ScheduleProductionMachineSlotDto::usedCapacity).sum();
        return available == 0 ? 0 : Math.min(100, used * 100.0 / available);
    }

    private static boolean overlaps(ProductionEvent event, LocalDate date, ShiftTemplate shift) {
        LocalDateTime shiftStart = date.atTime(shift.getStartTime());
        LocalDateTime shiftEnd = date.atTime(shift.getEndTime());
        if (!shift.getEndTime().isAfter(shift.getStartTime())) {
            shiftEnd = shiftEnd.plusDays(1);
        }
        return event.getStartsAt().isBefore(shiftEnd) && event.getEndsAt().isAfter(shiftStart);
    }

    private static int paidMinutes(ScheduleAssignment assignment) {
        return Math.max(0, Math.toIntExact(java.time.temporal.ChronoUnit.MINUTES.between(
                assignment.getStartAt(), assignment.getEndAt()))
                - Objects.requireNonNullElse(assignment.getShiftTemplate().getPauseMinutes(), 0));
    }

    private static String employeeName(ScheduleAssignment assignment) {
        return (Objects.toString(assignment.getEmployee().getFirstName(), "") + " "
                + Objects.toString(assignment.getEmployee().getLastName(), "")).trim();
    }

    private static EmployeeContract activeContract(List<EmployeeContract> contracts, Long employeeId,
                                                   LocalDate date) {
        return contracts.stream().filter(contract -> contract.getEmployee() != null
                        && Objects.equals(contract.getEmployee().getId(), employeeId)
                        && Boolean.TRUE.equals(contract.getActive())
                        && (contract.getStartDate() == null || !date.isBefore(contract.getStartDate()))
                        && (contract.getEndDate() == null || !date.isAfter(contract.getEndDate())))
                .findFirst().orElse(null);
    }

    private static boolean isCompleteWeek(Schedule schedule, LocalDate date, EmployeeContract contract) {
        LocalDate monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return !monday.isBefore(schedule.getStartDate()) && !monday.plusDays(6).isAfter(schedule.getEndDate())
                && contract != null && contract.getMinimumHoursPerWeek() != null
                && (contract.getStartDate() == null || !contract.getStartDate().isAfter(monday))
                && (contract.getEndDate() == null || !contract.getEndDate().isBefore(monday.plusDays(6)));
    }

    private static String dependencyLabel(ApsLineDependency dependency) {
        if (dependency.getConditionLabel() != null && !dependency.getConditionLabel().isBlank()) {
            return dependency.getConditionLabel();
        }
        if (dependency.getShiftOffset() != null) {
            return String.valueOf(dependency.getShiftOffset());
        }
        return dependency.getQuantityThreshold() == null ? "" : String.valueOf(dependency.getQuantityThreshold());
    }

    private static Long parseId(String value) {
        try {
            return value == null ? null : Long.valueOf(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private static long number(Long value) {
        return value == null ? 0 : value;
    }

    private static double percent(long amount, long total) {
        return total <= 0 ? 0 : Math.min(100, amount * 100.0 / total);
    }

    private static int priorityRank(String priority) {
        if (priority == null) {
            return Integer.MAX_VALUE;
        }
        return switch (priority) {
            case "CRITICAL" -> 0;
            case "HIGH" -> 1;
            case "NORMAL" -> 2;
            case "LOW" -> 3;
            default -> Integer.MAX_VALUE;
        };
    }

    private static final class ProjectAccumulator {
        private final Long id;
        private String name;
        private String priority;
        private int priorityRank = Integer.MAX_VALUE;
        private long planned;
        private long target;
        private long orderTarget;
        private long lateOrders;
        private double cost;

        private ProjectAccumulator(Long id, String name) {
            this.id = id;
            this.name = name;
        }

        private ScheduleProductionProjectDto toDto() {
            long progressTarget = target > 0 ? target : orderTarget;
            return new ScheduleProductionProjectDto(id, name, priority, planned, progressTarget,
                    percent(planned, progressTarget), lateOrders, cost);
        }
    }
}
