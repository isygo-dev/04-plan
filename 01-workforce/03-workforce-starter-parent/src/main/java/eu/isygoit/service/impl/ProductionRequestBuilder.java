package eu.isygoit.service.impl;

import eu.isygoit.dto.request.*;
import eu.isygoit.enums.IEnumEnforcement;
import eu.isygoit.enums.ProductionEventStatus;
import eu.isygoit.enums.ProductionEventType;
import eu.isygoit.model.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import java.util.stream.Collectors;
import eu.isygoit.enums.LineDependencyType;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.data.MaterialDto;
import eu.isygoit.dto.data.ProductionOrderDto;
import eu.isygoit.dto.data.LineDependencyDto;
import eu.isygoit.dto.data.ProductionActualDto;
import eu.isygoit.dto.data.LineNeedMachineDto;
import eu.isygoit.dto.data.LineMachineNeedDto;
import eu.isygoit.dto.data.LineMaterialFlowDto;
import eu.isygoit.dto.data.MaterialDeliveryDto;
import eu.isygoit.enums.LineMaterialDirection;
import eu.isygoit.enums.MaterialDeliveryStatus;
import eu.isygoit.enums.ProductionPriority;
import eu.isygoit.enums.ShiftCategory;
import eu.isygoit.enums.TargetPeriod;

/**
 * Adds the production lines of the APS service to a Plan Core request (production plan, lot L3). For every production
 * line and every shift of the schedule where the line can run, it creates an optional <b>run</b> task that holds the
 * machines of the line and optional <b>operator</b> tasks that hold the employees and their team, plus an optional
 * required supervisor task; the generic {@code same_presence} constraint selects a run only together with all its
 * staff. Dependencies between lines become precedences between runs, production targets and customer orders become
 * relaxable {@code cumulative_target} constraints, and the solver is asked to maximise the value of the selected runs.
 * <p>
 * Line operators use the classic machine-need eligibility rules. Supervisors must also have an active contract, the
 * required skill level for the full shift and mandatory availability. Everything that cannot be planned is reported
 * as a warning code that the preflight turns into a finding.
 * Not thread-safe: one instance builds one request.
 */
final class ProductionRequestBuilder {

    /**
     * Everything the builder reads, and the collections of the request it appends to.
     */
    record Input(Schedule schedule, ProductionModelDto model, ZoneId zone, Horizon horizon, Instant horizonEnd,
                 List<Employee> employees, Map<Long, String> employeeResourceIds, List<Team> teams,
                 List<EmployeeContract> contracts, List<EmployeeAvailability> availabilities,
                 List<EmployeeAvailabilityBlock> blocks, List<WorkforceCalendarEntry> calendarEntries,
                 List<EmployeePreference> preferences, List<MachineShiftRequirement> requirements,
                 List<Resource> resources, List<Task> tasks, Set<String> taskIds, List<Constraint> constraints,
                 List<Objective> objectives, List<String> warnings,
                 List<Map<String, String>> forbiddenTeamEmployeePairs, Set<String> addedTeamResourceIds,
                 List<ProductionEvent> productionEvents, List<ScheduleMaterialReservation> materialReservations,
                 List<MachineUnavailability> machineUnavailabilities, List<SetupMatrix> setupMatrices,
                 PlanningRequestBuilder.ReoptimizationScope reoptimizationScope) {
    }

    private record Slot(int index, LocalDate day, ShiftTemplate shift, Instant start, Instant end, int ticks,
                        LocalDate lastDate) {
    }

    private record NeedPlan(int index, LineMachineNeedDto need, List<Long> machineIds,
                            Map<Long, Machine> machines, MachineShiftRequirement profile, int operators,
                            List<String> employeeIds, List<Team> validTeams) {
    }

    private record StaffingKey(LocalDate day, Long shiftId, Set<Long> machineIds) {
    }

    private record Staffing(List<Team> validTeams, List<String> employeeIds) {
    }

    /**
     * One builder serves one build, so the cache never outlives its input. The requirement profile is compared by
     * identity: entity equality would walk its relations.
     */
    private final Map<MachineShiftRequirement, Map<StaffingKey, Staffing>> staffingCache = new IdentityHashMap<>();

    private Staffing staffing(Input in, Slot slot, MachineShiftRequirement profile, Set<Long> needCandidates) {
        List<Team> validTeams = in.teams().stream()
                .filter(team -> helpers.teamHasEligibleMember(team, in.employees(), slot.day(), slot.lastDate(),
                        in.contracts(), profile, slot.start(), slot.end(), in.zone(),
                        in.availabilities(), in.blocks()))
                .toList();
        List<String> eligible = in.employees().stream()
                .filter(employee -> !forbidsAny(employee, needCandidates))
                .filter(employee -> helpers.eligibleForShift(employee, slot.day(), slot.lastDate(),
                        in.contracts()))
                .filter(employee -> helpers.qualifies(employee, profile, slot.start(), slot.end(), in.zone()))
                .filter(employee -> EmployeeAvailabilityPolicy.mandatoryAvailabilityCovers(employee, slot.start(),
                        slot.end(), in.availabilities(), in.blocks(), in.zone()))
                .filter(employee -> validTeams.stream().anyMatch(team -> helpers.isTeamMemberForShift(team,
                        employee, slot.day(), slot.lastDate())))
                .map(employee -> in.employeeResourceIds().get(employee.getId()))
                .filter(Objects::nonNull).toList();
        return new Staffing(validTeams, eligible);
    }

    private Plan plan(Input in, ProductionLineDto line, Slot slot, long quantity) {
        if (lineUnavailable(in, line.getId(), slot)) {
            once(in, "LINE_EVENT_UNAVAILABLE:" + line.getId() + ":" + slot.day());
            return null;
        }
        List<NeedPlan> needPlans = new ArrayList<>();
        int index = 0;
        for (LineMachineNeedDto need : line.getMachineNeeds()) {
            index++;
            List<Long> candidateIds = new ArrayList<>();
            Map<Long, Machine> machines = new HashMap<>();
            MachineShiftRequirement profile = null;
            for (LineNeedMachineDto row : line.getNeedMachines() == null ? List.<LineNeedMachineDto>of()
                    : line.getNeedMachines()) {
                if (row.getNeedLabel() == null || !row.getNeedLabel().equalsIgnoreCase(need.getLabel())
                        || candidateIds.contains(row.getMachineId())) {
                    continue;
                }
                if (in.reoptimizationScope() != null && in.reoptimizationScope().machineId() != null
                        && !in.reoptimizationScope().existingProductionRunIds().contains(
                        ProductionTaskIds.runId(line.getId(), slot.day(), slot.shift().getId()))
                        && !Objects.equals(row.getMachineId(), in.reoptimizationScope().machineId())) {
                    continue;
                }
                MachineShiftRequirement requirement = requirementFor(in, row.getMachineId(), slot);
                if (requirement == null || machineUnavailable(in, row.getMachineId(), slot)) {
                    continue;
                }
                if (profile != null && !sameProfile(profile, requirement)) {
                    once(in, "ALTERNATIVE_MACHINES_PROFILE_MISMATCH:" + line.getId() + ":" + need.getLabel());
                    return null;
                }
                profile = profile == null ? requirement : profile;
                candidateIds.add(row.getMachineId());
                machines.put(row.getMachineId(), requirement.getMachine());
            }
            if (profile == null || need.getMachineCount() == null || candidateIds.size() < need.getMachineCount()) {
                once(in, "LINE_SHIFT_NOT_OPERABLE:" + line.getId() + ":" + slot.day() + ":" + slot.shift().getId());
                return null;
            }
            int operators = profile.getOperatorCount() * need.getMachineCount();
            MachineShiftRequirement operatorProfile = profile;
            // Operators are bound to a machine only at import time, so an employee forbidden on any candidate
            // machine of the need is excluded from the whole need.
            Set<Long> needCandidates = Set.copyOf(candidateIds);
            Staffing staffing = staffingCache.computeIfAbsent(operatorProfile, key -> new HashMap<>())
                    .computeIfAbsent(new StaffingKey(slot.day(), slot.shift().getId(), needCandidates),
                            key -> staffing(in, slot, operatorProfile, needCandidates));
            List<Team> validTeams = staffing.validTeams();
            List<String> eligible = staffing.employeeIds();
            if (validTeams.isEmpty() || eligible.size() < operators) {
                long qualifiedTeamMembers = in.employees().stream()
                        .filter(employee -> !forbidsAny(employee, needCandidates))
                        .filter(employee -> helpers.eligibleForShift(employee, slot.day(), slot.lastDate(),
                                in.contracts()))
                        .filter(employee -> helpers.qualifies(employee, operatorProfile, slot.start(),
                                slot.end(), in.zone()))
                        .filter(employee -> in.teams().stream().anyMatch(team ->
                                helpers.isTeamMemberForShift(team, employee, slot.day(), slot.lastDate())))
                        .map(Employee::getId).distinct().count();
                String warningCode = qualifiedTeamMembers >= operators && eligible.size() < operators
                        ? "LINE_STAFF_ABSENT" : "LINE_NO_QUALIFIED_OPERATOR";
                once(in, warningCode + ":" + line.getId() + ":" + slot.day() + ":"
                        + slot.shift().getId() + ":" + need.getLabel());
                return null;
            }
            needPlans.add(new NeedPlan(index, need, List.copyOf(candidateIds), machines, profile, operators,
                    eligible, validTeams));
        }
        List<String> supervisorEmployeeIds = List.of();
        if (line.getSupervisorSkillId() != null) {
            Integer minimumLevel = line.getSupervisorMinLevel();
            if (minimumLevel == null || minimumLevel < 1 || minimumLevel > 5) {
                once(in, "LINE_NO_QUALIFIED_OPERATOR:" + line.getId() + ":" + slot.day() + ":"
                        + slot.shift().getId() + ":SUPERVISOR");
                return null;
            }
            supervisorEmployeeIds = in.employees().stream()
                    .filter(employee -> helpers.eligibleForShift(employee, slot.day(), slot.lastDate(),
                            in.contracts()))
                    .filter(employee -> helpers.hasSkill(employee, line.getSupervisorSkillId(), minimumLevel,
                            slot.day(), slot.lastDate()))
                    .filter(employee -> EmployeeAvailabilityPolicy.mandatoryAvailabilityCovers(employee, slot.start(),
                            slot.end(), in.availabilities(), in.blocks(), in.zone()))
                    .map(employee -> in.employeeResourceIds().get(employee.getId()))
                    .filter(Objects::nonNull).distinct().sorted().toList();
            if (supervisorEmployeeIds.isEmpty()) {
                long qualifiedSupervisors = in.employees().stream()
                        .filter(employee -> helpers.eligibleForShift(employee, slot.day(), slot.lastDate(),
                                in.contracts()))
                        .filter(employee -> helpers.hasSkill(employee, line.getSupervisorSkillId(), minimumLevel,
                                slot.day(), slot.lastDate()))
                        .map(Employee::getId).distinct().count();
                String warningCode = qualifiedSupervisors > 0
                        ? "LINE_STAFF_ABSENT" : "LINE_NO_QUALIFIED_OPERATOR";
                once(in, warningCode + ":" + line.getId() + ":" + slot.day() + ":"
                        + slot.shift().getId() + ":SUPERVISOR");
                return null;
            }
        }
        int setupTicks = maximumIncomingSetupTicks(in, line.getSetupClass());
        int durationTicks = slot.ticks() - setupTicks;
        if (durationTicks <= 0) {
            once(in, "SETUP_EXCEEDS_SHIFT:" + line.getId() + ":" + slot.day() + ":" + slot.shift().getId());
            return null;
        }
        long adjustedQuantity = java.math.BigDecimal.valueOf(quantity)
                .multiply(java.math.BigDecimal.valueOf(durationTicks))
                .divide(java.math.BigDecimal.valueOf(slot.ticks()), 0, java.math.RoundingMode.DOWN)
                .longValueExact();
        if (adjustedQuantity <= 0) {
            once(in, "SETUP_LEAVES_NO_OUTPUT:" + line.getId() + ":" + slot.day() + ":" + slot.shift().getId());
            return null;
        }
        return new Plan(line, slot, needPlans, supervisorEmployeeIds, adjustedQuantity, durationTicks);
    }

