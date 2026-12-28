package eu.isygoit.service.impl;

import eu.isygoit.dto.data.*;
import eu.isygoit.enums.ProductionEventType;
import eu.isygoit.enums.ScheduleFindingSeverity;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.EmployeeContract;
import eu.isygoit.model.Machine;
import eu.isygoit.model.MachineUnavailability;
import eu.isygoit.model.ProductionEvent;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleAssignment;
import eu.isygoit.model.ScheduleFinding;
import eu.isygoit.model.ScheduleLineRun;
import eu.isygoit.model.ScheduleOrderAllocation;
import eu.isygoit.model.ScheduleProductionLineSnapshot;
import eu.isygoit.model.ShiftTemplate;
import eu.isygoit.repository.EmployeeContractRepository;
import eu.isygoit.repository.MachineRepository;
import eu.isygoit.repository.MachineUnavailabilityRepository;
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
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.math.BigDecimal;
import java.math.RoundingMode;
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
import eu.isygoit.enums.LineMaterialDirection;
import eu.isygoit.enums.MaterialDeliveryStatus;
import eu.isygoit.enums.TargetPeriod;
import eu.isygoit.enums.LineDependencyType;

@Service
@Transactional(readOnly = true)
public class ScheduleProductionAnalyticsService {

    private eu.isygoit.config.WorkforcePlanningProperties planning = new eu.isygoit.config.WorkforcePlanningProperties();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setPlanningProperties(eu.isygoit.config.WorkforcePlanningProperties planning) {
        this.planning = planning;
    }

    private static final String CAUSE_MACHINE_UNAVAILABLE = "MACHINE_UNAVAILABLE";
    private static final String CAUSE_MACHINE_CAPACITY_FULL = "MACHINE_CAPACITY_FULL";
    private static final String AUXILIARY_CATEGORY = "AUXILIARY";
    private static final Set<String> DERIVED_FINDING_CODES = Set.of(
            "STOCK_AT_MIN", "MACHINE_BOTTLENECK", "RUN_REASSIGNED_AFTER_UNAVAILABILITY",
            "RUN_WAITING_MATERIAL", "EMPLOYEE_TRANSFERRED");

    private record Data(Schedule schedule, List<ScheduleProductionLineSnapshot> lines,
                        List<ScheduleLineRun> runs, List<ScheduleOrderAllocation> orders,
                        List<ScheduleAssignment> assignments, List<ScheduleFinding> findings,
                        ScheduleMetricsDto metrics) {
    }

    private record ProjectKey(Long id, String name) {
    }

    private record MachineShiftKey(Long machineId, LocalDate date, Long shiftId) {
    }

    private record RunSlotKey(Long lineId, LocalDate date, Long shiftId) {
    }

    private record MachineWeekKey(Long machineId, LocalDate weekStart) {
    }

    private record EmployeeRowKey(Long employeeId, Long lineId, Long projectId, Long machineId,
                                  LocalDate date, Long shiftId) {
    }

    private record StockMovement(Instant at, long quantity, String kind) {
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
    private MachineUnavailabilityRepository machineUnavailabilities;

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

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setMachineUnavailabilities(MachineUnavailabilityRepository machineUnavailabilities) {
        this.machineUnavailabilities = machineUnavailabilities;
    }

    public ScheduleProductionGlobalDto global(String tenant, Long scheduleId) {
        Data data = load(tenant, scheduleId);
        ProductionModelDto model = productionModels.snapshot(data.schedule().getSite().getId());
        List<ScheduleProductionMachineSlotDto> machineSlots = machineSlots(tenant, data);
        List<ScheduleProductionProjectDto> projects = projectMetrics(tenant, data, model);
        List<ScheduleProductionRunDto> runs = runDtos(data);
        long planned = projects.stream().mapToLong(ScheduleProductionProjectDto::plannedQuantity).sum();
        long target = projects.stream().mapToLong(ScheduleProductionProjectDto::targetQuantity).sum();
        long lateOrders = data.metrics().productionOrders().stream()
                .filter(ScheduleProductionOrderMetricDto::late).count();
        long orderCount = data.metrics().productionOrders().size();
        double nonLaborProductionCosts = projects.stream().mapToDouble(project ->
                project.estimatedMachineCost() + project.estimatedSetupCost() + project.estimatedMaterialCost()).sum();
        return new ScheduleProductionGlobalDto(planned, target,
                percent(planned, target), lateOrders, orderCount, machineUtilization(machineSlots),
                data.metrics().estimatedCost() + nonLaborProductionCosts, projects, runs,
                productionLines(data, model), productionShifts(tenant, data));
    }

