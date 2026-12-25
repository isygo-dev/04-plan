package eu.isygoit.service.impl;

import eu.isygoit.dto.data.ScheduleWhatIfDto;
import eu.isygoit.dto.request.Constraint;
import eu.isygoit.dto.request.PlanningRequest;
import eu.isygoit.dto.request.Resource;
import eu.isygoit.dto.request.TimeWindow;
import eu.isygoit.enums.IEnumEnforcement;
import eu.isygoit.enums.MaterialShortagePolicy;
import eu.isygoit.exception.BadRequestException;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Applies the typed modifications of a what-if scenario to a copy of the planning request (G8-S1, G4-S2, G2-S1).
 * Pure and stateless: the input request is never modified.
 */
final class ScenarioWhatIfApplier {

    private static final String MACHINE_TYPE = "machine";

    private ScenarioWhatIfApplier() {
    }

    static PlanningRequest apply(PlanningRequest request, ScheduleWhatIfDto whatIf, Long scheduleId, ZoneId zone,
                                 eu.isygoit.config.WorkforcePlanningProperties planning) {
        if (whatIf == null || !whatIf.hasChanges()) {
            return request;
        }
        validate(whatIf);
        List<Constraint> constraints = request.constraints();
        if (whatIf.demandPercent() != null && whatIf.demandPercent() != 100) {
            constraints = scaleDemand(constraints, whatIf.demandPercent());
        }
        if (whatIf.materialShortage() != null && whatIf.materialShortage() != MaterialShortagePolicy.HARD) {
            constraints = materialPolicy(constraints, whatIf.materialShortage(),
                    planning.getWhatIfSoftMaterialWeight());
        }
        List<Resource> resources = request.resources();
        if (Boolean.TRUE.equals(whatIf.infiniteMachineCapacity())) {
            resources = infiniteMachines(resources, request.tasks().size(),
                    planning.getWhatIfMachineDemandHeadroom());
        }
        if (!whatIf.machineChanges().isEmpty()) {
            resources = machineChanges(request, resources, whatIf, scheduleId);
        }
        if (!whatIf.absentEmployeeIds().isEmpty()) {
            resources = absences(resources, whatIf, scheduleId, zone);
        }
        return new PlanningRequest(request.meta(), request.domain(), request.horizon(), request.slots(),
                request.calendars(), request.setupMatrices(), resources, request.tasks(), constraints,
                request.objectives(), request.solverOptions(), request.initialSolution());
    }

    private static void validate(ScheduleWhatIfDto whatIf) {
        if (whatIf.demandPercent() != null && (whatIf.demandPercent() < ScheduleWhatIfDto.MIN_DEMAND_PERCENT
                || whatIf.demandPercent() > ScheduleWhatIfDto.MAX_DEMAND_PERCENT)) {
            throw new BadRequestException("The demand change must be between " + ScheduleWhatIfDto.MIN_DEMAND_PERCENT + " and "
                    + ScheduleWhatIfDto.MAX_DEMAND_PERCENT + " percent.");
        }
        for (ScheduleWhatIfDto.MachineChange change : whatIf.machineChanges()) {
            if (change.machineId() == null || change.capacityDelta() == 0
                    || Math.abs(change.capacityDelta()) > ScheduleWhatIfDto.MAX_CAPACITY_DELTA) {
                throw new BadRequestException("A machine change needs a machine and a non-zero capacity change of at"
                        + " most " + ScheduleWhatIfDto.MAX_CAPACITY_DELTA + ".");
            }
        }
        if (!whatIf.absentEmployeeIds().isEmpty() && (whatIf.absenceStart() == null || whatIf.absenceEnd() == null
                || whatIf.absenceEnd().isBefore(whatIf.absenceStart()))) {
            throw new BadRequestException("Absent employees need a valid absence period.");
        }
    }

    private static List<Constraint> scaleDemand(List<Constraint> constraints, int percent) {
        return constraints.stream().map(constraint -> {
            if (!"cumulative_target".equals(constraint.type())) {
                return constraint;
            }
            Map<String, Object> params = new LinkedHashMap<>(constraint.params());
            scale(params, "target", percent);
            scale(params, "cap", percent);
            return new Constraint(constraint.id(), constraint.type(), constraint.enforcement(), constraint.scope(),
                    params, constraint.relaxation(), constraint.weight(), constraint.tier());
        }).toList();
    }