    private final PlanningRequestBuilder helpers;
    private final Set<String> reported = new HashSet<>();
    private final Set<Long> machineResourcesAdded = new HashSet<>();
    /** Slots already produced (an actual exists) for which no run is planned again, by line. */
    private final Map<Long, Set<Integer>> doneSlots = new HashMap<>();

    ProductionRequestBuilder(PlanningRequestBuilder helpers) {
        this.helpers = helpers;
    }

    /**
     * @return the ids of the Workforce machines that belong to the active production lines of the schedule site
     */
    static Set<Long> chainMachineIds(ProductionModelDto model, Long siteId) {
        Set<Long> ids = new TreeSet<>();
        if (model == null || model.getLines() == null) {
            return ids;
        }
        for (ProductionLineDto line : model.getLines()) {
            if (isActiveLineOfSite(line, siteId) && line.getNeedMachines() != null) {
                line.getNeedMachines().forEach(machine -> {
                    if (machine.getMachineId() != null) {
                        ids.add(machine.getMachineId());
                    }
                });
            }
        }
        return ids;
    }

    private static boolean isActiveLineOfSite(ProductionLineDto line, Long siteId) {
        return line != null && Boolean.TRUE.equals(line.getActive()) && line.getId() != null
                && Objects.equals(line.getSiteId(), siteId);
    }

    void build(Input in) {
        Schedule schedule = in.schedule();
        List<ProductionLineDto> lines = in.model().getLines().stream()
                .filter(line -> isActiveLineOfSite(line, schedule.getSite().getId()))
                .sorted(Comparator.comparing(ProductionLineDto::getId)).toList();
        if (lines.isEmpty()) {
            emitStockBalanceConstraints(in, Map.of());
            return;
        }
        Map<Long, ProductionLineDto> linesById = new HashMap<>();
        lines.forEach(line -> linesById.put(line.getId(), line));
        Set<Long> machineIds = chainMachineIds(in.model(), schedule.getSite().getId());
        Map<Long, ShiftTemplate> shifts = new TreeMap<>();
        for (MachineShiftRequirement requirement : in.requirements()) {
            if (requirement.getMachine() != null && machineIds.contains(requirement.getMachine().getId())
                    && requirement.getShiftTemplate() != null
                    && Boolean.TRUE.equals(requirement.getShiftTemplate().getActive())) {
                shifts.putIfAbsent(requirement.getShiftTemplate().getId(), requirement.getShiftTemplate());
            }
        }
        List<Slot> slots = slots(in, shifts.values());
        Map<Long, TreeMap<Integer, Plan>> plans = new HashMap<>();
        Set<String> producedRunIds = producedRunIds(in.model());
        for (ProductionLineDto line : lines) {
            long quantity = guaranteedQuantity(line);
            if (quantity <= 0) {
                once(in, "LINE_ZERO_OUTPUT:" + line.getId());
                continue;
            }
            if (line.getMachineNeeds() == null || line.getMachineNeeds().isEmpty()) {
                once(in, "LINE_WITHOUT_MACHINE_NEED:" + line.getId());
                continue;
            }
            Set<Long> allowed = line.getAllowedShifts() == null ? Set.of() : line.getAllowedShifts().stream()
                    .map(shift -> shift.getShiftTemplateId()).collect(Collectors.toSet());
            for (Slot slot : slots) {
                if (!allowed.isEmpty() && !allowed.contains(slot.shift().getId())) {
                    continue;
                }
                String runTaskId = ProductionTaskIds.runId(line.getId(), slot.day(), slot.shift().getId());
                boolean selectedMachineCandidate = in.reoptimizationScope() == null
                        || in.reoptimizationScope().machineId() == null
                        || line.getNeedMachines() != null && line.getNeedMachines().stream()
                        .filter(Objects::nonNull)
                        .anyMatch(need -> Objects.equals(need.getMachineId(),
                                in.reoptimizationScope().machineId()));
                if (in.reoptimizationScope() != null
                        && !in.reoptimizationScope().allowsProductionRun(runTaskId, slot.day(), line.getId(),
                        line.getProject() == null ? null : line.getProject().getId(), selectedMachineCandidate)) {
                    continue;
                }
                if (producedRunIds.contains(runTaskId) && (in.reoptimizationScope() == null
                        || !in.reoptimizationScope().existingProductionRunIds().contains(runTaskId))) {
                    doneSlots.computeIfAbsent(line.getId(), id -> new HashSet<>()).add(slot.index());
                    continue;
                }
                Plan plan = plan(in, line, slot, quantity);
                if (plan != null) {
                    plans.computeIfAbsent(line.getId(), id -> new TreeMap<>()).put(slot.index(), plan);
                }
            }
        }
        prune(in, plans, linesById);
        emit(in, lines, linesById, slots, plans);
    }

    /**
     * @return the run ids of the shifts for which APS already reports an actual production
     */
    static Set<String> producedRunIds(ProductionModelDto model) {
        if (model == null || model.getActuals() == null) {
            return Set.of();
        }
        return model.getActuals().stream()
                .filter(actual -> actual != null && actual.getLineId() != null && actual.getWorkDate() != null
                        && actual.getShiftTemplateId() != null)
                .map(actual -> ProductionTaskIds.runId(actual.getLineId(), actual.getWorkDate(),
                        actual.getShiftTemplateId()))
                .collect(Collectors.toSet());
    }

    static boolean hasPeriodicTarget(ProductionLineDto line) {
        return line.getTargetQuantity() != null && line.getTargetPeriod() != null;
    }

    private static boolean forbidsAny(Employee employee, Collection<Long> machineIds) {
        return employee.getForbiddenMachineIds() != null
                && employee.getForbiddenMachineIds().stream().anyMatch(machineIds::contains);
    }

    // ------------------------------------------------------------------ slots and plans