    private List<ScheduleProductionLineDto> productionLines(Data data, ProductionModelDto model) {
        Map<Long, ProductionLineDto> apsLines = model.getLines() == null ? Map.of()
                : model.getLines().stream().filter(Objects::nonNull).filter(value -> value.getId() != null)
                .collect(Collectors.toMap(ProductionLineDto::getId, value -> value, (left, right) -> left));
        return data.lines().stream()
                .sorted(Comparator.comparing(ScheduleProductionLineSnapshot::getLineName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .map(snapshot -> {
                    ProductionLineDto line = apsLines.get(snapshot.getLineId());
                    List<Long> machineIds = line == null || line.getNeedMachines() == null ? List.of()
                            : line.getNeedMachines().stream().filter(Objects::nonNull)
                            .map(LineNeedMachineDto::getMachineId).filter(Objects::nonNull).distinct().sorted().toList();
                    List<Long> allowedShifts = line == null || line.getAllowedShifts() == null ? List.of()
                            : line.getAllowedShifts().stream().filter(Objects::nonNull)
                            .map(value -> value.getShiftTemplateId()).filter(Objects::nonNull).distinct().sorted().toList();
                    return new ScheduleProductionLineDto(snapshot.getLineId(), snapshot.getLineCode(),
                            snapshot.getLineName(), snapshot.getProjectId(), snapshot.getProjectName(),
                            machineIds, allowedShifts);
                }).toList();
    }

    private List<ScheduleProductionShiftDto> productionShifts(String tenant, Data data) {
        Map<Long, ShiftTemplate> shifts = new TreeMap<>();
        shiftTemplates.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> Boolean.TRUE.equals(value.getActive()) && value.getSite() != null
                        && Objects.equals(value.getSite().getId(), data.schedule().getSite().getId()))
                .forEach(value -> shifts.put(value.getId(), value));
        data.runs().stream().map(ScheduleLineRun::getShiftTemplate).filter(Objects::nonNull)
                .filter(value -> value.getId() != null)
                .forEach(value -> shifts.putIfAbsent(value.getId(), value));
        // Chronological order of the day: this is the column order of the production Gantt.
        return shifts.values().stream()
                .sorted(Comparator.comparing(ShiftTemplate::getStartTime,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(value -> new ScheduleProductionShiftDto(value.getId(), value.getName()))
                .toList();
    }

    public List<ScheduleProductionMachineSlotDto> machines(String tenant, Long scheduleId) {
        return machineSlots(tenant, load(tenant, scheduleId));
    }

    public List<ScheduleMachineCapacityWeekDto> machineCapacityWeeks(String tenant, Long scheduleId) {
        Data data = load(tenant, scheduleId);
        Map<MachineWeekKey, int[]> totals = new LinkedHashMap<>();
        Map<MachineWeekKey, ScheduleProductionMachineSlotDto> labels = new HashMap<>();
        machineSlots(tenant, data).stream()
                .filter(slot -> !"BREAKDOWN".equals(slot.status()) && !"MAINTENANCE".equals(slot.status()))
                .forEach(slot -> {
                    LocalDate weekStart = slot.workDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
                    MachineWeekKey key = new MachineWeekKey(slot.machineId(), weekStart);
                    int[] total = totals.computeIfAbsent(key, ignored -> new int[2]);
                    total[0] += slot.usedCapacity();
                    total[1] += slot.capacity();
                    labels.putIfAbsent(key, slot);
                });
        Map<LocalDate, Double> maximumUtilizationByWeek = new HashMap<>();
        totals.forEach((key, total) -> maximumUtilizationByWeek.merge(key.weekStart(),
                total[1] == 0 ? 0 : total[0] * 100.0 / total[1], Math::max));
        return totals.entrySet().stream()
                .map(entry -> {
                    int load = entry.getValue()[0];
                    int capacity = entry.getValue()[1];
                    double utilization = capacity == 0 ? 0 : load * 100.0 / capacity;
                    ScheduleProductionMachineSlotDto label = labels.get(entry.getKey());
                    return new ScheduleMachineCapacityWeekDto(entry.getKey().machineId(), label.machineCode(),
                            label.machineName(), entry.getKey().weekStart(), load, capacity, utilization,
                            Double.compare(utilization, maximumUtilizationByWeek.get(entry.getKey().weekStart())) == 0
                                    && utilization > 0);
                })
                .sorted(Comparator.comparing(ScheduleMachineCapacityWeekDto::weekStart)
                        .thenComparing(ScheduleMachineCapacityWeekDto::utilizationPercent,
                                Comparator.reverseOrder())
                        .thenComparing(ScheduleMachineCapacityWeekDto::machineName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    /**
     * Machines that block production slots because they are saturated, ranked by blocked output (G2-S1). Only the
     * machine-capacity cause is attributed here; other causes stay in the per-slot explanation (G1). Slots are looked
     * up through an index, so the cost is linear in (lines x shifts x days) instead of rescanning every machine slot.
     */
    public List<ScheduleBottleneckDto> bottlenecks(String tenant, Long scheduleId) {
        Data data = load(tenant, scheduleId);
        ProductionModelDto model = productionModels.snapshot(data.schedule().getSite().getId());
        List<ScheduleProductionMachineSlotDto> slots = machineSlots(tenant, data);
        Map<MachineShiftKey, ScheduleProductionMachineSlotDto> slotIndex = indexSlots(slots);
        Set<RunSlotKey> plannedSlots = data.runs().stream()
                .filter(run -> run.getShiftTemplate() != null)
                .map(run -> new RunSlotKey(run.getLineId(), run.getWorkDate(), run.getShiftTemplate().getId()))
                .collect(Collectors.toSet());
        Map<Long, int[]> blockedSlots = new HashMap<>();
        Map<Long, long[]> blockedQuantity = new HashMap<>();
        for (ProductionLineDto line : bottleneckCandidateLines(data, model)) {
            long eventDemand = productionEventDemand(tenant, data, line.getId());
            long output = guaranteedOutput(line);
            for (LocalDate date = data.schedule().getStartDate(); !date.isAfter(data.schedule().getEndDate());
                 date = date.plusDays(1)) {
                for (LineShiftDto allowed : line.getAllowedShifts()) {
                    if (allowed == null || allowed.getShiftTemplateId() == null
                            || plannedSlots.contains(new RunSlotKey(line.getId(), date, allowed.getShiftTemplateId()))
                            || !blockedBySaturation(tenant, data, model, line, slotIndex, eventDemand, date,
                            allowed.getShiftTemplateId())) {
                        continue;
                    }
                    for (Long machineId : saturatedCandidates(line, slotIndex, date, allowed.getShiftTemplateId())) {
                        blockedSlots.computeIfAbsent(machineId, ignored -> new int[1])[0]++;
                        blockedQuantity.computeIfAbsent(machineId, ignored -> new long[1])[0] += output;
                    }
                }
            }
        }
        return toBottlenecks(slots, blockedSlots, blockedQuantity);
    }

    private static Map<MachineShiftKey, ScheduleProductionMachineSlotDto> indexSlots(
            List<ScheduleProductionMachineSlotDto> slots) {
        return slots.stream().collect(Collectors.toMap(
                slot -> new MachineShiftKey(slot.machineId(), slot.workDate(), slot.shiftTemplateId()),
                slot -> slot, (left, right) -> left));
    }

    private List<ProductionLineDto> bottleneckCandidateLines(Data data, ProductionModelDto model) {
        Long siteId = data.schedule().getSite().getId();
        return (model.getLines() == null ? List.<ProductionLineDto>of() : model.getLines()).stream()
                .filter(line -> line != null && line.getId() != null && Boolean.TRUE.equals(line.getActive())
                        && Objects.equals(line.getSiteId(), siteId) && line.getAllowedShifts() != null
                        && line.getMachineNeeds() != null && line.getNeedMachines() != null)
                .toList();
    }

    /** Output a run is guaranteed to produce: rate per shift x yield. */
    private static long guaranteedOutput(ProductionLineDto line) {
        if (line.getRatePerShift() == null) {
            return 0;
        }
        int yieldPercent = line.getYieldPercent() == null ? 100 : line.getYieldPercent();
        return Math.round(line.getRatePerShift() * yieldPercent / 100.0);
    }

    /**
     * True when the empty slot is blocked by machine saturation only: a need has no free machine although they are
     * operational, no need lacks an operational machine, and the demand ceiling of the line is not reached.
     */
    private boolean blockedBySaturation(String tenant, Data data, ProductionModelDto model, ProductionLineDto line,
                                        Map<MachineShiftKey, ScheduleProductionMachineSlotDto> slotIndex,
                                        long eventDemand, LocalDate date, Long shiftId) {
        List<ScheduleLineSlotExplanationDto.Cause> causes = machineNeedCauses(line, slotIndex, date, shiftId);
        return causes.stream().anyMatch(cause -> CAUSE_MACHINE_CAPACITY_FULL.equals(cause.code()))
                && causes.stream().noneMatch(cause -> CAUSE_MACHINE_UNAVAILABLE.equals(cause.code()))
                && lineCapCause(tenant, data, model, line, eventDemand, date, shiftId).isEmpty();
    }

    /** Candidate machines of the line that are at full capacity on the slot. */
    private static Set<Long> saturatedCandidates(ProductionLineDto line,
                                                 Map<MachineShiftKey, ScheduleProductionMachineSlotDto> slotIndex,
                                                 LocalDate date, Long shiftId) {
        return line.getNeedMachines().stream()
                .filter(Objects::nonNull)
                .map(LineNeedMachineDto::getMachineId)
                .filter(Objects::nonNull)
                .filter(machineId -> {
                    ScheduleProductionMachineSlotDto slot = slotIndex.get(new MachineShiftKey(machineId, date, shiftId));
                    return slot != null && slot.usedCapacity() >= slot.capacity();
                })
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    private static List<ScheduleBottleneckDto> toBottlenecks(List<ScheduleProductionMachineSlotDto> slots,
                                                             Map<Long, int[]> blockedSlots,
                                                             Map<Long, long[]> blockedQuantity) {
        Map<Long, ScheduleProductionMachineSlotDto> labels = new HashMap<>();
        Map<Long, Double> peak = new HashMap<>();
        for (ScheduleProductionMachineSlotDto slot : slots) {
            labels.putIfAbsent(slot.machineId(), slot);
            peak.merge(slot.machineId(), slot.utilizationPercent(), Math::max);
        }
        return blockedSlots.entrySet().stream().map(entry -> {
                    ScheduleProductionMachineSlotDto label = labels.get(entry.getKey());
                    return new ScheduleBottleneckDto(entry.getKey(), label == null ? null : label.machineCode(),
                            label == null ? null : label.machineName(), entry.getValue()[0],
                            blockedQuantity.get(entry.getKey())[0], peak.getOrDefault(entry.getKey(), 0.0));
                })
                .sorted(Comparator.comparingLong(ScheduleBottleneckDto::blockedQuantity).reversed()
                        .thenComparing(Comparator.comparingInt(ScheduleBottleneckDto::blockedSlots).reversed()))
                .toList();
    }

    public ScheduleLineSlotExplanationDto explainLineSlot(String tenant, Long scheduleId, Long lineId,
                                                           LocalDate workDate, Long shiftTemplateId) {
        Data data = load(tenant, scheduleId);
        if (lineId == null || workDate == null || shiftTemplateId == null
                || workDate.isBefore(data.schedule().getStartDate())
                || workDate.isAfter(data.schedule().getEndDate())) {
            throw new BadRequestException("A valid line, date and shift within the schedule are required.");
        }
        if (data.runs().stream().anyMatch(run -> Objects.equals(run.getLineId(), lineId)
                && Objects.equals(run.getWorkDate(), workDate)
                && run.getShiftTemplate() != null
                && Objects.equals(run.getShiftTemplate().getId(), shiftTemplateId))) {
            throw new BadRequestException("The selected production slot already has a planned run.");
        }
        if (data.lines().stream().noneMatch(line -> Objects.equals(line.getLineId(), lineId))) {
            throw new ObjectNotFoundException("The production line is not part of this schedule.");
        }

        ProductionModelDto model = productionModels.snapshot(data.schedule().getSite().getId());
        if (data.schedule().getProductionDataVersion() != null
                && !Objects.equals(data.schedule().getProductionDataVersion(), model.getDataVersion())) {
            throw new BadRequestException("APS production data changed after this schedule was generated.");
        }
        ProductionLineDto line = model.getLines() == null ? null : model.getLines().stream()
                .filter(Objects::nonNull)
                .filter(value -> Objects.equals(value.getId(), lineId))
                .filter(value -> Objects.equals(value.getSiteId(), data.schedule().getSite().getId()))
                .findFirst().orElse(null);
        if (line == null) {
            throw new ObjectNotFoundException("The production line is no longer available in the APS snapshot.");
        }
        ShiftTemplate shift = data.runs().stream().map(ScheduleLineRun::getShiftTemplate)
                .filter(Objects::nonNull)
                .filter(value -> Objects.equals(value.getId(), shiftTemplateId))
                .findFirst().orElseGet(() -> shiftTemplates.findByTenantIgnoreCase(tenant).stream()
                        .filter(value -> Boolean.TRUE.equals(value.getActive()))
                        .filter(value -> value.getSite() != null
                                && Objects.equals(value.getSite().getId(), data.schedule().getSite().getId()))
                        .filter(value -> Objects.equals(value.getId(), shiftTemplateId))
                        .findFirst().orElse(null));
        if (shift == null) {
            throw new ObjectNotFoundException("The shift is not available for this schedule.");
        }

        List<ScheduleLineSlotExplanationDto.Cause> causes = new ArrayList<>();
        data.findings().stream()
                .filter(finding -> "ProductionLine".equals(finding.getObjectType()))
                .filter(finding -> slotFindingMatches(finding, lineId, workDate, shiftTemplateId))
                .filter(finding -> !"RUN_WAITING_MATERIAL".equals(finding.getCode()))
                .map(finding -> slotCause(finding, line))
                .forEach(causes::add);

        List<ScheduleProductionMachineSlotDto> slots = machineSlots(tenant, data);
        withAuxiliaryCodes(tenant, line, machineNeedCauses(line, slots, workDate, shiftTemplateId))
                .forEach(causes::add);
        dependencyCauses(line, data, workDate, shiftTemplateId).forEach(causes::add);
        lineCapCause(tenant, data, model, line, productionEventDemand(tenant, data, lineId),
                workDate, shiftTemplateId).ifPresent(causes::add);
        List<ScheduleProductionStockSeriesDto> stock = stockSeries(data, model, tenant);
        runWaitingMaterialFindings(data, model, stock, slots, tenant).stream()
                .filter(finding -> slotFindingMatches(finding, lineId, workDate, shiftTemplateId))
                .map(finding -> new ScheduleLineSlotExplanationDto.Cause(
                        "MATERIAL_SHORTAGE", finding.severity(), finding.message(), finding.objectType(),
                        finding.objectId(), Objects.toString(line.getName(), line.getCode()),
                        "@schedule.production.explanation.materialShortage.action"))
                .forEach(causes::add);

        causes.sort(Comparator.comparingInt(cause -> switch (cause.severity()) {
            case BLOCKING -> 0;
            case WARNING -> 1;
            case INFO -> 2;
        }));
        String summary;
        String verification;
        if (causes.isEmpty()) {
            // Replay of the independent checks (machines, dependencies, demand ceiling, material, recorded findings)
            // found no blocking constraint: the slot was feasible and left unused by the optimization.
            causes.add(new ScheduleLineSlotExplanationDto.Cause("POSSIBLE_NOT_SELECTED",
                    ScheduleFindingSeverity.INFO, "@schedule.production.explanation.possibleNotSelected.message",
                    "ProductionLine", lineId + ":" + workDate + ":" + shiftTemplateId,
                    Objects.toString(line.getName(), line.getCode()),
                    "@schedule.production.explanation.possibleNotSelected.action"));
            summary = "@schedule.production.explanation.possibleNotSelected";
            verification = "NOT_BLOCKED";
        } else {
            long blocking = causes.stream().filter(cause -> cause.severity() == ScheduleFindingSeverity.BLOCKING)
                    .count();
            summary = "@schedule.production.explanation.causesFound";
            verification = blocking == 1 ? "LIFT_MAKES_FEASIBLE"
                    : blocking == 0 ? "NON_BLOCKING_ONLY" : "MULTIPLE_BLOCKERS";
        }
        return new ScheduleLineSlotExplanationDto(lineId, Objects.toString(line.getName(), line.getCode()),
                workDate, shiftTemplateId, shift.getName(), summary, causes, verification);
    }

    private List<ScheduleLineSlotExplanationDto.Cause> machineNeedCauses(
            ProductionLineDto line, List<ScheduleProductionMachineSlotDto> slots,
            LocalDate workDate, Long shiftTemplateId) {
        return machineNeedCauses(line, indexSlots(slots), workDate, shiftTemplateId);
    }

    private List<ScheduleLineSlotExplanationDto.Cause> machineNeedCauses(
            ProductionLineDto line, Map<MachineShiftKey, ScheduleProductionMachineSlotDto> slotIndex,
            LocalDate workDate, Long shiftTemplateId) {
        if (line.getMachineNeeds() == null || line.getNeedMachines() == null) {
            return List.of();
        }
        List<ScheduleLineSlotExplanationDto.Cause> causes = new ArrayList<>();
        for (LineMachineNeedDto need : line.getMachineNeeds()) {
            if (need == null || need.getLabel() == null || need.getMachineCount() == null
                    || need.getMachineCount() < 1) {
                continue;
            }
            List<ScheduleProductionMachineSlotDto> candidateSlots = line.getNeedMachines().stream()
                    .filter(Objects::nonNull)
                    .filter(candidate -> Objects.equals(candidate.getNeedLabel(), need.getLabel()))
                    .map(LineNeedMachineDto::getMachineId).filter(Objects::nonNull).distinct()
                    .map(machineId -> slotIndex.get(new MachineShiftKey(machineId, workDate, shiftTemplateId)))
                    .filter(Objects::nonNull)
                    .filter(slot -> !"BREAKDOWN".equals(slot.status()) && !"MAINTENANCE".equals(slot.status()))
                    .toList();
            long available = candidateSlots.stream().filter(slot -> slot.usedCapacity() < slot.capacity()).count();
            if (candidateSlots.size() < need.getMachineCount()) {
                causes.add(machineNeedCause(CAUSE_MACHINE_UNAVAILABLE, need.getLabel(), line.getId()));
            } else if (available < need.getMachineCount()) {
                causes.add(machineNeedCause(CAUSE_MACHINE_CAPACITY_FULL, need.getLabel(), line.getId()));
            }
        }
        return causes;
    }

    /**
     * Shared tooling (G4-S1) is a Workforce machine of category AUXILIARY needed by several lines. When every candidate
     * of a blocked need is such a machine, the machine causes become {@code AUXILIARY_UNAVAILABLE} (the tooling is
     * down) or {@code AUXILIARY_IN_USE} (another line holds it on the same shift).
     */
    private List<ScheduleLineSlotExplanationDto.Cause> withAuxiliaryCodes(
            String tenant, ProductionLineDto line, List<ScheduleLineSlotExplanationDto.Cause> causes) {
        if (causes.isEmpty() || line.getNeedMachines() == null) {
            return causes;
        }
        Set<Long> auxiliary = machines.findByTenantIgnoreCase(tenant).stream()
                .filter(machine -> AUXILIARY_CATEGORY.equalsIgnoreCase(machine.getCategory()))
                .map(Machine::getId).collect(Collectors.toSet());
        if (auxiliary.isEmpty()) {
            return causes;
        }
        return causes.stream().map(cause -> {
            boolean unavailable = CAUSE_MACHINE_UNAVAILABLE.equals(cause.code());
            if ((!unavailable && !CAUSE_MACHINE_CAPACITY_FULL.equals(cause.code()))
                    || !onlyAuxiliaryCandidates(line, cause.objectLabel(), auxiliary)) {
                return cause;
            }
            String code = unavailable ? "AUXILIARY_UNAVAILABLE" : "AUXILIARY_IN_USE";
            String key = unavailable ? "auxiliaryUnavailable" : "auxiliaryInUse";
            return new ScheduleLineSlotExplanationDto.Cause(code, cause.severity(),
                    "@schedule.production.explanation." + key + ".message", cause.objectType(), cause.objectId(),
                    cause.objectLabel(), "@schedule.production.explanation." + key + ".action");
        }).toList();
    }

    private static boolean onlyAuxiliaryCandidates(ProductionLineDto line, String needLabel, Set<Long> auxiliary) {
        List<Long> candidates = line.getNeedMachines().stream()
                .filter(candidate -> candidate != null && Objects.equals(candidate.getNeedLabel(), needLabel))
                .map(LineNeedMachineDto::getMachineId).filter(Objects::nonNull).toList();
        return !candidates.isEmpty() && auxiliary.containsAll(candidates);
    }

    private ScheduleLineSlotExplanationDto.Cause machineNeedCause(String code, String needLabel, Long lineId) {
        boolean unavailable = CAUSE_MACHINE_UNAVAILABLE.equals(code);
        String messageKey = unavailable ? "schedule.production.explanation.machineUnavailable.message"
                : "schedule.production.explanation.machineCapacityFull.message";
        String actionKey = unavailable ? "schedule.production.explanation.machineUnavailable.action"
                : "schedule.production.explanation.machineCapacityFull.action";
        return new ScheduleLineSlotExplanationDto.Cause(code, ScheduleFindingSeverity.BLOCKING,
                "@" + messageKey, "MachineNeed", lineId + ":" + needLabel, needLabel, "@" + actionKey);
    }

    public ScheduleOrderExplanationDto explainProductionOrder(String tenant, Long scheduleId, Long orderId) {
        Data data = load(tenant, scheduleId);
        ScheduleOrderAllocation target = data.orders().stream()
                .filter(order -> Objects.equals(order.getOrderId(), orderId))
                .findFirst().orElseThrow(() -> new ObjectNotFoundException(
                        "The production order is not part of this schedule."));
        ProductionModelDto model = productionModels.snapshot(data.schedule().getSite().getId());
        if (data.schedule().getProductionDataVersion() != null
                && !Objects.equals(data.schedule().getProductionDataVersion(), model.getDataVersion())) {
            throw new BadRequestException("APS production data changed after this schedule was generated.");
        }
        ProductionLineDto line = model.getLines() == null ? null : model.getLines().stream()
                .filter(Objects::nonNull).filter(value -> Objects.equals(value.getId(), target.getLineId()))
                .findFirst().orElse(null);

        Comparator<ScheduleOrderAllocation> orderComparator = Comparator
                .comparing(ScheduleOrderAllocation::getDueDate)
                .thenComparingInt(value -> priorityRank(value.getPriority()))
                .thenComparing(ScheduleOrderAllocation::getOrderId);
        List<ScheduleOrderAllocation> lineOrders = data.orders().stream()
                .filter(order -> Objects.equals(order.getLineId(), target.getLineId()))
                .sorted(orderComparator).toList();
        List<ScheduleLineRun> lineRuns = data.runs().stream()
                .filter(run -> Objects.equals(run.getLineId(), target.getLineId()))
                .sorted(Comparator.comparing(ScheduleLineRun::getWorkDate)
                        .thenComparing(run -> run.getShiftTemplate().getStartTime())
                        .thenComparing(ScheduleLineRun::getSourceTaskId,
                                Comparator.nullsLast(String::compareTo))).toList();
        List<ProductionActualDto> actuals = model.getActuals() == null ? List.of()
                : model.getActuals().stream()
                .filter(actual -> Objects.equals(actual.getLineId(), target.getLineId())
                        && actual.getWorkDate() != null
                        && !actual.getWorkDate().isAfter(data.schedule().getEndDate()))
                .sorted(Comparator.comparing(ProductionActualDto::getWorkDate)
                        .thenComparing(ProductionActualDto::getShiftTemplateId,
                                Comparator.nullsLast(Long::compareTo))
                        .thenComparing(ProductionActualDto::getId, Comparator.nullsLast(Long::compareTo)))
                .toList();
        Map<RunSlotKey, ScheduleProductionRunDto> runDetails = runDtos(data).stream()
                .collect(Collectors.toMap(run -> new RunSlotKey(run.lineId(), run.workDate(),
                                run.shiftTemplateId()), run -> run, (left, right) -> left));

        long totalRunQuantity = lineRuns.stream()
                .map(run -> Objects.requireNonNullElse(run.getPlannedQuantity(), 0L))
                .reduce(0L, ScheduleProductionAnalyticsService::addQuantities);
        long unallocatedActual = actuals.stream().map(ProductionActualDto::getProducedQuantity)
                .map(value -> Objects.requireNonNullElse(value, 0L))
                .reduce(0L, ScheduleProductionAnalyticsService::addQuantities);
        long consumedForecast = 0;
        boolean allocationBlocked = false;
        long targetForecastStart = 0;
        long targetForecastQuantity = 0;
        int targetPriority = priorityRank(target.getPriority());
        boolean lowerPriorityOrderAllocatedFirst = false;
        boolean lowerPriorityPreferred = false;
        for (ScheduleOrderAllocation order : lineOrders) {
            long requested = Objects.requireNonNullElse(order.getRequestedQuantity(), 0L);
            long actualAllocated = Math.min(unallocatedActual, requested);
            unallocatedActual -= actualAllocated;
            long outstanding = requested - actualAllocated;
            long available = totalRunQuantity - consumedForecast;
            long minimumLot = order.getMinLotSize() == null || order.getMinLotSize() < 1
                    ? 1 : order.getMinLotSize();
            long forecastAllocated = 0;
            if (!allocationBlocked && available > 0 && outstanding > 0) {
                if (available >= outstanding) {
                    forecastAllocated = outstanding;
                } else if (Boolean.TRUE.equals(order.getSplitAllowed()) && available >= minimumLot) {
                    forecastAllocated = available;
                } else {
                    allocationBlocked = true;
                }
            }
            if (Objects.equals(order.getOrderId(), target.getOrderId())) {
                targetForecastStart = consumedForecast;
                targetForecastQuantity = forecastAllocated;
                lowerPriorityPreferred = outstanding > forecastAllocated
                        && lowerPriorityOrderAllocatedFirst;
            } else if (forecastAllocated > 0 && priorityRank(order.getPriority()) > targetPriority) {
                lowerPriorityOrderAllocatedFirst = true;
            }
            consumedForecast = addQuantities(consumedForecast, forecastAllocated);
        }

        List<ScheduleOrderExplanationDto.RunPegging> peggedRuns = new ArrayList<>();
        long runStart = 0;
        long runEnd;
        long targetForecastEnd = addQuantities(targetForecastStart, targetForecastQuantity);
        for (ScheduleLineRun run : lineRuns) {
            runEnd = addQuantities(runStart, Objects.requireNonNullElse(run.getPlannedQuantity(), 0L));
            long contribution = Math.max(0, Math.min(runEnd, targetForecastEnd)
                    - Math.max(runStart, targetForecastStart));
            if (contribution > 0) {
                ScheduleProductionRunDto details = runDetails.get(new RunSlotKey(run.getLineId(),
                        run.getWorkDate(), run.getShiftTemplate().getId()));
                peggedRuns.add(new ScheduleOrderExplanationDto.RunPegging(run.getWorkDate(),
                        run.getShiftTemplate().getId(), run.getShiftTemplate().getName(), contribution,
                        details == null ? List.of() : details.machineNames(),
                        details == null ? List.of() : details.teamNames(),
                        materialPegging(line, contribution,
                                Objects.requireNonNullElse(run.getPlannedQuantity(), 0L))));
            }
            runStart = runEnd;
        }

        List<ScheduleLineSlotExplanationDto.Cause> causes = new ArrayList<>();
        if (lowerPriorityPreferred) {
            causes.add(new ScheduleLineSlotExplanationDto.Cause(
                    "LOWER_PRIORITY_PREFERRED", ScheduleFindingSeverity.WARNING,
                    "@schedule.production.explanation.lowerPriorityPreferred.message",
                    "ProductionOrder", String.valueOf(target.getOrderId()),
                    Objects.toString(target.getOrderReference(), target.getOrderCode()),
                    "@schedule.production.explanation.lowerPriorityPreferred.action"));
        }
        if (line != null) {
            long eventDemand = productionEventDemand(tenant, data, line.getId());
            data.findings().stream()
                    .filter(finding -> "ProductionLine".equals(finding.getObjectType()))
                    .filter(finding -> finding.getObjectId() != null
                            && (finding.getObjectId().equals(String.valueOf(target.getLineId()))
                            || finding.getObjectId().startsWith(target.getLineId() + ":")))
                    .filter(finding -> !Set.of("TARGET_NOT_MET", "OVERPRODUCTION").contains(finding.getCode()))
                    .map(finding -> slotCause(finding, line))
                    .forEach(causes::add);
            List<ScheduleProductionMachineSlotDto> machineSlotRows = machineSlots(tenant, data);
            List<ScheduleProductionStockSeriesDto> stockRows = stockSeries(data, model, tenant);
            List<ScheduleFindingDto> materialFindings =
                    runWaitingMaterialFindings(data, model, stockRows, machineSlotRows, tenant);
            Set<RunSlotKey> occupiedSlots = lineRuns.stream()
                    .map(run -> new RunSlotKey(run.getLineId(), run.getWorkDate(), run.getShiftTemplate().getId()))
                    .collect(Collectors.toSet());
            LocalDate lastRelevantDate = target.getDueDate() == null
                    || target.getDueDate().isAfter(data.schedule().getEndDate())
                    ? data.schedule().getEndDate() : target.getDueDate();
            List<Long> allowedShiftIds = line.getAllowedShifts() == null ? List.of()
                    : line.getAllowedShifts().stream().filter(Objects::nonNull)
                    .map(value -> value.getShiftTemplateId()).filter(Objects::nonNull).distinct().toList();
            List<Long> shiftIds = productionShifts(tenant, data).stream()
                    .map(ScheduleProductionShiftDto::shiftTemplateId).filter(Objects::nonNull)
                    .filter(shiftId -> allowedShiftIds.isEmpty() || allowedShiftIds.contains(shiftId)).toList();
            for (LocalDate day = data.schedule().getStartDate();
                 !day.isAfter(lastRelevantDate); day = day.plusDays(1)) {
                LocalDate slotDate = day;
                for (Long shiftId : shiftIds) {
                    if (occupiedSlots.contains(new RunSlotKey(target.getLineId(), slotDate, shiftId))) {
                        continue;
                    }
                    withAuxiliaryCodes(tenant, line, machineNeedCauses(line, machineSlotRows, slotDate, shiftId))
                            .forEach(causes::add);
                    dependencyCauses(line, data, slotDate, shiftId).forEach(causes::add);
                    lineCapCause(tenant, data, model, line, eventDemand, slotDate, shiftId)
                            .ifPresent(causes::add);
                    materialFindings.stream()
                            .filter(finding -> slotFindingMatches(finding, target.getLineId(), slotDate, shiftId))
                            .map(finding -> new ScheduleLineSlotExplanationDto.Cause(
                                    "MATERIAL_SHORTAGE", finding.severity(), finding.message(), finding.objectType(),
                                    finding.objectId(), target.getLineName(),
                                    "@schedule.production.explanation.materialShortage.action"))
                            .forEach(causes::add);
                }
            }
        }
        if (target.getLateDays() != null && target.getLateDays() > 0) {
            // Root cause on the critical path (G1-S2 / G2-S2): the tightest upstream line that has no margin left.
            CriticalPathCalculator.compute(List.of(target), data.runs(), model.getLines()).stream()
                    .flatMap(path -> path.steps().stream())
                    .filter(step -> step.critical() && !Objects.equals(step.lineId(), target.getLineId()))
                    .min(Comparator.comparingLong(eu.isygoit.dto.data.ScheduleCriticalPathDto.Step::slackShifts))
                    .ifPresent(step -> causes.add(new ScheduleLineSlotExplanationDto.Cause(
                            "CRITICAL_UPSTREAM_LINE", ScheduleFindingSeverity.WARNING,
                            "@schedule.production.explanation.criticalUpstream.message", "ProductionLine",
                            String.valueOf(step.lineId()), Objects.toString(step.lineName(), step.lineCode()),
                            "@schedule.production.explanation.criticalUpstream.action")));
        }
        Map<String, ScheduleLineSlotExplanationDto.Cause> distinctCauses = new LinkedHashMap<>();
        causes.forEach(cause -> distinctCauses.putIfAbsent(cause.code() + ":" + cause.objectId(), cause));
        causes.clear();
        causes.addAll(distinctCauses.values());
        causes.sort(Comparator.comparingInt(cause -> switch (cause.severity()) {
            case BLOCKING -> 0;
            case WARNING -> 1;
            case INFO -> 2;
        }));
        String rootCause = causes.isEmpty() ? "CAUSE_NOT_IDENTIFIED" : causes.get(0).code();
        return new ScheduleOrderExplanationDto(target.getOrderId(),
                Objects.toString(target.getOrderReference(), target.getOrderCode()), target.getLineId(),
                target.getLineName(), target.getRequestedQuantity(), target.getPlannedQuantity(),
                target.getDueDate(), target.getPlannedFinishDate(), target.getLateDays(), rootCause,
                causes.isEmpty() ? "CAUSE_NOT_IDENTIFIED" : "CAUSES_FOUND", causes, peggedRuns);
    }

    /**
     * True only when it is proven that the upstream line has no run before the slot: an earlier date, or the same date
     * with an earlier shift start. A same-date upstream run whose order against the slot cannot be established is
     * treated as satisfying the dependency, so no false cause is announced.
     */
    private static boolean noUpstreamRunBefore(Data data, LineDependencyDto dependency, LocalDate workDate,
                                               Long shiftTemplateId) {
        java.time.LocalTime slotStart = data.runs().stream().map(ScheduleLineRun::getShiftTemplate)
                .filter(shift -> shift != null && Objects.equals(shift.getId(), shiftTemplateId))
                .map(ShiftTemplate::getStartTime).filter(Objects::nonNull).findFirst().orElse(null);
        return data.runs().stream()
                .filter(run -> Objects.equals(run.getLineId(), dependency.getUpstreamLineId()))
                .filter(run -> run.getWorkDate() != null)
                .noneMatch(run -> {
                    if (run.getWorkDate().isBefore(workDate)) {
                        return true;
                    }
                    if (!run.getWorkDate().equals(workDate)) {
                        return false;
                    }
                    java.time.LocalTime runStart = run.getShiftTemplate() == null ? null
                            : run.getShiftTemplate().getStartTime();
                    return slotStart == null || runStart == null || runStart.isBefore(slotStart);
                });
    }

    private List<ScheduleLineSlotExplanationDto.Cause> dependencyCauses(
            ProductionLineDto line, Data data, LocalDate workDate, Long shiftTemplateId) {
        if (line.getDependencies() == null) {
            return List.of();
        }
        List<ScheduleLineSlotExplanationDto.Cause> causes = new ArrayList<>();
        for (LineDependencyDto dependency : line.getDependencies()) {
            if (dependency == null || dependency.getType() == null) {
                continue;
            }
            boolean unmet = switch (dependency.getType()) {
                case CONDITIONAL -> !Boolean.TRUE.equals(dependency.getConditionSatisfied());
                case SIMULTANEOUS -> data.runs().stream().noneMatch(run ->
                        Objects.equals(run.getLineId(), dependency.getUpstreamLineId())
                                && Objects.equals(run.getWorkDate(), workDate)
                                && run.getShiftTemplate() != null
                                && Objects.equals(run.getShiftTemplate().getId(), shiftTemplateId));
                case TEMPORAL -> data.runs().stream().noneMatch(run ->
                        Objects.equals(run.getLineId(), dependency.getUpstreamLineId()));
                case SEQUENTIAL, QUANTITY -> noUpstreamRunBefore(data, dependency, workDate, shiftTemplateId);
            };
            if (unmet) {
                String label = dependency.getType() == LineDependencyType.CONDITIONAL
                        ? Objects.toString(dependency.getConditionLabel(), "condition")
                        : Objects.toString(dependency.getUpstreamLineName(),
                        Objects.toString(dependency.getUpstreamLineCode(), "upstream line"));
                causes.add(new ScheduleLineSlotExplanationDto.Cause("DEPENDENCY_NOT_MET",
                        ScheduleFindingSeverity.BLOCKING,
                        "@schedule.production.explanation.dependencyNotMet.message",
                        "ProductionLine", line.getId() + ":" + workDate + ":" + shiftTemplateId + ":"
                        + Objects.toString(dependency.getUpstreamLineId(), "condition"),
                        label, "@schedule.production.explanation.dependencyNotMet.action"));
            }
        }
        return causes;
    }

    private java.util.Optional<ScheduleLineSlotExplanationDto.Cause> lineCapCause(
            String tenant, Data data, ProductionModelDto model, ProductionLineDto line, long eventDemand,
            LocalDate workDate, Long shiftTemplateId) {
        long quantityPerRun = ProductionRequestBuilder.guaranteedQuantity(line);
        if (quantityPerRun <= 0) {
            return java.util.Optional.empty();
        }
        ShiftTemplate targetShift = data.runs().stream().map(ScheduleLineRun::getShiftTemplate)
                .filter(Objects::nonNull).filter(value -> Objects.equals(value.getId(), shiftTemplateId))
                .findFirst().orElseGet(() -> shiftTemplates.findByTenantIgnoreCase(tenant).stream()
                        .filter(value -> Boolean.TRUE.equals(value.getActive()))
                        .filter(value -> value.getSite() != null
                                && Objects.equals(value.getSite().getId(), data.schedule().getSite().getId()))
                        .filter(value -> Objects.equals(value.getId(), shiftTemplateId))
                        .findFirst().orElse(null));
        if (targetShift == null || targetShift.getStartTime() == null) {
            return java.util.Optional.empty();
        }
        long demand = 0;
        if (line.getTargetQuantity() != null && line.getTargetQuantity() > 0 && line.getTargetPeriod() != null) {
            int periodDays = line.getTargetPeriod() == TargetPeriod.WEEK ? 7 : 1;
            LocalDate firstPeriod = periodDays == 7
                    ? data.schedule().getStartDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                    : data.schedule().getStartDate();
            for (LocalDate periodStart = firstPeriod; !periodStart.isAfter(data.schedule().getEndDate());
                 periodStart = periodStart.plusDays(periodDays)) {
                LocalDate from = periodStart.isBefore(data.schedule().getStartDate())
                        ? data.schedule().getStartDate() : periodStart;
                LocalDate until = periodStart.plusDays(periodDays);
                LocalDate to = until.isAfter(data.schedule().getEndDate().plusDays(1))
                        ? data.schedule().getEndDate().plusDays(1) : until;
                long days = java.time.temporal.ChronoUnit.DAYS.between(from, to);
                long target = (long) Math.ceil(line.getTargetQuantity() * (days / (double) periodDays));
                target = Math.max(0, target - actualQuantity(model, line.getId(), from, to));
                demand = addQuantities(demand, target);
            }
        }
        long totalActual = actualQuantity(model, line.getId(), null, null);
        long orderDemand = model.getOrders() == null ? 0 : model.getOrders().stream()
                .filter(Objects::nonNull)
                .filter(order -> order.getLine() != null && Objects.equals(order.getLine().getId(), line.getId()))
                .filter(order -> order.getQuantity() != null && order.getQuantity() > 0
                        && order.getDueDate() != null
                        && !order.getDueDate().isAfter(data.schedule().getEndDate()))
                .map(ProductionOrderDto::getQuantity)
                .reduce(0L, ScheduleProductionAnalyticsService::addQuantities);
        demand = addQuantities(demand, Math.max(0, orderDemand - totalActual));
        demand = addQuantities(demand, eventDemand);
        if (demand <= 0) {
            return java.util.Optional.empty();
        }
        long capRuns = addQuantities(demand, quantityPerRun - 1) / quantityPerRun;
        long cap;
        try {
            cap = Math.multiplyExact(capRuns, quantityPerRun);
        } catch (ArithmeticException exception) {
            throw new IllegalStateException("Production cap exceeds the supported quantity range.", exception);
        }
        LocalDateTime targetStart = workDate.atTime(targetShift.getStartTime());
        long planned = data.runs().stream()
                .filter(run -> Objects.equals(run.getLineId(), line.getId()))
                .filter(run -> run.getWorkDate() != null && run.getShiftTemplate() != null
                        && run.getShiftTemplate().getStartTime() != null)
                .filter(run -> !run.getWorkDate().atTime(run.getShiftTemplate().getStartTime())
                        .isAfter(targetStart))
                .map(ScheduleLineRun::getPlannedQuantity)
                .filter(Objects::nonNull)
                .reduce(0L, ScheduleProductionAnalyticsService::addQuantities);
        if (planned < cap) {
            return java.util.Optional.empty();
        }
        String label = Objects.toString(line.getName(), line.getCode());
        return java.util.Optional.of(new ScheduleLineSlotExplanationDto.Cause(
                "CAP_REACHED", ScheduleFindingSeverity.BLOCKING,
                "@schedule.production.explanation.capReached.message", "ProductionLine",
                String.valueOf(line.getId()), label, "@schedule.production.explanation.capReached.action"));
    }

    private long productionEventDemand(String tenant, Data data, Long lineId) {
        return productionEvents.findByTenantIgnoreCaseAndScheduleIdOrderByOccurredAtDesc(
                        tenant, data.schedule().getId()).stream()
                .filter(event -> event.getStatus() == eu.isygoit.enums.ProductionEventStatus.APPLIED
                        && event.getType() == ProductionEventType.TARGET_MISSED
                        && Objects.equals(event.getLineId(), lineId)
                        && event.getQuantity() != null && event.getQuantity() > 0)
                .map(ProductionEvent::getQuantity)
                .reduce(0L, ScheduleProductionAnalyticsService::addQuantities);
    }

    private long actualQuantity(ProductionModelDto model, Long lineId, LocalDate from, LocalDate until) {
        if (model.getActuals() == null) {
            return 0;
        }
        return model.getActuals().stream()
                .filter(actual -> Objects.equals(actual.getLineId(), lineId))
                .filter(actual -> actual.getWorkDate() != null
                        && (from == null || !actual.getWorkDate().isBefore(from))
                        && (until == null || actual.getWorkDate().isBefore(until)))
                .map(ProductionActualDto::getProducedQuantity)
                .filter(Objects::nonNull)
                .reduce(0L, ScheduleProductionAnalyticsService::addQuantities);
    }

    private List<ScheduleOrderExplanationDto.MaterialPegging> materialPegging(ProductionLineDto line,
                                                                                long quantity, long runQuantity) {
        if (line == null || line.getMaterialFlows() == null || runQuantity <= 0) {
            return List.of();
        }
        return line.getMaterialFlows().stream()
                .filter(Objects::nonNull)
                .filter(flow -> flow.getDirection() != null && flow.getQuantityPerRun() != null)
                .map(flow -> new ScheduleOrderExplanationDto.MaterialPegging(flow.getMaterialId(),
                        flow.getMaterialCode(), flow.getMaterialName(), flow.getDirection().name(),
                        flow.getQuantityPerRun().multiply(BigDecimal.valueOf(quantity))
                                .divide(BigDecimal.valueOf(runQuantity), 6, RoundingMode.HALF_UP)
                                .stripTrailingZeros()))
                .toList();
    }

    private static long addQuantities(long left, long right) {
        try {
            return Math.addExact(left, right);
        } catch (ArithmeticException exception) {
            throw new IllegalStateException("Production pegging exceeds the supported quantity range.", exception);
        }
    }

    public List<ScheduleProductionStockSeriesDto> stocks(String tenant, Long scheduleId) {
        Data data = load(tenant, scheduleId);
        ProductionModelDto model = productionModels.snapshot(data.schedule().getSite().getId());
        return stockSeries(data, model, tenant);
    }

    private boolean slotFindingMatches(ScheduleFindingDto finding, Long lineId, LocalDate workDate,
                                       Long shiftTemplateId) {
        return slotFindingMatches(finding.code(), finding.objectId(), lineId, workDate, shiftTemplateId);
    }

    private boolean slotFindingMatches(ScheduleFinding finding, Long lineId, LocalDate workDate,
                                       Long shiftTemplateId) {
        return slotFindingMatches(finding.getCode(), finding.getObjectId(), lineId, workDate, shiftTemplateId);
    }

    private boolean slotFindingMatches(String code, String objectId, Long lineId, LocalDate workDate,
                                       Long shiftTemplateId) {
        if (objectId == null) {
            return false;
        }
        String linePrefix = lineId + ":";
        if (objectId.equals(String.valueOf(lineId))) {
            return !Set.of("LINE_NO_QUALIFIED_OPERATOR", "LINE_NO_QUALIFIED_SUPERVISOR",
                    "LINE_EVENT_UNAVAILABLE", "LINE_SHIFT_NOT_OPERABLE").contains(code);
        }
        String slotPrefix = linePrefix + workDate + ":" + shiftTemplateId;
        return objectId.equals(slotPrefix) || objectId.startsWith(slotPrefix + ":");
    }

    private ScheduleLineSlotExplanationDto.Cause slotCause(ScheduleFinding finding, ProductionLineDto line) {
        String code = switch (finding.getCode()) {
            case "DEPENDENCY_ON_INACTIVE_LINE" -> "DEPENDENCY_NOT_MET";
            case "LINE_NO_QUALIFIED_OPERATOR" -> "NO_QUALIFIED_STAFF";
            case "LINE_NO_QUALIFIED_SUPERVISOR" -> "NO_QUALIFIED_STAFF";
            case "LINE_STAFF_ABSENT" -> "STAFF_ABSENT";
            default -> finding.getCode();
        };
        String action = switch (code) {
            case "DEPENDENCY_NOT_MET" -> "@schedule.production.explanation.dependencyNotMet.action";
            case "NO_QUALIFIED_STAFF" -> "@schedule.production.explanation.noQualifiedStaff.action";
            case "STAFF_ABSENT" -> "@schedule.production.explanation.staffAbsent.action";
            case "LINE_SHIFT_NOT_OPERABLE", "MACHINE_WITHOUT_OPERATOR_PROFILE",
                    "ALTERNATIVE_MACHINES_PROFILE_MISMATCH" ->
                    "@schedule.production.finding.lineShiftNotOperable.action";
            case "LINE_EVENT_UNAVAILABLE" -> "@schedule.production.explanation.eventUnavailable.action";
            default -> "@schedule.production.explanation.underlyingFinding.action";
        };
        String objectLabel = Objects.toString(line.getName(), line.getCode());
        if ("NO_QUALIFIED_STAFF".equals(code) || "STAFF_ABSENT".equals(code)) {
            String[] objectParts = Objects.toString(finding.getObjectId(), "").split(":", 4);
            if (objectParts.length == 4) {
                objectLabel = objectParts[3];
            }
        }
        return new ScheduleLineSlotExplanationDto.Cause(code, finding.getSeverity(), finding.getMessage(),
                finding.getObjectType(), finding.getObjectId(), objectLabel, action);
    }

    private List<ScheduleProductionStockSeriesDto> stockSeries(Data data, ProductionModelDto model, String tenant) {
        if (data.schedule().getProductionDataVersion() != null
                && !Objects.equals(data.schedule().getProductionDataVersion(), model.getDataVersion())) {
            throw new BadRequestException("APS material data changed after this schedule was generated.");
        }
        List<MaterialDto> materials = model.getMaterials() == null ? List.of()
                : model.getMaterials().stream().filter(Objects::nonNull)
                .filter(value -> Objects.equals(value.getSiteId(), data.schedule().getSite().getId()))
                .sorted(Comparator.comparing(MaterialDto::getId, Comparator.nullsLast(Long::compareTo))).toList();
        if (materials.isEmpty()) {
            return List.of();
        }

        Long siteId = data.schedule().getSite().getId();
        Map<Long, ShiftTemplate> shiftsById = shiftTemplates.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> Boolean.TRUE.equals(value.getActive()) && value.getSite() != null
                        && Objects.equals(value.getSite().getId(), siteId))
                .collect(Collectors.toMap(ShiftTemplate::getId, value -> value, (left, right) -> left));
        data.runs().stream().map(ScheduleLineRun::getShiftTemplate).filter(Objects::nonNull)
                .forEach(value -> shiftsById.putIfAbsent(value.getId(), value));
        List<ShiftTemplate> shifts = shiftsById.values().stream()
                .filter(value -> value.getStartTime() != null && value.getEndTime() != null)
                .sorted(Comparator.comparing(ShiftTemplate::getStartTime)
                        .thenComparing(ShiftTemplate::getId, Comparator.nullsLast(Long::compareTo))).toList();
        if (shifts.isEmpty()) {
            return List.of();
        }

        ZoneId zone = ZoneId.of(data.schedule().getSite().getTimezone());
        Map<Long, ProductionLineDto> linesById = model.getLines() == null ? Map.of()
                : model.getLines().stream().filter(Objects::nonNull).filter(value -> value.getId() != null)
                .collect(Collectors.toMap(ProductionLineDto::getId, value -> value, (left, right) -> left));
        return materials.stream().map(material -> stockSeries(data, model, material, linesById, shifts, zone))
                .toList();
    }

    private ScheduleProductionStockSeriesDto stockSeries(Data data, ProductionModelDto model, MaterialDto material,
                                                           Map<Long, ProductionLineDto> linesById,
                                                           List<ShiftTemplate> shifts, ZoneId zone) {
        long initial = stockUnits(material.getInitialStock());
        List<StockMovement> movements = new ArrayList<>();
        Instant horizonStart = data.schedule().getStartDate().atStartOfDay(zone).toInstant();
        Instant horizonEnd = data.schedule().getEndDate().plusDays(2).atStartOfDay(zone).toInstant();
        for (ScheduleLineRun run : data.runs()) {
            ProductionLineDto line = linesById.get(run.getLineId());
            if (line == null || run.getWorkDate() == null || run.getShiftTemplate() == null) {
                continue;
            }
            ShiftTemplate shift = run.getShiftTemplate();
            Instant start = run.getWorkDate().atTime(shift.getStartTime()).atZone(zone).toInstant();
            LocalDate endDate = shift.getEndTime().isAfter(shift.getStartTime())
                    ? run.getWorkDate() : run.getWorkDate().plusDays(1);
            Instant end = endDate.atTime(shift.getEndTime()).atZone(zone).toInstant();
            for (LineMaterialFlowDto flow : line.getMaterialFlows() == null
                    ? List.<LineMaterialFlowDto>of() : line.getMaterialFlows()) {
                if (flow == null || !Objects.equals(flow.getMaterialId(), material.getId())
                        || flow.getDirection() == null || flow.getQuantityPerRun() == null) {
                    continue;
                }
                if (flow.getDirection() == LineMaterialDirection.INPUT) {
                    movements.add(new StockMovement(start, stockUnits(flow.getQuantityPerRun()), "CONSUME"));
                } else {
                    int yield = line.getYieldPercent() == null ? 100 : line.getYieldPercent();
                    int loss = material.getLossPercent() == null ? 0 : material.getLossPercent();
                    long quantity = flow.getQuantityPerRun()
                            .multiply(BigDecimal.valueOf((long) yield * (100 - loss)))
                            .setScale(0, RoundingMode.DOWN).longValueExact();
                    movements.add(new StockMovement(end, quantity, "PRODUCE"));
                }
            }
        }
        for (MaterialDeliveryDto delivery : model.getDeliveries() == null
                ? List.<MaterialDeliveryDto>of() : model.getDeliveries()) {
            if (delivery == null || !Objects.equals(delivery.getMaterialId(), material.getId())
                    || delivery.getDeliveryDate() == null || delivery.getQuantity() == null
                    || delivery.getStatus() == null) {
                continue;
            }
            ShiftTemplate shift = shifts.stream()
                    .filter(value -> Objects.equals(value.getId(), delivery.getShiftTemplateId()))
                    .findFirst().orElse(null);
            LocalTime deliveryTime = shift == null ? LocalTime.MIDNIGHT : shift.getStartTime();
            Instant at = delivery.getDeliveryDate().atTime(deliveryTime).atZone(zone).toInstant();
            if (delivery.getStatus() == MaterialDeliveryStatus.DELAYED) {
                at = at.plusSeconds(Math.max(0, Objects.requireNonNullElse(delivery.getDelayHours(), 0)) * 3600L);
            }
            long quantity = stockUnits(delivery.getQuantity());
            if (at.isBefore(horizonStart)) {
                initial = Math.addExact(initial, quantity);
            } else if (!at.isAfter(horizonEnd)) {
                movements.add(new StockMovement(at, quantity, "DELIVERY"));
            }
        }
        movements.sort(Comparator.comparing(StockMovement::at)
                .thenComparingInt(value -> switch (value.kind()) {
                    case "DELIVERY" -> 0;
                    case "CONSUME" -> 1;
                    default -> 2;
                }));

        List<ScheduleProductionStockPointDto> points = new ArrayList<>();
        for (LocalDate date = data.schedule().getStartDate();
             !date.isAfter(data.schedule().getEndDate()); date = date.plusDays(1)) {
            for (ShiftTemplate shift : shifts) {
                Instant start = date.atTime(shift.getStartTime()).atZone(zone).toInstant();
                LocalDate endDate = shift.getEndTime().isAfter(shift.getStartTime()) ? date : date.plusDays(1);
                Instant end = endDate.atTime(shift.getEndTime()).atZone(zone).toInstant();
                long atStart = initial;
                long delivered = 0;
                long consumed = 0;
                long produced = 0;
                for (StockMovement movement : movements) {
                    if (movement.at().isBefore(start)
                            || movement.at().equals(start) && "DELIVERY".equals(movement.kind())) {
                        atStart = applyStockMovement(atStart, movement);
                    }
                }
                long atEnd = atStart;
                for (StockMovement movement : movements) {
                    if (movement.at().equals(start) && "DELIVERY".equals(movement.kind())) {
                        delivered = Math.addExact(delivered, movement.quantity());
                        continue;
                    }
                    if (!movement.at().isBefore(start) && !movement.at().isAfter(end)) {
                        atEnd = applyStockMovement(atEnd, movement);
                        switch (movement.kind()) {
                            case "DELIVERY" -> delivered = Math.addExact(delivered, movement.quantity());
                            case "CONSUME" -> consumed = Math.addExact(consumed, movement.quantity());
                            case "PRODUCE" -> produced = Math.addExact(produced, movement.quantity());
                            default -> throw new IllegalStateException("Unknown stock movement kind.");
                        }
                    }
                }
                points.add(new ScheduleProductionStockPointDto(date, shift.getId(), shift.getName(),
                        stockQuantity(atStart), stockQuantity(atEnd), stockQuantity(delivered),
                        stockQuantity(consumed), stockQuantity(produced)));
            }
        }
        return new ScheduleProductionStockSeriesDto(material.getId(), material.getCode(), material.getName(),
                material.getUnit(), material.getMinStock(), material.getMaxStock(), points);
    }

    private static long applyStockMovement(long stock, StockMovement movement) {
        return switch (movement.kind()) {
            case "CONSUME" -> Math.subtractExact(stock, movement.quantity());
            case "DELIVERY", "PRODUCE" -> Math.addExact(stock, movement.quantity());
            default -> throw new IllegalStateException("Unknown stock movement kind.");
        };
    }

    private static long stockUnits(BigDecimal quantity) {
        return quantity == null ? 0 : quantity.movePointRight(4).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
    }

    private static BigDecimal stockQuantity(long quantity) {
        return BigDecimal.valueOf(quantity, 4);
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
            ScheduleLineRun run = runForAssignment(runsByTask, assignment.getSourceTaskId());
            Long projectId = run == null ? null : run.getProjectId();
            Long lineId = run == null ? null : run.getLineId();
            ProjectKey project = projectsById.get(projectId);
            Long homeProjectId = assignment.getTeam() == null ? null : assignment.getTeam().getHomeProjectId();
            ProjectKey homeProject = projectsById.get(homeProjectId);
            boolean transferred = homeProjectId != null && projectId != null
                    && !Objects.equals(homeProjectId, projectId);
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
                    (current == null ? 0 : current.estimatedCost()) + rate * hours,
                    transferred || current != null && current.transferred(),
                    transferred ? Objects.toString(homeProject == null ? null : homeProject.name(),
                            "Project " + homeProjectId)
                            : current == null ? null : current.transferFromProject(),
                    transferred ? Objects.toString(project == null ? null : project.name(), "Project " + projectId)
                            : current == null ? null : current.transferToProject()));
        }
        return rows.values().stream().sorted(Comparator.comparing(ScheduleProductionEmployeeDto::workDate)
                .thenComparing(ScheduleProductionEmployeeDto::employeeName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))
                .thenComparing(ScheduleProductionEmployeeDto::shiftName,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))).toList();
    }

    public ScheduleDependencyGraphDto dependencyGraph(String tenant, Long scheduleId) {
        Data data = load(tenant, scheduleId);
        ProductionModelDto model = productionModels.snapshot(data.schedule().getSite().getId());
        return graph(data, model);
    }

    public List<ScheduleCriticalPathDto> criticalPaths(String tenant, Long scheduleId, Long orderId) {
        Data data = load(tenant, scheduleId);
        ProductionModelDto model = productionModels.snapshot(data.schedule().getSite().getId());
        List<ScheduleOrderAllocation> selected = orderId == null ? data.orders()
                : data.orders().stream().filter(value -> Objects.equals(value.getOrderId(), orderId)).toList();
        if (orderId != null && selected.isEmpty()) {
            throw new ObjectNotFoundException("Order not found in this schedule.");
        }
        return CriticalPathCalculator.compute(selected, data.runs(), model.getLines());
    }

    @Transactional(readOnly = false)
    public ScheduleProductionDashboardDto dashboard(String tenant, Long scheduleId) {
        Data data = load(tenant, scheduleId);
        ProductionModelDto model = productionModels.snapshot(data.schedule().getSite().getId());
        List<ScheduleFindingDto> alerts = new ArrayList<>(data.findings().stream()
                .filter(finding -> !DERIVED_FINDING_CODES.contains(finding.getCode()))
                .filter(finding -> finding.getSeverity() == ScheduleFindingSeverity.BLOCKING
                        || finding.getSeverity() == ScheduleFindingSeverity.WARNING
                        || "EMPLOYEE_REPLACED".equals(finding.getCode()))
                .sorted(Comparator.comparingInt((ScheduleFinding finding) ->
                                finding.getSeverity() == ScheduleFindingSeverity.BLOCKING ? 0 : 1)
                        .thenComparing(ScheduleFinding::getCode, Comparator.nullsLast(String::compareTo)))
                .map(finding -> new ScheduleFindingDto(finding.getCode(), finding.getSeverity(),
                        finding.getMessage(), finding.getObjectType(), finding.getObjectId(), null))
                .toList());
        List<ScheduleProductionMachineSlotDto> machineSlots = machineSlots(tenant, data);
        List<ScheduleProductionStockSeriesDto> stockSeries = stockSeries(data, model, tenant);
        for (ScheduleProductionStockSeriesDto series : stockSeries) {
            if (series.minStock() == null) {
                continue;
            }
            for (ScheduleProductionStockPointDto point : series.points()) {
                if (point.stockAtEnd().compareTo(series.minStock()) <= 0) {
                    alerts.add(new ScheduleFindingDto("STOCK_AT_MIN", ScheduleFindingSeverity.WARNING,
                            "Material " + Objects.toString(series.materialName(), series.materialCode())
                                    + " reaches its minimum stock (" + series.minStock().toPlainString() + " "
                                    + Objects.toString(series.unit(), "") + ") on " + point.workDate()
                                    + " (" + point.shiftName() + ").",
                            "Material", series.materialId() + ":" + point.workDate() + ":"
                                    + point.shiftTemplateId(), null));
                }
            }
        }
        alerts.addAll(runWaitingMaterialFindings(data, model, stockSeries, machineSlots, tenant));
        for (ScheduleProductionMachineSlotDto slot : machineSlots) {
            if (slot.utilizationPercent() > planning.getBottleneckUtilizationPercent()) {
                alerts.add(new ScheduleFindingDto("MACHINE_BOTTLENECK", ScheduleFindingSeverity.WARNING,
                        "Machine " + Objects.toString(slot.machineName(), slot.machineCode()) + " is at "
                                + String.format(java.util.Locale.ROOT, "%.1f%%", slot.utilizationPercent())
                                + " utilization on " + slot.workDate() + " (" + slot.shiftName() + ").",
                                "Machine", slot.machineId() + ":" + slot.workDate() + ":"
                                        + slot.shiftTemplateId(), null));
            }
        }
        List<ProductionEvent> appliedUnavailability = productionEvents
                .findByTenantIgnoreCaseAndScheduleIdOrderByOccurredAtDesc(tenant, data.schedule().getId()).stream()
                .filter(event -> event.getStatus() == eu.isygoit.enums.ProductionEventStatus.APPLIED)
                .filter(event -> event.getType() == ProductionEventType.MACHINE_BREAKDOWN
                        || event.getType() == ProductionEventType.UNEXPECTED_MAINTENANCE)
                .filter(event -> event.getMachineId() != null && event.getStartsAt() != null
                        && event.getEndsAt() != null)
                .toList();
        List<MachineUnavailability> persistedUnavailability = machineUnavailabilities == null ? List.of()
                : machineUnavailabilities.findByTenantIgnoreCaseOrderByStartsAtAsc(tenant).stream()
                .filter(value -> value.getMachine() != null && value.getMachine().getSite() != null
                        && Objects.equals(value.getMachine().getSite().getId(), data.schedule().getSite().getId())
                        && value.getStartsAt() != null && value.getEndsAt() != null)
                .toList();
        Map<Long, ProductionLineDto> linesById = model.getLines() == null ? Map.of()
                : model.getLines().stream().filter(Objects::nonNull).filter(line -> line.getId() != null)
                .collect(Collectors.toMap(ProductionLineDto::getId, line -> line, (left, right) -> left));
        List<ScheduleProductionRunDto> runs = runDtos(data);
        alerts.addAll(employeeTransferFindings(data, model));
        for (ProductionEvent event : appliedUnavailability) {
            for (ScheduleProductionRunDto run : runs) {
                ProductionLineDto line = linesById.get(run.lineId());
                boolean candidate = line != null && line.getNeedMachines() != null
                        && line.getNeedMachines().stream().anyMatch(need ->
                        Objects.equals(need.getMachineId(), event.getMachineId()));
                boolean assignedElsewhere = run.machineIds() != null && !run.machineIds().isEmpty()
                        && !run.machineIds().contains(event.getMachineId());
                boolean overlaps = run.workDate() != null && run.shiftTemplateId() != null
                        && machineSlots.stream().filter(slot -> Objects.equals(slot.machineId(), event.getMachineId())
                        && Objects.equals(slot.workDate(), run.workDate())
                        && Objects.equals(slot.shiftTemplateId(), run.shiftTemplateId()))
                        .anyMatch(slot -> "BREAKDOWN".equals(slot.status()) || "MAINTENANCE".equals(slot.status()));
                if (candidate && assignedElsewhere && overlaps) {
                    alerts.add(new ScheduleFindingDto("RUN_REASSIGNED_AFTER_UNAVAILABILITY",
                            ScheduleFindingSeverity.INFO,
                            "Production line " + Objects.toString(run.lineName(), run.lineCode())
                                    + " was assigned to an alternative machine after machine "
                                    + event.getMachineId() + " became unavailable.",
                            "ProductionLine", run.lineId() + ":" + run.workDate() + ":"
                                    + run.shiftTemplateId(), null));
                }
            }
        }
        for (MachineUnavailability unavailability : persistedUnavailability) {
            for (ScheduleProductionRunDto run : runs) {
                ProductionLineDto line = linesById.get(run.lineId());
                boolean candidate = line != null && line.getNeedMachines() != null
                        && line.getNeedMachines().stream().anyMatch(need ->
                        Objects.equals(need.getMachineId(), unavailability.getMachine().getId()));
                boolean assignedElsewhere = run.machineIds() != null && !run.machineIds().isEmpty()
                        && !run.machineIds().contains(unavailability.getMachine().getId());
                boolean overlaps = run.workDate() != null && run.shiftTemplateId() != null
                        && machineSlots.stream().filter(slot -> Objects.equals(slot.machineId(),
                        unavailability.getMachine().getId()) && Objects.equals(slot.workDate(), run.workDate())
                        && Objects.equals(slot.shiftTemplateId(), run.shiftTemplateId()))
                        .anyMatch(slot -> "BREAKDOWN".equals(slot.status()) || "MAINTENANCE".equals(slot.status()));
                if (candidate && assignedElsewhere && overlaps) {
                    alerts.add(new ScheduleFindingDto("RUN_REASSIGNED_AFTER_UNAVAILABILITY",
                            ScheduleFindingSeverity.INFO,
                            "Production line " + Objects.toString(run.lineName(), run.lineCode())
                                    + " was assigned to an alternative machine after machine "
                                    + unavailability.getMachine().getId() + " became unavailable.",
                            "ProductionLine", run.lineId() + ":" + run.workDate() + ":"
                                    + run.shiftTemplateId(), null));
                }
            }
        }
        alerts = uniqueAlerts(alerts);
        persistDerivedFindings(tenant, data.schedule(), alerts);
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

    private List<ScheduleFindingDto> employeeTransferFindings(Data data, ProductionModelDto model) {
        Map<String, ScheduleLineRun> runsByTaskId = data.runs().stream()
                .filter(run -> run.getSourceTaskId() != null)
                .collect(Collectors.toMap(ScheduleLineRun::getSourceTaskId, run -> run, (left, right) -> left));
        Map<Long, String> projectNames = new HashMap<>();
        projectNames(data).forEach((id, project) -> projectNames.put(id, project.name()));
        if (model.getProjects() != null) {
            model.getProjects().stream().filter(Objects::nonNull).filter(project -> project.getId() != null)
                    .forEach(project -> projectNames.putIfAbsent(project.getId(), project.getName()));
        }

        List<ScheduleFindingDto> transfers = new ArrayList<>();
        for (ScheduleAssignment assignment : data.assignments()) {
            if (assignment.getEmployee() == null || assignment.getEmployee().getId() == null
                    || assignment.getTeam() == null || assignment.getTeam().getHomeProjectId() == null
                    || assignment.getWorkDate() == null || assignment.getShiftTemplate() == null
                    || assignment.getShiftTemplate().getId() == null) {
                continue;
            }
            ScheduleLineRun run = runForAssignment(runsByTaskId, assignment.getSourceTaskId());
            Long homeProjectId = assignment.getTeam().getHomeProjectId();
            if (run == null || run.getProjectId() == null || Objects.equals(homeProjectId, run.getProjectId())) {
                continue;
            }

            String employee = employeeName(assignment);
            if (employee.isBlank()) {
                employee = Objects.toString(assignment.getEmployee().getCode(),
                        String.valueOf(assignment.getEmployee().getId()));
            }
            String homeProject = Objects.toString(projectNames.get(homeProjectId), "Project " + homeProjectId);
            String targetProject = Objects.toString(projectNames.get(run.getProjectId()),
                    "Project " + run.getProjectId());
            String shift = Objects.toString(assignment.getShiftTemplate().getName(),
                    String.valueOf(assignment.getShiftTemplate().getId()));
            transfers.add(new ScheduleFindingDto("EMPLOYEE_TRANSFERRED", ScheduleFindingSeverity.INFO,
                    "Employee " + employee + " from " + homeProject + " was assigned to " + targetProject
                            + " on " + assignment.getWorkDate() + " (" + shift + ").",
                    "Employee", assignment.getEmployee().getId() + ":" + assignment.getWorkDate() + ":"
                    + assignment.getShiftTemplate().getId(), employee));
        }
        return transfers;
    }

    private static ScheduleLineRun runForAssignment(Map<String, ScheduleLineRun> runsByTask, String taskId) {
        ScheduleLineRun run = runsByTask.get(taskId);
        if (run != null) {
            return run;
        }
        ProductionTaskIds.OperatorTask operator = ProductionTaskIds.operatorTask(taskId);
        if (operator != null) {
            return runsByTask.get(operator.runId());
        }
        ProductionTaskIds.SupervisorTask supervisor = ProductionTaskIds.supervisorTask(taskId);
        return supervisor == null ? null : runsByTask.get(supervisor.runId());
    }

    private static List<ScheduleFindingDto> uniqueAlerts(List<ScheduleFindingDto> alerts) {
        Map<String, ScheduleFindingDto> unique = new LinkedHashMap<>();
        alerts.forEach(alert -> unique.put(alert.code() + "\u0000" + Objects.toString(alert.objectId(), ""), alert));
        return List.copyOf(unique.values());
    }

    private List<ScheduleFindingDto> runWaitingMaterialFindings(
            Data data, ProductionModelDto model, List<ScheduleProductionStockSeriesDto> stockSeries,
            List<ScheduleProductionMachineSlotDto> machineSlots, String tenant) {
        if (model.getLines() == null || machineSlots.isEmpty()) {
            return List.of();
        }
        Map<Long, ShiftTemplate> shifts = shiftTemplates.findByTenantIgnoreCase(tenant).stream()
                .filter(shift -> Boolean.TRUE.equals(shift.getActive()) && shift.getSite() != null
                        && Objects.equals(shift.getSite().getId(), data.schedule().getSite().getId()))
                .collect(Collectors.toMap(ShiftTemplate::getId, shift -> shift, (left, right) -> left));
        data.runs().stream().map(ScheduleLineRun::getShiftTemplate).filter(Objects::nonNull)
                .forEach(shift -> shifts.putIfAbsent(shift.getId(), shift));
        Map<MachineShiftKey, ScheduleProductionMachineSlotDto> slotsByMachine = machineSlots.stream()
                .collect(Collectors.toMap(slot -> new MachineShiftKey(slot.machineId(), slot.workDate(),
                        slot.shiftTemplateId()), slot -> slot, (left, right) -> left));
        Set<String> scheduledSlots = data.runs().stream()
                .map(run -> run.getLineId() + ":" + run.getWorkDate() + ":"
                        + (run.getShiftTemplate() == null ? null : run.getShiftTemplate().getId()))
                .collect(Collectors.toSet());
        Map<String, ScheduleProductionStockPointDto> stockAtStart = new HashMap<>();
        for (ScheduleProductionStockSeriesDto series : stockSeries) {
            for (ScheduleProductionStockPointDto point : series.points()) {
                stockAtStart.put(series.materialId() + ":" + point.workDate() + ":" + point.shiftTemplateId(), point);
            }
        }
        Map<Long, MaterialDto> materials = model.getMaterials() == null ? Map.of()
                : model.getMaterials().stream().filter(Objects::nonNull).filter(value -> value.getId() != null)
                .collect(Collectors.toMap(MaterialDto::getId, value -> value, (left, right) -> left));
        List<ScheduleFindingDto> result = new ArrayList<>();
        for (ProductionLineDto line : model.getLines()) {
            if (line == null || !Boolean.TRUE.equals(line.getActive())
                    || !Objects.equals(line.getSiteId(), data.schedule().getSite().getId())
                    || line.getMachineNeeds() == null || line.getMachineNeeds().isEmpty()
                    || hasOtherLineBlocker(data, line.getId())) {
                continue;
            }
            Set<Long> allowedShifts = line.getAllowedShifts() == null ? Set.of()
                    : line.getAllowedShifts().stream().map(value -> value.getShiftTemplateId())
                    .filter(Objects::nonNull).collect(Collectors.toSet());
            for (LocalDate date = data.schedule().getStartDate();
                 !date.isAfter(data.schedule().getEndDate()); date = date.plusDays(1)) {
                for (ShiftTemplate shift : shifts.values()) {
                    if (!allowedShifts.isEmpty() && !allowedShifts.contains(shift.getId())
                            || scheduledSlots.contains(line.getId() + ":" + date + ":" + shift.getId())
                            || !lineHasAvailableMachines(line, date, shift.getId(), slotsByMachine)) {
                        continue;
                    }
                    for (LineMaterialFlowDto flow : line.getMaterialFlows() == null
                            ? List.<LineMaterialFlowDto>of() : line.getMaterialFlows()) {
                        if (flow == null || flow.getDirection() != LineMaterialDirection.INPUT
                                || flow.getMaterialId() == null || flow.getQuantityPerRun() == null) {
                            continue;
                        }
                        ScheduleProductionStockPointDto point = stockAtStart.get(
                                flow.getMaterialId() + ":" + date + ":" + shift.getId());
                        if (point == null || point.stockAtStart() == null
                                || point.stockAtStart().compareTo(flow.getQuantityPerRun()) >= 0) {
                            continue;
                        }
                        MaterialDto material = materials.get(flow.getMaterialId());
                        result.add(new ScheduleFindingDto("RUN_WAITING_MATERIAL", ScheduleFindingSeverity.WARNING,
                                "@schedule.production.explanation.materialShortage.detail|"
                                        + Objects.toString(material == null ? null : material.getName(),
                                        String.valueOf(flow.getMaterialId())).replace('|', '/')
                                        + "|" + point.stockAtStart().stripTrailingZeros().toPlainString()
                                        + "|" + flow.getQuantityPerRun().stripTrailingZeros().toPlainString()
                                        + "|" + date + "|" + Objects.toString(shift.getName(), "").replace('|', '/'),
                                "ProductionLine", line.getId() + ":" + date + ":" + shift.getId()
                                        + ":" + flow.getMaterialId(), null));
                    }
                }
            }
        }
        return result;
    }

    private boolean lineHasAvailableMachines(ProductionLineDto line, LocalDate date, Long shiftId,
                                             Map<MachineShiftKey, ScheduleProductionMachineSlotDto> slots) {
        for (LineMachineNeedDto need : line.getMachineNeeds()) {
            if (need == null || need.getLabel() == null || need.getMachineCount() == null) {
                return false;
            }
            long available = (line.getNeedMachines() == null ? List.<LineNeedMachineDto>of()
                    : line.getNeedMachines().stream().filter(Objects::nonNull)
                    .filter(value -> need.getLabel().equalsIgnoreCase(value.getNeedLabel()))
                    .filter(value -> value.getMachineId() != null).toList()).stream()
                    .map(LineNeedMachineDto::getMachineId).distinct()
                    .map(machineId -> slots.get(new MachineShiftKey(machineId, date, shiftId)))
                    .filter(Objects::nonNull)
                    .filter(slot -> !"BREAKDOWN".equals(slot.status()) && !"MAINTENANCE".equals(slot.status())
                            && slot.usedCapacity() < slot.capacity())
                    .count();
            if (available < need.getMachineCount()) {
                return false;
            }
        }
        return true;
    }

    private boolean hasOtherLineBlocker(Data data, Long lineId) {
        return data.findings().stream().anyMatch(finding -> "ProductionLine".equals(finding.getObjectType())
                && Objects.equals(parseId(lineIdPrefix(finding.getObjectId())), lineId)
                && (finding.getSeverity() == ScheduleFindingSeverity.BLOCKING
                || Set.of("LINE_NO_QUALIFIED_OPERATOR", "LINE_SHIFT_NOT_OPERABLE",
                "LINE_STAFF_ABSENT", "LINE_EVENT_UNAVAILABLE").contains(finding.getCode())));
    }

    private static String lineIdPrefix(String objectId) {
        return objectId == null || !objectId.contains(":")
                ? objectId : objectId.substring(0, objectId.indexOf(':'));
    }

    private void persistDerivedFindings(String tenant, Schedule schedule, List<ScheduleFindingDto> alerts) {
        Map<String, ScheduleFindingDto> unique = new LinkedHashMap<>();
        alerts.stream().filter(alert -> DERIVED_FINDING_CODES.contains(alert.code()))
                .forEach(alert -> unique.put(alert.code() + "\u0000" + Objects.toString(alert.objectId(), ""),
                        alert));
        List<ScheduleFinding> previous = findings.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId())
                .stream().filter(finding -> DERIVED_FINDING_CODES.contains(finding.getCode())).toList();
        if (!previous.isEmpty()) {
            findings.deleteAll(previous);
            findings.flush();
        }
        findings.saveAll(unique.values().stream().map(alert -> ScheduleFinding.builder()
                .tenant(tenant)
                .schedule(schedule)
                .code(alert.code())
                .severity(alert.severity())
                .message(alert.message())
                .objectType(alert.objectType())
                .objectId(alert.objectId())
                .build()).toList());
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

    private List<ScheduleProductionProjectDto> projectMetrics(String tenant, Data data, ProductionModelDto model) {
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
                        .workCost += contract.getHourlyRate().doubleValue() * paidMinutes(assignment) / 60.0;
            }
        }
        addProductionResourceCosts(tenant, data, model, projects, projectNames);
        return projects.values().stream().map(ProjectAccumulator::toDto)
                .sorted(Comparator.comparingInt((ScheduleProductionProjectDto value) ->
                                priorityRank(value.priority()))
                        .thenComparing(ScheduleProductionProjectDto::projectName,
                                Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))).toList();
    }