    private static void scale(Map<String, Object> params, String key, int percent) {
        if (params.get(key) instanceof Number number) {
            params.put(key, (number.longValue() * percent + 99L) / 100L);
        }
    }

    private static List<Constraint> materialPolicy(List<Constraint> constraints, MaterialShortagePolicy policy,
                                                   int softWeight) {
        List<Constraint> result = new ArrayList<>();
        for (Constraint constraint : constraints) {
            // The line-to-line flow is a process rule: a material shortage policy must not relax or drop it.
            if (!"stock_balance".equals(constraint.type())
                    || constraint.id() != null && constraint.id().startsWith(ProductionTaskIds.FLOW_PREFIX)) {
                result.add(constraint);
            } else if (policy == MaterialShortagePolicy.SOFT) {
                result.add(new Constraint(constraint.id(), constraint.type(), IEnumEnforcement.Types.SOFT,
                        constraint.scope(), constraint.params(), null, softWeight, constraint.tier()));
            }
        }
        return result;
    }

    private static List<Resource> infiniteMachines(List<Resource> resources, int taskCount, int headroom) {
        int unlimited = Math.max(1, taskCount) * headroom;
        return resources.stream()
                .map(resource -> MACHINE_TYPE.equals(resource.typeId())
                        ? copy(resource, Math.max(resource.capacity(), unlimited), resource.unavailable())
                        : resource)
                .toList();
    }

    private static List<Resource> machineChanges(PlanningRequest request, List<Resource> resources,
                                                 ScheduleWhatIfDto whatIf, Long scheduleId) {
        Map<String, Integer> deltas = new HashMap<>();
        for (ScheduleWhatIfDto.MachineChange change : whatIf.machineChanges()) {
            String id = PlanningRequestBuilder.machineResourceId(scheduleId, change.machineId());
            if (resources.stream().noneMatch(resource -> id.equals(resource.id()))) {
                throw new BadRequestException("The machine " + change.machineId()
                        + " is not part of this planning request.");
            }
            deltas.merge(id, change.capacityDelta(), Integer::sum);
        }
        TimeWindow whole = new TimeWindow(request.horizon().start(), request.horizon().end());
        return resources.stream().map(resource -> {
            Integer delta = deltas.get(resource.id());
            if (delta == null) {
                return resource;
            }
            int capacity = resource.capacity() + delta;
            if (capacity >= 1) {
                return copy(resource, capacity, resource.unavailable());
            }
            List<TimeWindow> unavailable = new ArrayList<>(resource.unavailable());
            unavailable.add(whole);
            return copy(resource, 1, unavailable);
        }).toList();
    }

    private static List<Resource> absences(List<Resource> resources, ScheduleWhatIfDto whatIf, Long scheduleId,
                                           ZoneId zone) {
        Set<String> absent = whatIf.absentEmployeeIds().stream()
                .map(employeeId -> PlanningRequestBuilder.resourceId(scheduleId, employeeId))
                .collect(Collectors.toSet());
        Set<String> known = resources.stream().map(Resource::id).collect(Collectors.toSet());
        if (!known.containsAll(absent)) {
            throw new BadRequestException("An absent employee is not part of this planning request.");
        }
        TimeWindow window = new TimeWindow(whatIf.absenceStart().atStartOfDay(zone).toInstant(),
                whatIf.absenceEnd().plusDays(1).atStartOfDay(zone).toInstant());
        return resources.stream().map(resource -> {
            if (!absent.contains(resource.id())) {
                return resource;
            }
            List<TimeWindow> unavailable = new ArrayList<>(resource.unavailable());
            unavailable.add(window);
            return copy(resource, resource.capacity(), unavailable);
        }).toList();
    }

    private static Resource copy(Resource resource, int capacity, List<TimeWindow> unavailable) {
        return new Resource(resource.id(), resource.typeId(), resource.name(), capacity, resource.skills(),
                resource.tags(), resource.calendarId(), unavailable, resource.costPerTick(), resource.costPerUse(),
                resource.maxLoadTicks(), resource.setupMatrixId(), resource.attributes());
    }
}