    private List<Slot> slots(Input in, java.util.Collection<ShiftTemplate> shifts) {
        List<ShiftTemplate> ordered = shifts.stream().sorted(Comparator.comparing(ShiftTemplate::getStartTime)
                .thenComparing(ShiftTemplate::getId)).toList();
        List<Slot> slots = new ArrayList<>();
        for (LocalDate day = in.schedule().getStartDate(); !day.isAfter(in.schedule().getEndDate());
             day = day.plusDays(1)) {
            if (helpers.isClosed(day, in.schedule(), in.calendarEntries())) {
                continue;
            }
            for (ShiftTemplate shift : ordered) {
                Instant start = day.atTime(shift.getStartTime()).atZone(in.zone()).toInstant();
                LocalDate endDay = shift.getEndTime().isAfter(shift.getStartTime()) ? day : day.plusDays(1);
                Instant end = endDay.atTime(shift.getEndTime()).atZone(in.zone()).toInstant();
                long ticks = ChronoUnit.SECONDS.between(start, end) / 60;
                if (ticks <= 0 || !in.horizon().isAligned(start) || !in.horizon().isAligned(end)
                        || end.isAfter(in.horizonEnd())) {
                    once(in, "SHIFT_TIME_NOT_REPRESENTABLE:" + shift.getId());
                    continue;
                }
                slots.add(new Slot(slots.size(), day, shift, start, end, (int) ticks,
                        end.minusNanos(1).atZone(in.zone()).toLocalDate()));
            }
        }
        return slots;
    }

    /**
     * Guaranteed quantity used by the solver for one run: nominal output, reduced by the slowest compatible machine
     * and by the yield. The imported planned quantity is recalculated from the machines actually chosen.
     */
    static long guaranteedQuantity(ProductionLineDto line) {
        if (line.getRatePerShift() == null || line.getRatePerShift() < 1) {
            return 0;
        }
        int slowest = slowestSpeedPercent(line);
        int yield = line.getYieldPercent() == null ? 100 : line.getYieldPercent();
        return (long) Math.floor(line.getRatePerShift() * (slowest / 100.0) * (yield / 100.0));
    }

    private void emitRun(Input in, Plan plan, Map<Long, TreeMap<Integer, Plan>> plans, List<Slot> slots,
                         int operatorsAtSlot) {
        Schedule schedule = in.schedule();
        ProductionLineDto line = plan.line();
        Slot slot = plan.slot();
        Long shiftId = slot.shift().getId();
        String runId = ProductionTaskIds.runId(line.getId(), slot.day(), shiftId);
        if (!in.taskIds().add(runId)) {
            throw new IllegalStateException("Duplicate deterministic production task id.");
        }
        List<ResourceRequirement> runRequirements = new ArrayList<>();
        for (NeedPlan need : plan.needs()) {
            List<String> machineResources = new ArrayList<>();
            for (Long machineId : need.machineIds()) {
                machineResources.add(ensureMachineResource(in, machineId, need.machines().get(machineId)));
            }
            runRequirements.add(new ResourceRequirement(ProductionTaskIds.machineRole(need.index()),
                    new ResourceSelector(machineResources, null, null, null, null, null),
                    need.need().getMachineCount(), 1));
        }
        List<PrecedenceRef> predecessors = new ArrayList<>();
        if (line.getDependencies() != null) {
            for (LineDependencyDto dependency : line.getDependencies()) {
                int offset = switch (dependency.getType()) {
                    case SIMULTANEOUS -> 0;
                    case TEMPORAL -> dependency.getShiftOffset() == null ? 1 : dependency.getShiftOffset();
                    default -> -1;
                };
                if (offset < 0) {
                    continue;
                }
                Plan upstream = plans.getOrDefault(dependency.getUpstreamLineId(), new TreeMap<>())
                        .get(slot.index() - offset);
                if (upstream == null) {
                    continue;
                }
                long lag = ChronoUnit.SECONDS.between(upstream.slot().start(), slot.start()) / 60;
                predecessors.add(new PrecedenceRef(ProductionTaskIds.runId(upstream.line().getId(),
                        upstream.slot().day(), upstream.slot().shift().getId()),
                        PrecedenceRef.Type.START_START, (int) lag, null, PrecedenceRef.Presence.IMPLIES));
            }
        }
        Set<String> runTags = new TreeSet<>(Set.of(ProductionTaskIds.lineTag(line.getId()), runId,
                ProductionTaskIds.outputTag(line.getId(), plan.quantity())));
        if (line.getProject() != null && line.getProject().getId() != null) {
            runTags.add(ProductionTaskIds.projectTag(line.getProject().getId()));
        }
        Map<String, Object> attributes = new LinkedHashMap<>();
        attributes.put("kind", "RUN");
        attributes.put("lineId", line.getId());
        attributes.put("lineCode", line.getCode() == null ? "" : line.getCode());
        attributes.put("lineName", line.getName() == null ? "" : line.getName());
        attributes.put("projectId", line.getProject() == null ? 0L : line.getProject().getId());
        attributes.put("workDate", slot.day().toString());
        attributes.put("shiftTemplateId", shiftId);
        attributes.put("guaranteedQuantity", plan.quantity());
        attributes.put("operatorsPerRun", plan.needs().stream().mapToInt(NeedPlan::operators).sum()
                + (line.getSupervisorSkillId() == null ? 0 : 1));
        long prize = plan.quantity() * helpers.planning().getRunPrize().of(priorityOf(line));
        in.tasks().add(new Task(runId, "line-run", line.getName(), plan.durationTicks(), null, 1,
                helpers.planning().getRunPrize().of(priorityOf(line)), false, prize, runRequirements, slot.start(), slot.end(),
                productionDueDate(in, line), null,
                null, predecessors, PlanningRequestBuilder.normalizeSetupClass(line.getSetupClass()), runTags,
                preferredMachinePreferences(in, plan), attributes, List.of()));

        List<TaskBreak> breaks = PlanningRequestBuilder.taskBreaks(schedule, slot.shift());
        if (line.getSupervisorSkillId() != null) {
            String supervisorId = ProductionTaskIds.supervisorId(line.getId(), slot.day(), shiftId);
            if (!in.taskIds().add(supervisorId)) {
                throw new IllegalStateException("Duplicate deterministic production task id.");
            }
            Map<String, Object> supervisorAttributes = new LinkedHashMap<>();
            supervisorAttributes.put("kind", "SUPERVISOR");
            supervisorAttributes.put("runId", runId);
            supervisorAttributes.put("lineId", line.getId());
            supervisorAttributes.put("skillId", line.getSupervisorSkillId());
            supervisorAttributes.put("minimumLevel", line.getSupervisorMinLevel());
            supervisorAttributes.put("workDate", slot.day().toString());
            supervisorAttributes.put("shiftTemplateId", shiftId);
            in.tasks().add(new Task(supervisorId, "line-supervisor", null, slot.ticks(), null, 1, 0,
                    false, 0L,
                    List.of(new ResourceRequirement("employee",
                            new ResourceSelector(plan.supervisorEmployeeIds(), null, null, null, null, null), 1, 1)),
                    slot.start(), slot.end(), null, null, null, null, null, staffTags(slot, runId),
                    preferences(in, plan.supervisorEmployeeIds(), slot), supervisorAttributes, breaks));
        }
        for (NeedPlan need : plan.needs()) {
            List<String> teamIds = new ArrayList<>();
            for (Team team : need.validTeams()) {
                teamIds.add(ensureTeamResource(in, team, slot, operatorsAtSlot));
            }
            for (int ordinal = 0; ordinal < need.operators(); ordinal++) {
                String operatorId = ProductionTaskIds.operatorId(line.getId(), need.index(), slot.day(), shiftId,
                        ordinal);
                if (!in.taskIds().add(operatorId)) {
                    throw new IllegalStateException("Duplicate deterministic production task id.");
                }
                List<Preference> preferences = preferences(in, need.employeeIds(), slot);
                Map<String, Object> operatorAttributes = new LinkedHashMap<>();
                operatorAttributes.put("kind", "OPERATOR");
                operatorAttributes.put("runId", runId);
                operatorAttributes.put("lineId", line.getId());
                operatorAttributes.put("needIndex", need.index());
                operatorAttributes.put("operatorsPerMachine", need.profile().getOperatorCount());
                operatorAttributes.put("workDate", slot.day().toString());
                operatorAttributes.put("shiftTemplateId", shiftId);
                operatorAttributes.put("ordinal", ordinal);
                in.tasks().add(new Task(operatorId, "line-operator", null, slot.ticks(), null, 1, 0, false, 0L,
                        List.of(new ResourceRequirement("employee",
                                        new ResourceSelector(need.employeeIds(), null, null, null, null, null), 1, 1),
                                new ResourceRequirement("team",
                                        new ResourceSelector(teamIds, null, null, null, null, null), 1, 1)),
                        slot.start(), slot.end(), null, null, null, null, null, staffTags(slot, runId), preferences,
                        operatorAttributes, breaks));
            }
        }
    }

    /** Tags of an operator or supervisor task; the night tag puts it under the night shift rule. */
    private static Set<String> staffTags(Slot slot, String runId) {
        return slot.shift().getCategory() == ShiftCategory.NIGHT
                ? Set.of(runId, PlanningRequestBuilder.NIGHT_TASK_TAG) : Set.of(runId);
    }

    private static int maximumIncomingSetupTicks(Input in, String setupClass) {
        String target = PlanningRequestBuilder.normalizeSetupClass(setupClass);
        if (target == null) {
            return 0;
        }
        return in.setupMatrices().stream().flatMap(matrix -> matrix.entries().stream())
                .filter(entry -> target.equals(PlanningRequestBuilder.normalizeSetupClass(entry.to())))
                .mapToInt(SetupEntry::ticks).max().orElse(0);
    }