    private void addProductionResourceCosts(String tenant, Data data, ProductionModelDto model,
                                           Map<Long, ProjectAccumulator> projects,
                                           Map<Long, ProjectKey> projectNames) {
        Map<Long, ProductionLineDto> linesById = model.getLines() == null ? Map.of()
                : model.getLines().stream().filter(Objects::nonNull).filter(line -> line.getId() != null)
                .collect(Collectors.toMap(ProductionLineDto::getId, line -> line, (left, right) -> left));
        Map<Long, MaterialDto> materialsById = model.getMaterials() == null ? Map.of()
                : model.getMaterials().stream().filter(Objects::nonNull).filter(material -> material.getId() != null)
                .collect(Collectors.toMap(MaterialDto::getId, material -> material, (left, right) -> left));
        Map<Long, Machine> machinesById = machines.findByTenantIgnoreCase(tenant).stream()
                .filter(machine -> machine.getId() != null)
                .collect(Collectors.toMap(Machine::getId, machine -> machine, (left, right) -> left));
        Map<String, List<ScheduleAssignment>> assignmentsByTask = data.assignments().stream()
                .filter(value -> value.getSourceTaskId() != null)
                .collect(Collectors.groupingBy(ScheduleAssignment::getSourceTaskId));

        for (ScheduleLineRun run : data.runs()) {
            ProjectAccumulator project = accumulator(projects, run.getProjectId(),
                    projectNames.get(run.getProjectId()) == null ? null : projectNames.get(run.getProjectId()).name());
            ProductionLineDto line = linesById.get(run.getLineId());
            if (line == null) {
                continue;
            }
            if (line.getMaterialFlows() != null) {
                line.getMaterialFlows().stream().filter(Objects::nonNull)
                        .filter(flow -> flow.getDirection() == LineMaterialDirection.INPUT)
                        .forEach(flow -> {
                            MaterialDto material = materialsById.get(flow.getMaterialId());
                            if (material != null && material.getUnitPrice() != null
                                   && flow.getQuantityPerRun() != null) {
                                project.materialCost += flow.getQuantityPerRun().doubleValue()
                                       * material.getUnitPrice().doubleValue();
                            }
                        });
            }
            int runMinutes = run.getShiftTemplate() == null ? 0 : run.getShiftTemplate().getNetDurationMinutes();
            List<Machine> runMachines = assignmentsByTask.getOrDefault(run.getSourceTaskId(), List.of()).stream()
                    .map(ScheduleAssignment::getMachine).filter(Objects::nonNull)
                    .filter(machine -> machine.getId() != null).collect(Collectors.toMap(
                            Machine::getId, machine -> machinesById.getOrDefault(machine.getId(), machine),
                            (left, right) -> left, LinkedHashMap::new)).values().stream().toList();
            for (Machine machine : runMachines) {
                if (machine.getHourlyRate() != null) {
                    project.machineCost += machine.getHourlyRate().doubleValue() * runMinutes / 60.0;
                }
            }
        }

        if (model.getSetupMatrixEntries() == null || model.getSetupMatrixEntries().isEmpty()) {
            return;
        }
        Map<String, Set<Long>> machineIdsByTask = new HashMap<>();
        assignmentsByTask.forEach((taskId, rows) -> machineIdsByTask.put(taskId, rows.stream()
                .map(ScheduleAssignment::getMachine).filter(Objects::nonNull).map(Machine::getId)
                .filter(Objects::nonNull).collect(Collectors.toSet())));
        Map<Long, List<ScheduleLineRun>> runsByMachine = new HashMap<>();
        for (ScheduleLineRun run : data.runs()) {
            for (Long machineId : machineIdsByTask.getOrDefault(run.getSourceTaskId(), Set.of())) {
                runsByMachine.computeIfAbsent(machineId, ignored -> new ArrayList<>()).add(run);
            }
        }
        for (Map.Entry<Long, List<ScheduleLineRun>> entry : runsByMachine.entrySet()) {
            Machine machine = machinesById.get(entry.getKey());
            if (machine == null || machine.getHourlyRate() == null) {
                continue;
            }
            List<ScheduleLineRun> orderedRuns = entry.getValue().stream()
                    .sorted(Comparator.comparing(ScheduleLineRun::getWorkDate)
                            .thenComparing(run -> run.getShiftTemplate() == null
                                   ? null : run.getShiftTemplate().getStartTime(),
                                   Comparator.nullsLast(Comparator.naturalOrder()))
                            .thenComparing(ScheduleLineRun::getLineId, Comparator.nullsLast(Long::compareTo)))
                    .toList();
            String previousClass = null;
            MachineShiftKey previousSlot = null;
            for (ScheduleLineRun run : orderedRuns) {
                ProductionLineDto line = linesById.get(run.getLineId());
                String nextClass = line == null ? null : line.getSetupClass();
                MachineShiftKey currentSlot = new MachineShiftKey(entry.getKey(), run.getWorkDate(),
                        run.getShiftTemplate() == null ? null : run.getShiftTemplate().getId());
                if (!Objects.equals(previousSlot, currentSlot)
                        && previousClass != null && nextClass != null && !previousClass.equals(nextClass)) {
                    String fromClass = previousClass;
                    int setupMinutes = model.getSetupMatrixEntries().stream()
                            .filter(Objects::nonNull)
                            .filter(value -> Objects.equals(fromClass, value.getFromClass())
                                   && Objects.equals(nextClass, value.getToClass()))
                            .map(value -> Objects.requireNonNullElse(value.getSetupMinutes(), 0))
                            .findFirst().orElse(0);
                    ProjectAccumulator project = accumulator(projects, run.getProjectId(),
                            projectNames.get(run.getProjectId()) == null ? null
                                   : projectNames.get(run.getProjectId()).name());
                    project.setupCost += machine.getHourlyRate().doubleValue() * setupMinutes / 60.0;
                }
                previousClass = Objects.equals(previousSlot, currentSlot)
                        ? Objects.equals(previousClass, nextClass) ? previousClass : null : nextClass;
                previousSlot = currentSlot;
            }
        }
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
                .filter(event -> event.getStatus() == eu.isygoit.enums.ProductionEventStatus.APPLIED)
                .filter(event -> event.getMachineId() != null && event.getStartsAt() != null
                        && event.getEndsAt() != null && (event.getType() == ProductionEventType.MACHINE_BREAKDOWN
                        || event.getType() == ProductionEventType.UNEXPECTED_MAINTENANCE))
                .toList();
        List<MachineUnavailability> persistedUnavailability = machineUnavailabilities == null ? List.of()
                : machineUnavailabilities.findByTenantIgnoreCaseOrderByStartsAtAsc(tenant).stream()
                .filter(value -> value.getMachine() != null && value.getMachine().getSite() != null
                        && Objects.equals(value.getMachine().getSite().getId(), data.schedule().getSite().getId())
                        && value.getStartsAt() != null && value.getEndsAt() != null)
                .toList();
        List<ScheduleProductionMachineSlotDto> rows = new ArrayList<>();
        double usedCapacity = 0;
        double availableCapacity = 0;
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
                    List<MachineUnavailability> savedUnavailability = persistedUnavailability.stream()
                            .filter(value -> value.getMachine() != null
                                    && Objects.equals(value.getMachine().getId(), machine.getId())
                                    && overlaps(value, slotDate, shift))
                            .toList();
                    String status = events.stream().anyMatch(value ->
                            value.getType() == ProductionEventType.MACHINE_BREAKDOWN) ? "BREAKDOWN"
                            : savedUnavailability.stream().anyMatch(value ->
                            value.getType() == eu.isygoit.enums.MachineUnavailabilityType.BREAKDOWN) ? "BREAKDOWN"
                            : events.isEmpty() && savedUnavailability.isEmpty()
                            ? (slotRuns.isEmpty() ? "AVAILABLE" : "IN_USE") : "MAINTENANCE";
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

    private ScheduleDependencyGraphDto graph(Data data, ProductionModelDto model) {
        // Target and planned quantities of the whole schedule horizon, as computed with the result.
        Map<Long, ScheduleProductionLineMetricDto> metrics = data.metrics() == null
                || data.metrics().productionLines() == null ? Map.of()
                : data.metrics().productionLines().stream().filter(value -> value.lineId() != null)
                .collect(Collectors.toMap(ScheduleProductionLineMetricDto::lineId, value -> value,
                        (left, right) -> left));
        List<ProductionLineDto> lines = model.getLines() == null ? List.of() : model.getLines();
        Set<Long> scheduledLines = data.runs().stream().map(ScheduleLineRun::getLineId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Long> blockedLines = data.findings().stream()
                .filter(value -> "ProductionLine".equals(value.getObjectType())
                        && value.getCode() != null && value.getCode().contains("DEPENDENCY"))
                .map(value -> parseId(value.getObjectId())).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, Integer> depths = graphDepths(lines);
        List<ScheduleDependencyGraphDto.Node> nodes = lines.stream()
                .map(line -> {
                    ProjectDto project = line.getProject();
                    return new ScheduleDependencyGraphDto.Node(line.getId(), line.getCode(), line.getName(),
                            project == null ? null : project.getId(), project == null ? null : project.getName(),
                            project == null ? null : project.getColor(), depths.getOrDefault(line.getId(), 0),
                            scheduledLines.contains(line.getId()), blockedLines.contains(line.getId()),
                            metrics.containsKey(line.getId()) ? metrics.get(line.getId()).targetQuantity() : null,
                            metrics.containsKey(line.getId()) ? metrics.get(line.getId()).plannedQuantity() : null,
                            actualQuantity(model, line.getId(), data.schedule().getStartDate(),
                                    data.schedule().getEndDate().plusDays(1)),
                            line.getUnit());
                })
                .sorted(Comparator.comparingInt((ScheduleDependencyGraphDto.Node node) -> node.depth())
                        .thenComparing(ScheduleDependencyGraphDto.Node::lineCode,
                                Comparator.nullsLast(String::compareTo))).toList();
        List<ScheduleDependencyGraphDto.Edge> edges = new ArrayList<>();
        for (ProductionLineDto downstream : lines) {
            if (downstream.getDependencies() == null) {
                continue;
            }
            for (LineDependencyDto dependency : downstream.getDependencies()) {
                if (dependency == null || dependency.getUpstreamLineId() == null) {
                    continue;
                }
                boolean violated = blockedLines.contains(downstream.getId())
                        || (dependency.getType() == LineDependencyType.CONDITIONAL
                        && !Boolean.TRUE.equals(dependency.getConditionSatisfied()));
                edges.add(new ScheduleDependencyGraphDto.Edge(dependency.getUpstreamLineId(), downstream.getId(),
                        dependency.getType() == null ? "UNKNOWN" : dependency.getType().name(),
                        dependencyLabel(dependency), violated,
                        dependency.getType() == LineDependencyType.CONDITIONAL,
                        Boolean.TRUE.equals(dependency.getConditionSatisfied())));
            }
        }
        return new ScheduleDependencyGraphDto(nodes, edges);
    }

    private Map<Long, Integer> graphDepths(List<ProductionLineDto> lines) {
        Map<Long, Integer> depths = new HashMap<>();
        Map<Long, Integer> indegrees = new HashMap<>();
        Map<Long, List<Long>> children = new HashMap<>();
        Set<Long> lineIds = lines.stream().map(ProductionLineDto::getId).filter(Objects::nonNull)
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
                    .map(LineDependencyDto::getUpstreamLineId).filter(lineIds::contains).forEach(upstream -> {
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

    private static boolean overlaps(MachineUnavailability unavailability, LocalDate date, ShiftTemplate shift) {
        LocalDateTime shiftStart = date.atTime(shift.getStartTime());
        LocalDateTime shiftEnd = date.atTime(shift.getEndTime());
        if (!shift.getEndTime().isAfter(shift.getStartTime())) {
            shiftEnd = shiftEnd.plusDays(1);
        }
        return unavailability.getStartsAt().isBefore(shiftEnd) && unavailability.getEndsAt().isAfter(shiftStart);
    }

    static int paidMinutes(ScheduleAssignment assignment) {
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

    private static String dependencyLabel(LineDependencyDto dependency) {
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
        private double workCost;
        private double machineCost;
        private double setupCost;
        private double materialCost;

        private ProjectAccumulator(Long id, String name) {
            this.id = id;
            this.name = name;
        }

        private ScheduleProductionProjectDto toDto() {
            long progressTarget = target > 0 ? target : orderTarget;
            return new ScheduleProductionProjectDto(id, name, priority, planned, progressTarget,
                    percent(planned, progressTarget), lateOrders, workCost, machineCost, setupCost, materialCost,
                    workCost + machineCost + setupCost + materialCost);
        }
    }
}