    private boolean machineUnavailable(Input in, Long machineId, Slot slot) {
        if (in.productionEvents() == null) {
            return false;
        }
        return in.productionEvents().stream()
                .filter(event -> event.getType() == ProductionEventType.MACHINE_BREAKDOWN
                        || event.getType() == ProductionEventType.UNEXPECTED_MAINTENANCE)
                .filter(event -> event.getStatus() == ProductionEventStatus.APPLIED)
                .filter(event -> Objects.equals(event.getMachineId(), machineId)
                        && event.getStartsAt() != null && event.getEndsAt() != null)
                .anyMatch(event -> overlaps(event, slot, in.zone()));
    }

    private boolean lineUnavailable(Input in, Long lineId, Slot slot) {
        if (in.productionEvents() == null) {
            return false;
        }
        return in.productionEvents().stream()
                .filter(event -> event.getType() == ProductionEventType.SUPPLIER_DELAY
                        && event.getStatus() == ProductionEventStatus.APPLIED)
                .filter(event -> Objects.equals(event.getLineId(), lineId)
                        && event.getStartsAt() != null && event.getEndsAt() != null)
                .anyMatch(event -> overlaps(event, slot, in.zone()));
    }

    private static boolean overlaps(ProductionEvent event, Slot slot, java.time.ZoneId zone) {
        Instant starts = event.getStartsAt().atZone(zone).toInstant();
        Instant ends = event.getEndsAt().atZone(zone).toInstant();
        return starts.isBefore(slot.end()) && ends.isAfter(slot.start());
    }

    private MachineShiftRequirement requirementFor(Input in, Long machineId, Slot slot) {
        for (MachineShiftRequirement requirement : in.requirements()) {
            if (!Boolean.TRUE.equals(requirement.getActive()) || requirement.getMachine() == null
                    || !Objects.equals(requirement.getMachine().getId(), machineId)
                    || requirement.getShiftTemplate() == null
                    || !Objects.equals(requirement.getShiftTemplate().getId(), slot.shift().getId())
                    || requirement.getOperatorCount() == null) {
                continue;
            }
            if (requirement.getStartDate() != null && slot.day().isBefore(requirement.getStartDate())
                    || requirement.getEndDate() != null && slot.day().isAfter(requirement.getEndDate())) {
                continue;
            }
            if (helpers.matchesDay(requirement.getDayType(), slot.day().getDayOfWeek())) {
                return requirement;
            }
        }
        return null;
    }

    private static boolean sameProfile(MachineShiftRequirement left, MachineShiftRequirement right) {
        return Objects.equals(left.getOperatorCount(), right.getOperatorCount())
                && skillSignature(left).equals(skillSignature(right))
                && qualificationSignature(left).equals(qualificationSignature(right));
    }

    private static Set<String> skillSignature(MachineShiftRequirement requirement) {
        Set<String> result = new TreeSet<>();
        if (requirement.getSkillNeeds() != null) {
            for (CoverageSkillNeed need : requirement.getSkillNeeds()) {
                if (need != null && need.getSkill() != null) {
                    result.add(need.getSkill().getId() + ":" + need.getMinimumLevel());
                }
            }
        }
        return result;
    }

    private static Set<Long> qualificationSignature(MachineShiftRequirement requirement) {
        Set<Long> result = new TreeSet<>();
        if (requirement.getQualificationNeeds() != null) {
            for (MachineQualificationNeed need : requirement.getQualificationNeeds()) {
                if (need != null && need.getQualification() != null) {
                    result.add(need.getQualification().getId());
                }
            }
        }
        return result;
    }

    /**
     * Removes the runs whose dependencies cannot hold, until nothing changes: the upstream run must exist in the same
     * shift (simultaneous) or the given number of shifts earlier (delayed); a conditional dependency is open only when
     * its condition is satisfied; quantity requirements are enforced by the stock-balance constraint emitted after
     * candidate runs are built.
     */
    private void prune(Input in, Map<Long, TreeMap<Integer, Plan>> plans, Map<Long, ProductionLineDto> linesById) {
        boolean changed;
        do {
            changed = false;
            for (ProductionLineDto line : linesById.values()) {
                TreeMap<Integer, Plan> own = plans.get(line.getId());
                if (own == null || line.getDependencies() == null || line.getDependencies().isEmpty()) {
                    continue;
                }
                for (Integer index : new ArrayList<>(own.keySet())) {
                    if (!dependenciesHold(in, line, index, plans, linesById)) {
                        own.remove(index);
                        changed = true;
                    }
                }
            }
        } while (changed);
    }

    private boolean dependenciesHold(Input in, ProductionLineDto line, int index,
                                     Map<Long, TreeMap<Integer, Plan>> plans,
                                     Map<Long, ProductionLineDto> linesById) {
        for (LineDependencyDto dependency : line.getDependencies()) {
            if (dependency.getType() == null) {
                return false;
            }
            if (!linesById.containsKey(dependency.getUpstreamLineId())) {
                once(in, "DEPENDENCY_ON_INACTIVE_LINE:" + line.getId());
                return false;
            }
            TreeMap<Integer, Plan> upstream = plans.getOrDefault(dependency.getUpstreamLineId(), new TreeMap<>());
            switch (dependency.getType()) {
                case SIMULTANEOUS -> {
                    if (!upstream.containsKey(index) && !isDone(dependency.getUpstreamLineId(), index)) {
                        return false;
                    }
                }
                case TEMPORAL -> {
                    int target = index - (dependency.getShiftOffset() == null ? 1 : dependency.getShiftOffset());
                    if (target < 0 || !upstream.containsKey(target)
                            && !isDone(dependency.getUpstreamLineId(), target)) {
                        return false;
                    }
                }
                case CONDITIONAL -> {
                    if (!Boolean.TRUE.equals(dependency.getConditionSatisfied())) {
                        return false;
                    }
                }
                case QUANTITY -> {
                    // The required component level is enforced by stock_balance.
                }
                case SEQUENTIAL -> {
                    // a campaign constraint between the runs, not a pruning rule
                }
            }
        }
        return true;
    }

    private boolean isDone(Long lineId, int slotIndex) {
        return doneSlots.getOrDefault(lineId, Set.of()).contains(slotIndex);
    }

    // ------------------------------------------------------------------ emission

    private void emit(Input in, List<ProductionLineDto> lines, Map<Long, ProductionLineDto> linesById,
                      List<Slot> slots, Map<Long, TreeMap<Integer, Plan>> plans) {
        Schedule schedule = in.schedule();
        Map<Integer, Integer> operatorsPerSlot = new HashMap<>();
        for (TreeMap<Integer, Plan> byIndex : plans.values()) {
            for (Plan plan : byIndex.values()) {
                operatorsPerSlot.merge(plan.slot().index(),
                        plan.needs().stream().mapToInt(NeedPlan::operators).sum(), Integer::sum);
            }
        }
        boolean any = false;
        for (ProductionLineDto line : lines) {
            for (Plan plan : plans.getOrDefault(line.getId(), new TreeMap<>()).values()) {
                emitRun(in, plan, plans, slots, operatorsPerSlot.getOrDefault(plan.slot().index(), 0));
                any = true;
            }
        }
        emitStockBalanceConstraints(in, linesById);
        if (!any) {
            return;
        }
        in.constraints().add(new Constraint("production-run-bundle", "same_presence",
                IEnumEnforcement.Types.STRICTLY_REQUIRED, ConstraintScope.all(),
                Map.of("groupByTagPrefix", ProductionTaskIds.RUN_PREFIX), null, 0, null));
        emitSequentialConstraints(in, lines, plans, slots);
        emitFlowConstraints(in, lines, linesById, plans);
        emitDemandConstraints(in, lines, plans, slots);
        in.objectives().add(new Objective("production-value", "maximize_selected_value",
                helpers.planning().getProductionValueObjectiveWeight(), 0, null,
                ConstraintScope.all(), Map.of()));
    }

    private void emitStockBalanceConstraints(Input in, Map<Long, ProductionLineDto> linesById) {
        List<MaterialDto> materials = in.model().getMaterials() == null ? List.of()
                : in.model().getMaterials().stream().filter(Objects::nonNull)
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .filter(value -> Objects.equals(value.getSiteId(), in.schedule().getSite().getId()))
                .sorted(Comparator.comparing(MaterialDto::getId)).toList();
        if (materials.isEmpty()) {
            return;
        }
        Set<String> runLineTags = in.tasks().stream().map(Task::tags).filter(Objects::nonNull)
                .flatMap(Set::stream).filter(tag -> tag.startsWith("line-")).collect(Collectors.toSet());
        Map<Long, List<Map<String, Object>>> movementsByMaterial = new HashMap<>();
        for (ProductionLineDto line : linesById.values()) {
            if (!runLineTags.contains(ProductionTaskIds.lineTag(line.getId()))) {
                continue;
            }
            for (LineMaterialFlowDto flow : line.getMaterialFlows() == null ? List.<LineMaterialFlowDto>of()
                    : line.getMaterialFlows()) {
                if (flow == null || flow.getMaterialId() == null || flow.getDirection() == null
                        || flow.getQuantityPerRun() == null) {
                    continue;
                }
                long quantity = flowUnits(in, flow, line, findMaterial(materials, flow.getMaterialId()));
                if (quantity <= 0) {
                    continue;
                }
                String kind = flow.getDirection() == LineMaterialDirection.INPUT ? "CONSUME" : "PRODUCE";
                String timing = flow.getDirection() == LineMaterialDirection.INPUT ? "START" : "END";
                movementsByMaterial.computeIfAbsent(flow.getMaterialId(), ignored -> new ArrayList<>())
                        .add(stockMovement(new ConstraintScope("tag", ProductionTaskIds.lineTag(line.getId())),
                                quantity, timing, kind));
            }
        }
        addQuantityDependencyRequirements(in, linesById, movementsByMaterial, runLineTags);
        warnSharedMaterialsWithoutReservations(in, materials, linesById);

        Instant horizonStart = in.schedule().getStartDate().atStartOfDay(in.zone()).toInstant();
        for (MaterialDto material : materials) {
            long initial = stockUnits(material.getInitialStock() == null
                    ? BigDecimal.ZERO : material.getInitialStock());
            List<Map<String, Object>> supplies = new ArrayList<>();
            for (MaterialDeliveryDto delivery : in.model().getDeliveries() == null
                    ? List.<MaterialDeliveryDto>of() : in.model().getDeliveries()) {
                if (delivery == null || !Objects.equals(delivery.getMaterialId(), material.getId())
                        || delivery.getDeliveryDate() == null || delivery.getQuantity() == null
                        || delivery.getStatus() == null) {
                    continue;
                }
                Instant at = deliveryInstant(in, delivery);
                if (delivery.getStatus() == MaterialDeliveryStatus.DELAYED) {
                    at = at.plusSeconds(Math.max(0, delivery.getDelayHours() == null
                            ? 0 : delivery.getDelayHours()) * 3600L);
                }
                if (at.isBefore(horizonStart)) {
                    if (delivery.getStatus() == MaterialDeliveryStatus.RECEIVED) {
                        initial = Math.addExact(initial, stockUnits(delivery.getQuantity()));
                    }
                } else if (!at.isAfter(in.horizonEnd())) {
                    supplies.add(Map.of("at", at, "quantity", stockUnits(delivery.getQuantity())));
                }
            }
            Long min = material.getMinStock() == null ? null : stockUnits(material.getMinStock());
            Long max = material.getMaxStock() == null ? null : stockUnits(material.getMaxStock());
            List<Map<String, Object>> movements = movementsByMaterial.getOrDefault(material.getId(), List.of());
            Map<String, Object> params = new LinkedHashMap<>();
            params.put("stockId", "material-" + material.getId());
            params.put("initial", initial);
            params.put("min", min);
            params.put("max", max);
            params.put("movements", movements);
            params.put("supplies", supplies);
            in.constraints().add(new Constraint("stock-balance-" + material.getId(), "stock_balance",
                    IEnumEnforcement.Types.STRICTLY_REQUIRED, ConstraintScope.all(),
                    params, null, 0, null));
            addReservationConstraints(in, material, linesById, runLineTags, initial, supplies,
                    min == null ? 0 : Math.max(0, min));
        }
    }

    private void addQuantityDependencyRequirements(Input in, Map<Long, ProductionLineDto> linesById,
                                                   Map<Long, List<Map<String, Object>>> movements,
                                                   Set<String> runLineTags) {
        for (ProductionLineDto line : linesById.values()) {
            if (!runLineTags.contains(ProductionTaskIds.lineTag(line.getId()))) {
                continue;
            }
            for (LineDependencyDto dependency : line.getDependencies() == null ? List.<LineDependencyDto>of()
                    : line.getDependencies()) {
                if (dependency == null || dependency.getType() != LineDependencyType.QUANTITY) {
                    continue;
                }
                ProductionLineDto upstream = linesById.get(dependency.getUpstreamLineId());
                List<LineMaterialFlowDto> outputs = upstream == null || upstream.getMaterialFlows() == null
                        ? List.of() : upstream.getMaterialFlows().stream().filter(Objects::nonNull)
                        .filter(flow -> flow.getDirection() == LineMaterialDirection.OUTPUT).toList();
                if (outputs.size() != 1 || outputs.get(0).getMaterialId() == null
                        || dependency.getQuantityThreshold() == null || dependency.getQuantityThreshold() < 1) {
                    once(in, "QUANTITY_DEPENDENCY_MATERIAL_MISSING:" + line.getId());
                    continue;
                }
                long required = Math.multiplyExact(dependency.getQuantityThreshold(), 10_000L);
                movements.computeIfAbsent(outputs.get(0).getMaterialId(), ignored -> new ArrayList<>())
                        .add(stockMovement(new ConstraintScope("tag", ProductionTaskIds.lineTag(line.getId())),
                                required, "START", "REQUIRE_LEVEL"));
            }
        }
    }

    /**
     * Keeps the reserved quantity of a material out of reach of the other projects. For each reserving project (and,
     * with several of them, for the projects without reservation) a virtual stock receives every supply and output
     * but only the consumption of the other projects, whose runs require the reserved level to remain. The quantity
     * is set aside for the whole horizon, whatever the reservation date inside it.
     */
    private void addReservationConstraints(Input in, MaterialDto material, Map<Long, ProductionLineDto> linesById,
                                           Set<String> runLineTags, long initial,
                                           List<Map<String, Object>> supplies, long minimum) {
        Map<Long, Long> reserved = new TreeMap<>();
        for (ScheduleMaterialReservation value : safe(in.materialReservations())) {
            if (value == null || !Objects.equals(value.getMaterialId(), material.getId())
                    || value.getProjectId() == null || value.getQuantity() == null
                    || value.getReservationDate() == null
                    || value.getReservationDate().isAfter(in.schedule().getEndDate())) {
                continue;
            }
            reserved.merge(value.getProjectId(), stockUnits(value.getQuantity()), Math::addExact);
        }
        if (reserved.isEmpty()) {
            return;
        }
        reserved.forEach((projectId, quantity) -> addReservationPool(in, material, linesById, runLineTags, initial,
                supplies, String.valueOf(projectId), Set.of(projectId), Math.addExact(quantity, minimum)));
        if (reserved.size() > 1) {
            long total = reserved.values().stream().reduce(minimum, Math::addExact);
            addReservationPool(in, material, linesById, runLineTags, initial, supplies, "others",
                    reserved.keySet(), total);
        }
    }

    private void addReservationPool(Input in, MaterialDto material, Map<Long, ProductionLineDto> linesById,
                                    Set<String> runLineTags, long initial, List<Map<String, Object>> supplies,
                                    String suffix, Set<Long> entitledProjects, long required) {
        List<Map<String, Object>> movements = new ArrayList<>();
        boolean restricted = false;
        for (ProductionLineDto line : linesById.values().stream()
                .sorted(Comparator.comparing(ProductionLineDto::getId)).toList()) {
            if (!runLineTags.contains(ProductionTaskIds.lineTag(line.getId())) || line.getMaterialFlows() == null) {
                continue;
            }
            boolean entitled = line.getProject() != null && line.getProject().getId() != null
                    && entitledProjects.contains(line.getProject().getId());
            ConstraintScope scope = new ConstraintScope("tag", ProductionTaskIds.lineTag(line.getId()));
            for (LineMaterialFlowDto flow : line.getMaterialFlows()) {
                if (flow == null || flow.getDirection() == null || flow.getQuantityPerRun() == null
                        || !Objects.equals(flow.getMaterialId(), material.getId())) {
                    continue;
                }
                boolean input = flow.getDirection() == LineMaterialDirection.INPUT;
                long quantity = flowUnits(in, flow, line, material);
                if (quantity <= 0 || input && entitled) {
                    continue;
                }
                movements.add(stockMovement(scope, quantity, input ? "START" : "END",
                        input ? "CONSUME" : "PRODUCE"));
                if (input) {
                    movements.add(stockMovement(scope, required, "START", "REQUIRE_LEVEL"));
                    restricted = true;
                }
            }
        }
        if (!restricted) {
            return;
        }
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("stockId", "material-" + material.getId() + "-reserve-" + suffix);
        params.put("initial", initial);
        params.put("min", null);
        params.put("max", null);
        params.put("movements", movements);
        params.put("supplies", supplies);
        in.constraints().add(new Constraint("stock-reserve-" + material.getId() + "-" + suffix, "stock_balance",
                IEnumEnforcement.Types.STRICTLY_REQUIRED, ConstraintScope.all(), params, null, 0, null));
    }

    /**
     * Stock units moved by one run: inputs keep their nominal quantity; outputs are reduced by yield, loss, the
     * slowest machine and the shortest effective run duration of the line.
     */
    private static long flowUnits(Input in, LineMaterialFlowDto flow, ProductionLineDto line, MaterialDto material) {
        if (flow.getDirection() == LineMaterialDirection.INPUT) {
            return stockUnits(flow.getQuantityPerRun());
        }
        String tag = ProductionTaskIds.lineTag(line.getId());
        long numerator = 1;
        long denominator = 1;
        for (Task task : in.tasks()) {
            if (task.tags() == null || !task.tags().contains(tag) || task.duration() == null
                    || task.release() == null || task.deadline() == null) {
                continue;
            }
            long slot = ChronoUnit.MINUTES.between(task.release(), task.deadline());
            if (slot > 0 && task.duration() * denominator < numerator * slot) {
                numerator = task.duration();
                denominator = slot;
            }
        }
        return outputUnits(netOutputUnits(flow.getQuantityPerRun(), line, material), line, numerator, denominator);
    }

    static long outputUnits(long netUnits, ProductionLineDto line, long numerator, long denominator) {
        return BigDecimal.valueOf(netUnits)
                .multiply(BigDecimal.valueOf(slowestSpeedPercent(line)))
                .multiply(BigDecimal.valueOf(numerator))
                .divide(BigDecimal.valueOf(100).multiply(BigDecimal.valueOf(denominator)), 0, RoundingMode.DOWN)
                .longValueExact();
    }

    private static int slowestSpeedPercent(ProductionLineDto line) {
        int slowest = 100;
        if (line.getNeedMachines() != null) {
            for (LineNeedMachineDto machine : line.getNeedMachines()) {
                if (machine.getSpeedPercent() != null) {
                    slowest = Math.min(slowest, machine.getSpeedPercent());
                }
            }
        }
        return slowest;
    }

    private void warnSharedMaterialsWithoutReservations(Input in, List<MaterialDto> materials,
                                                        Map<Long, ProductionLineDto> linesById) {
        Map<Long, Set<Long>> reservedProjects = safe(in.materialReservations()).stream()
                .filter(Objects::nonNull)
                .filter(value -> value.getMaterialId() != null && value.getProjectId() != null)
                .collect(Collectors.groupingBy(ScheduleMaterialReservation::getMaterialId,
                        Collectors.mapping(ScheduleMaterialReservation::getProjectId, Collectors.toSet())));
        for (MaterialDto material : materials) {
            Set<Long> consumingProjects = linesById.values().stream()
                    .filter(line -> line.getProject() != null && line.getProject().getId() != null)
                    .filter(line -> line.getMaterialFlows() != null && line.getMaterialFlows().stream()
                            .filter(Objects::nonNull)
                            .anyMatch(flow -> flow.getDirection() == LineMaterialDirection.INPUT
                                    && Objects.equals(flow.getMaterialId(), material.getId())))
                    .map(line -> line.getProject().getId()).collect(Collectors.toSet());
            if (consumingProjects.size() > 1
                    && !reservedProjects.getOrDefault(material.getId(), Set.of()).containsAll(consumingProjects)) {
                once(in, "SHARED_MATERIAL_WITHOUT_RESERVATION:" + material.getId());
            }
        }
    }

    private static <T> List<T> safe(List<T> values) {
        return values == null ? List.of() : values;
    }

    private static Map<String, Object> stockMovement(ConstraintScope taskScope, long quantity,
                                                     String timing, String kind) {
        Map<String, Object> movement = new LinkedHashMap<>();
        movement.put("taskScope", taskScope);
        movement.put("quantity", quantity);
        movement.put("timing", timing);
        movement.put("kind", kind);
        return movement;
    }

    private Instant deliveryInstant(Input in, MaterialDeliveryDto delivery) {
        ShiftTemplate shift = delivery.getShiftTemplateId() == null ? null
                : in.requirements().stream().map(MachineShiftRequirement::getShiftTemplate)
                .filter(Objects::nonNull)
                .filter(value -> Objects.equals(value.getId(), delivery.getShiftTemplateId())).findFirst()
                .orElse(null);
        java.time.LocalTime time = shift == null ? java.time.LocalTime.MIDNIGHT : shift.getStartTime();
        return delivery.getDeliveryDate().atTime(time).atZone(in.zone()).toInstant();
    }

    private static MaterialDto findMaterial(List<MaterialDto> materials, Long materialId) {
        return materials.stream().filter(value -> Objects.equals(value.getId(), materialId)).findFirst().orElse(null);
    }

    static long stockUnits(BigDecimal quantity) {
        return quantity.movePointRight(4).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
    }

    static long netOutputUnits(BigDecimal quantity, ProductionLineDto line, MaterialDto material) {
        int yield = line.getYieldPercent() == null ? 100 : line.getYieldPercent();
        int loss = material == null || material.getLossPercent() == null ? 0 : material.getLossPercent();
        return quantity.multiply(BigDecimal.valueOf((long) yield * (100 - loss)))
                .setScale(0, RoundingMode.DOWN).longValueExact();
    }

    private record Plan(ProductionLineDto line, Slot slot, List<NeedPlan> needs, List<String> supervisorEmployeeIds,
                        long quantity, int durationTicks) {
    }

    private List<Preference> preferredMachinePreferences(Input in, Plan plan) {
        List<Preference> preferences = new ArrayList<>();
        List<LineNeedMachineDto> candidates = plan.line().getNeedMachines() == null
                ? List.of() : plan.line().getNeedMachines();
        for (NeedPlan need : plan.needs()) {
            LineNeedMachineDto preferred = candidates.stream()
                    .filter(candidate -> candidate != null
                            && Objects.equals(candidate.getNeedLabel(), need.need().getLabel())
                            && candidate.getMachineId() != null
                            && need.machineIds().contains(candidate.getMachineId()))
                    .max(Comparator.comparingInt((LineNeedMachineDto candidate) ->
                                    Objects.requireNonNullElse(candidate.getSpeedPercent(), 0))
                            .thenComparing(candidate -> -candidate.getMachineId()))
                    .orElse(null);
            if (preferred != null) {
                preferences.add(new Preference(Preference.Kind.RESOURCE,
                        PlanningRequestBuilder.machineResourceId(in.schedule().getId(), preferred.getMachineId()),
                        null, helpers.planning().getMachinePreferenceWeight()));
            }
        }
        return List.copyOf(preferences);
    }

    private List<Preference> preferences(Input in, List<String> eligibleEmployeeIds, Slot slot) {
        List<Preference> result = new ArrayList<>();
        Long scheduleId = in.schedule().getId();
        for (EmployeePreference preference : in.preferences()) {
            if (preference == null || !Boolean.TRUE.equals(preference.getActive())
                    || preference.getEmployee() == null || preference.getEmployee().getId() == null
                    || !eligibleEmployeeIds.contains(PlanningRequestBuilder.resourceId(scheduleId,
                    preference.getEmployee().getId()))
                    || !Objects.equals(preference.getDayOfWeek(), slot.day().getDayOfWeek().getValue())
                    || (preference.getShiftCode() != null && !preference.getShiftCode().isBlank()
                    && !preference.getShiftCode().equalsIgnoreCase(slot.shift().getName()))) {
                continue;
            }
            result.add(new Preference(Boolean.TRUE.equals(preference.getAvoid())
                    ? Preference.Kind.AVOID_RESOURCE : Preference.Kind.RESOURCE,
                    PlanningRequestBuilder.resourceId(scheduleId, preference.getEmployee().getId()), null,
                    preference.getWeight()));
        }
        helpers.addSoftAvailabilityPreferences(result, eligibleEmployeeIds, scheduleId, slot.day(), slot.start(),
                slot.end(), in.availabilities(), in.zone());
        result.sort(Comparator.comparing(Preference::resourceId, Comparator.nullsLast(Comparator.naturalOrder())));
        return result;
    }

    private String ensureMachineResource(Input in, Long machineId, Machine machine) {
        String id = PlanningRequestBuilder.machineResourceId(in.schedule().getId(), machineId);
        if (machineResourcesAdded.add(machineId)) {
            int capacity = machine == null || machine.getCapacity() == null ? 1 : Math.max(1, machine.getCapacity());
            Instant horizonStart = in.schedule().getStartDate().atStartOfDay(in.zone()).toInstant();
            in.resources().add(new Resource(id, "machine", null, capacity, Set.of(), Set.of(), null,
                    PlanningRequestBuilder.machineUnavailableWindows(in.productionEvents(), machineId, in.zone(),
                            horizonStart, in.horizonEnd(), in.machineUnavailabilities()), 0.0, 0.0, null,
                    in.setupMatrices().isEmpty() ? null : in.setupMatrices().get(0).id(), Map.of()));
        }
        return id;
    }

    /**
     * The team resource of a (team, day) holds the operators of a shift: its capacity must cover all the operators the
     * runs of the shift may need. A team resource created by the classic machine needs with a smaller capacity is
     * replaced by a larger one.
     */
    private String ensureTeamResource(Input in, Team team, Slot slot, int operatorsAtSlot) {
        Long scheduleId = in.schedule().getId();
        String teamId = PlanningRequestBuilder.teamResourceId(scheduleId, team.getId(), slot.day());
        int needed = Math.max(1, operatorsAtSlot);
        if (in.addedTeamResourceIds().add(teamId)) {
            in.resources().add(new Resource(teamId, "team", null, needed, Set.of(), Set.of(), null, List.of(), 0.0,
                    0.0, null, null, Map.of()));
            for (Employee employee : in.employees()) {
                if (!helpers.isTeamMemberForShift(team, employee, slot.day(), slot.lastDate())) {
                    in.forbiddenTeamEmployeePairs().add(Map.of("a", teamId,
                            "b", in.employeeResourceIds().get(employee.getId())));
                }
            }
            return teamId;
        }
        for (int i = 0; i < in.resources().size(); i++) {
            Resource existing = in.resources().get(i);
            if (teamId.equals(existing.id()) && existing.capacity() != null && existing.capacity() < needed) {
                in.resources().set(i, new Resource(teamId, "team", null, needed, Set.of(), Set.of(), null,
                        List.of(), 0.0, 0.0, null, null, Map.of()));
            }
        }
        return teamId;
    }

    // ------------------------------------------------------------------ constraints

    private void emitSequentialConstraints(Input in, List<ProductionLineDto> lines,
                                           Map<Long, TreeMap<Integer, Plan>> plans, List<Slot> slots) {
        int shiftTicks = slots.isEmpty() ? 0 : slots.get(0).ticks();
        for (ProductionLineDto line : lines) {
            if (plans.getOrDefault(line.getId(), new TreeMap<>()).isEmpty() || line.getDependencies() == null) {
                continue;
            }
            for (LineDependencyDto dependency : line.getDependencies()) {
                if (dependency.getType() != LineDependencyType.SEQUENTIAL
                        || plans.getOrDefault(dependency.getUpstreamLineId(), new TreeMap<>()).isEmpty()) {
                    continue;
                }
                int offset = dependency.getShiftOffset() == null ? 0 : dependency.getShiftOffset();
                if (offset <= 0 && !helpers.planning().isSequentialDependencyCampaign()) {
                    continue; // the flow constraint alone applies
                }
                Map<String, Object> params = new LinkedHashMap<>();
                params.put("from", Map.of("kind", "tag", "value", ProductionTaskIds.lineTag(dependency.getUpstreamLineId())));
                params.put("to", Map.of("kind", "tag", "value", ProductionTaskIds.lineTag(line.getId())));
                params.put("type", "FINISH_START");
                params.put("minLag", offset * shiftTicks);
                params.put("pairing", "ALL_PAIRS");
                in.constraints().add(new Constraint("production-sequential-" + line.getId() + "-"
                        + dependency.getUpstreamLineId(), "precedence",
                        eu.isygoit.enums.IEnumEnforcement.Types.STRICTLY_REQUIRED, ConstraintScope.all(), params,
                        null, 0, null));
            }
        }
    }

    /**
     * SEQUENTIAL dependency as a flow: a virtual stock of work in progress, fed at the end of every upstream run and
     * drawn at the start of every downstream run, that can never be negative. A precedence alone does not require the
     * upstream line to run at all, since it only orders the runs the solver selects.
     */
    private void emitFlowConstraints(Input in, List<ProductionLineDto> lines,
                                     Map<Long, ProductionLineDto> linesById,
                                     Map<Long, TreeMap<Integer, Plan>> plans) {
        for (ProductionLineDto line : lines) {
            if (plans.getOrDefault(line.getId(), new TreeMap<>()).isEmpty() || line.getDependencies() == null) {
                continue;
            }
            for (LineDependencyDto dependency : line.getDependencies()) {
                ProductionLineDto upstream = linesById.get(dependency.getUpstreamLineId());
                if (dependency.getType() != LineDependencyType.SEQUENTIAL || upstream == null) {
                    continue;
                }
                List<Map<String, Object>> movements = new ArrayList<>();
                movements.addAll(flowMovements(upstream.getId(), plans, "END", "PRODUCE"));
                movements.addAll(flowMovements(line.getId(), plans, "START", "CONSUME"));
                // Work in progress left by the runs that are already produced and no longer planned here.
                long initial = Math.max(0, unplannedActualQuantity(in, upstream.getId())
                        - unplannedActualQuantity(in, line.getId()));
                String id = ProductionTaskIds.FLOW_PREFIX + line.getId() + "-" + upstream.getId();
                Map<String, Object> params = new LinkedHashMap<>();
                params.put("stockId", id);
                params.put("initial", initial);
                params.put("min", 0L);
                params.put("max", null);
                params.put("movements", movements);
                params.put("supplies", List.of());
                in.constraints().add(new Constraint(id, "stock_balance",
                        IEnumEnforcement.Types.STRICTLY_REQUIRED, ConstraintScope.all(), params, null, 0, null));
            }
        }
    }

    /**
     * One movement per distinct run quantity of the line: the quantity left once the setup time is taken out of the
     * shift, which is also what the run is verified and reported with.
     */
    private static List<Map<String, Object>> flowMovements(Long lineId, Map<Long, TreeMap<Integer, Plan>> plans,
                                                           String timing, String kind) {
        return plans.getOrDefault(lineId, new TreeMap<>()).values().stream()
                .map(Plan::quantity).distinct().sorted()
                .map(quantity -> stockMovement(
                        new ConstraintScope("tag", ProductionTaskIds.outputTag(lineId, quantity)),
                        quantity, timing, kind))
                .toList();
    }

    private long unplannedActualQuantity(Input in, Long lineId) {
        if (in.model().getActuals() == null) {
            return 0;
        }
        return in.model().getActuals().stream()
                .filter(actual -> actual != null && Objects.equals(actual.getLineId(), lineId)
                        && actual.getWorkDate() != null && actual.getShiftTemplateId() != null
                        && actual.getProducedQuantity() != null)
                .filter(actual -> !in.taskIds().contains(ProductionTaskIds.runId(lineId, actual.getWorkDate(),
                        actual.getShiftTemplateId())))
                .mapToLong(actual -> actual.getProducedQuantity())
                .sum();
    }

    /**
     * Per line: a relaxable target for every production-target period, a higher-priority relaxable target for each
     * order due within the schedule horizon, and a hard cap based on that in-horizon demand (the last run may overshoot
     * by less than one run).
     */
    private void emitDemandConstraints(Input in, List<ProductionLineDto> lines,
                                       Map<Long, TreeMap<Integer, Plan>> plans, List<Slot> slots) {
        Schedule schedule = in.schedule();
        int minShiftTicks = slots.stream().mapToInt(Slot::ticks).min().orElse(0);
        Set<String> producedRunIds = producedRunIds(in.model());
        Map<Long, LineDemand> demands = new LinkedHashMap<>();
        for (ProductionLineDto line : lines) {
            TreeMap<Integer, Plan> own = plans.get(line.getId());
            if (own == null || own.isEmpty()) {
                continue;
            }
            long quantity = own.firstEntry().getValue().quantity();
            int relaxPriority = helpers.planning().getRelaxationPriority().of(priorityOf(line));
            long demand = 0;
            long eventDemand = eventDemand(in, line.getId());
            // Runs kept in the request although their shift already has an actual count in the targets, so their
            // planned quantity is given back to the remaining demand.
            List<Plan> replanned = own.values().stream()
                    .filter(plan -> producedRunIds.contains(ProductionTaskIds.runId(line.getId(), plan.slot().day(),
                            plan.slot().shift().getId())))
                    .toList();
            long replannedQuantity = replanned.stream().mapToLong(Plan::quantity).sum();
            if (line.getTargetQuantity() != null && line.getTargetPeriod() != null) {
                LocalDate first = line.getTargetPeriod() == TargetPeriod.WEEK
                        ? schedule.getStartDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                        : schedule.getStartDate();
                int stepDays = line.getTargetPeriod() == TargetPeriod.WEEK ? 7 : 1;
                for (LocalDate from = first; !from.isAfter(schedule.getEndDate()); from = from.plusDays(stepDays)) {
                    LocalDate clippedFrom = from.isBefore(schedule.getStartDate()) ? schedule.getStartDate() : from;
                    LocalDate until = from.plusDays(stepDays);
                    LocalDate clippedUntil = until.isAfter(schedule.getEndDate().plusDays(1))
                            ? schedule.getEndDate().plusDays(1) : until;
                    long days = ChronoUnit.DAYS.between(clippedFrom, clippedUntil);
                    long target = (long) Math.ceil(line.getTargetQuantity() * (days / (double) stepDays));
                    long replannedInPeriod = replanned.stream()
                            .filter(plan -> !plan.slot().day().isBefore(clippedFrom)
                                    && plan.slot().day().isBefore(clippedUntil))
                            .mapToLong(Plan::quantity).sum();
                    target = Math.max(0, target - actualQuantity(in.model(), line.getId(), clippedFrom, clippedUntil)
                            + replannedInPeriod);
                    if (target <= 0) {
                        continue;
                    }
                    demand += target;
                    Map<String, Object> params = new LinkedHashMap<>();
                    params.put("quantityPerTask", quantity);
                    params.put("target", target);
                    params.put("windowStart", clamp(in, clippedFrom.atStartOfDay(in.zone()).toInstant()).toString());
                    params.put("deadline", clamp(in, clippedUntil.atStartOfDay(in.zone()).toInstant()
                            .plusSeconds(Math.max(0, minShiftTicks - 1) * 60L)).toString());
                    Integer targetWeight = in.schedule().getOptimizationProfile() == null ? null
                            : in.schedule().getOptimizationProfile().getTargets();
                    if (targetWeight == null || targetWeight > 0) {
                        in.constraints().add(relaxable("production-target-" + line.getId() + "-" + clippedFrom,
                                line, params, relaxPriority + (targetWeight == null ? 0 : targetWeight)));
                    }
                }
            }
            List<ProductionOrderDto> orders = in.model().getOrders() == null ? List.of()
                    : in.model().getOrders().stream()
                    .filter(order -> order.getLine() != null && Objects.equals(order.getLine().getId(), line.getId())
                            && order.getQuantity() != null && order.getQuantity() > 0 && order.getDueDate() != null
                            && !order.getDueDate().isAfter(schedule.getEndDate()))
                    .sorted(Comparator.comparing(ProductionOrderDto::getDueDate)
                            .thenComparing(order -> -helpers.planning().getRunPrize().of(order.getPriority() == null
                                    ? priorityOf(line) : order.getPriority()))
                            .thenComparing(ProductionOrderDto::getId)).toList();
            long netActual = actualQuantity(in.model(), line.getId(), null, null) - replannedQuantity;
            long cumulated = Math.max(0, -netActual);
            long totalActual = Math.max(0, netActual);
            long unallocatedActual = totalActual;
            for (ProductionOrderDto order : orders) {
                long orderQuantity = order.getQuantity();
                long allocatedActual = Math.min(unallocatedActual, orderQuantity);
                unallocatedActual -= allocatedActual;
                cumulated += orderQuantity - allocatedActual;
                if (cumulated <= 0) {
                    continue;
                }
                Map<String, Object> params = new LinkedHashMap<>();
                params.put("quantityPerTask", quantity);
                params.put("target", cumulated);
                Instant deadline = order.getDueDate().isBefore(schedule.getStartDate())
                        ? in.horizonEnd()
                        : clamp(in, order.getDueDate().plusDays(1).atStartOfDay(in.zone()).toInstant()
                        .plusSeconds(Math.max(0, minShiftTicks - 1) * 60L));
                params.put("deadline", deadline.toString());
                in.constraints().add(relaxable("production-order-" + order.getId(), line, params,
                        helpers.planning().getOrderRelaxationPriorityOffset()
                                + helpers.planning().getRelaxationPriority().of(order.getPriority() == null
                                ? priorityOf(line) : order.getPriority())));
            }
            long orderDemand = orders.stream().mapToLong(ProductionOrderDto::getQuantity).sum();
            demand += Math.max(0, orderDemand - totalActual + unallocatedActual) + Math.max(0, -netActual);
            // Without a production target, orders due after the schedule may be produced ahead (never forced).
            long futureOrderDemand = hasPeriodicTarget(line) || in.model().getOrders() == null ? 0
                    : in.model().getOrders().stream()
                    .filter(order -> order.getLine() != null && Objects.equals(order.getLine().getId(), line.getId())
                            && order.getQuantity() != null && order.getQuantity() > 0 && order.getDueDate() != null
                            && order.getDueDate().isAfter(schedule.getEndDate()))
                    .mapToLong(ProductionOrderDto::getQuantity).sum();
            demand += Math.max(0, futureOrderDemand - unallocatedActual);
            // A shortfall of the current period is already part of the demand above; only a shortfall that started
            // before the schedule adds to it.
            long carriedEventDemand = carriedEventDemand(in, line.getId());
            demand = Math.max(demand, eventDemand - carriedEventDemand) + carriedEventDemand;
            if (eventDemand > 0) {
                Map<String, Object> eventParams = new LinkedHashMap<>();
                eventParams.put("quantityPerTask", quantity);
                eventParams.put("target", eventDemand);
                Instant deadline = in.productionEvents().stream()
                        .filter(event -> event.getStatus() == ProductionEventStatus.APPLIED
                                && event.getType() == ProductionEventType.TARGET_MISSED
                                && Objects.equals(event.getLineId(), line.getId())
                                && event.getQuantity() != null && event.getQuantity() > 0)
                        .map(event -> event.getDueAt() == null ? in.horizonEnd()
                                : event.getDueAt().atZone(in.zone()).toInstant())
                        .max(Comparator.naturalOrder()).orElse(in.horizonEnd());
                eventParams.put("deadline", clamp(in, deadline).toString());
                in.constraints().add(relaxable("production-event-demand-" + line.getId(), line, eventParams,
                        helpers.planning().getOrderRelaxationPriorityOffset() + relaxPriority));
            }
            boolean hasDemandSource = hasPeriodicTarget(line) || eventDemand > 0
                    || in.model().getOrders() != null && in.model().getOrders().stream()
                    .anyMatch(order -> order.getLine() != null
                            && Objects.equals(order.getLine().getId(), line.getId())
                            && order.getQuantity() != null && order.getQuantity() > 0 && order.getDueDate() != null);
            demands.put(line.getId(), new LineDemand(demand, quantity, replannedQuantity, hasDemandSource));
        }
        emitCaps(in, lines, plans, demands);
    }

    private record LineDemand(long demand, long quantityPerRun, long replannedQuantity, boolean hasSource) {
    }

    private void emitCaps(Input in, List<ProductionLineDto> lines, Map<Long, TreeMap<Integer, Plan>> plans,
                          Map<Long, LineDemand> demands) {
        for (ProductionLineDto line : lines) {
            LineDemand own = demands.get(line.getId());
            if (own == null) {
                continue;
            }
            long quantity = own.quantityPerRun();
            long demand = own.demand();
            if (!own.hasSource()) {
                long runs = downstreamRuns(line.getId(), lines, plans, demands, new HashSet<>());
                demand = runs * quantity;
                if (runs == 0) {
                    once(in, "LINE_WITHOUT_DEMAND:" + line.getId());
                }
            }
            demand = Math.max(demand, own.replannedQuantity());
            long cap = demand <= 0 ? 0 : ((demand + quantity - 1) / quantity) * quantity;
            Map<String, Object> capParams = new LinkedHashMap<>();
            capParams.put("quantityPerTask", quantity);
            capParams.put("cap", cap);
            in.constraints().add(new Constraint("production-cap-" + line.getId(), "cumulative_target",
                    eu.isygoit.enums.IEnumEnforcement.Types.STRICTLY_REQUIRED,
                    new ConstraintScope("tag", ProductionTaskIds.lineTag(line.getId())), capParams, null, 0, null));
        }
    }

    /**
     * Runs a feeding line without demand of its own may need: one per run its downstream lines may select.
     */
    private long downstreamRuns(Long lineId, List<ProductionLineDto> lines,
                                Map<Long, TreeMap<Integer, Plan>> plans, Map<Long, LineDemand> demands,
                                Set<Long> visited) {
        if (!visited.add(lineId)) {
            return 0;
        }
        long total = 0;
        for (ProductionLineDto downstream : lines) {
            LineDemand demand = demands.get(downstream.getId());
            if (demand == null || downstream.getDependencies() == null || downstream.getDependencies().stream()
                    .noneMatch(value -> value != null && Objects.equals(value.getUpstreamLineId(), lineId))) {
                continue;
            }
            long runs = demand.hasSource()
                    ? (demand.demand() + demand.quantityPerRun() - 1) / demand.quantityPerRun()
                    : downstreamRuns(downstream.getId(), lines, plans, demands, visited);
            total += Math.min(runs, plans.get(downstream.getId()).size());
        }
        visited.remove(lineId);
        return total;
    }

    private long carriedEventDemand(Input in, Long lineId) {
        if (in.productionEvents() == null) {
            return 0;
        }
        return in.productionEvents().stream()
                .filter(event -> event.getStatus() == ProductionEventStatus.APPLIED
                        && event.getType() == ProductionEventType.TARGET_MISSED
                        && Objects.equals(event.getLineId(), lineId)
                        && event.getQuantity() != null && event.getQuantity() > 0
                        && event.getStartsAt() != null
                        && event.getStartsAt().toLocalDate().isBefore(in.schedule().getStartDate()))
                .mapToLong(ProductionEvent::getQuantity)
                .sum();
    }

    private Constraint relaxable(String id, ProductionLineDto line, Map<String, Object> params, int priority) {
        return new Constraint(id, "cumulative_target",
                eu.isygoit.enums.IEnumEnforcement.Types.RELAXABLE_WITH_AUTHORIZATION,
                new ConstraintScope("tag", ProductionTaskIds.lineTag(line.getId())), params,
                new RelaxationPolicy(true, priority, 1.0), 0, null);
    }

    private Instant productionDueDate(Input in, ProductionLineDto line) {
        return in.model().getOrders() == null ? null : in.model().getOrders().stream()
                .filter(order -> order.getLine() != null && Objects.equals(order.getLine().getId(), line.getId())
                        && order.getQuantity() != null && order.getQuantity() > 0 && order.getDueDate() != null)
                .map(ProductionOrderDto::getDueDate)
                .min(Comparator.naturalOrder())
                .map(date -> clamp(in, date.plusDays(1).atStartOfDay(in.zone()).toInstant().minusSeconds(60)))
                .orElse(null);
    }

    private Instant clamp(Input in, Instant value) {
        if (value.isBefore(in.horizon().start())) {
            return in.horizon().start();
        }
        return value.isAfter(in.horizonEnd()) ? in.horizonEnd() : value;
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
                .mapToLong(Long::longValue)
                .sum();
    }

    private long eventDemand(Input in, Long lineId) {
        if (in.productionEvents() == null) {
            return 0;
        }
        return in.productionEvents().stream()
                .filter(event -> event.getStatus() == ProductionEventStatus.APPLIED
                        && event.getType() == ProductionEventType.TARGET_MISSED
                        && Objects.equals(event.getLineId(), lineId)
                        && event.getQuantity() != null && event.getQuantity() > 0)
                .mapToLong(ProductionEvent::getQuantity)
                .sum();
    }

    // ------------------------------------------------------------------ small helpers

    private void once(Input in, String warning) {
        if (reported.add(warning)) {
            in.warnings().add(warning);
        }
    }

    private static ProductionPriority priorityOf(ProductionLineDto line) {
        return line.getProject() == null || line.getProject().getPriority() == null
                ? ProductionPriority.NORMAL : line.getProject().getPriority();
    }
}
