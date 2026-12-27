package eu.isygoit.service.impl;

import eu.isygoit.dto.request.Task;
import eu.isygoit.enums.ScheduleFindingSeverity;
import eu.isygoit.model.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.data.MaterialDto;
import eu.isygoit.dto.data.LineDependencyDto;
import eu.isygoit.dto.data.LineNeedMachineDto;
import eu.isygoit.dto.data.LineMaterialFlowDto;
import eu.isygoit.dto.data.ProjectDto;
import eu.isygoit.dto.data.LineShiftDto;
import eu.isygoit.enums.LineDependencyType;
import eu.isygoit.enums.LineMaterialDirection;
import eu.isygoit.enums.MaterialKind;
import eu.isygoit.enums.TargetPeriod;

final class ProductionPreflight {

    private eu.isygoit.config.WorkforcePlanningProperties planning = new eu.isygoit.config.WorkforcePlanningProperties();

    void setPlanningProperties(eu.isygoit.config.WorkforcePlanningProperties planning) {
        this.planning = planning;
    }

    record Finding(String code, ScheduleFindingSeverity severity, String message,
                   String objectType, String objectId) {
    }

    private static final Set<String> PRODUCTION_WARNINGS = Set.of(
            "LINE_WITHOUT_MACHINE_NEED",
            "LINE_ZERO_OUTPUT",
            "LINE_WITHOUT_DEMAND",
            "LINE_SHIFT_NOT_OPERABLE",
            "LINE_NO_QUALIFIED_OPERATOR",
            "LINE_STAFF_ABSENT",
            "LINE_NO_QUALIFIED_SUPERVISOR",
            "ALTERNATIVE_MACHINES_PROFILE_MISMATCH",
            "DEPENDENCY_ON_INACTIVE_LINE",
            "QUANTITY_DEPENDENCY_MATERIAL_MISSING",
            "SHARED_MATERIAL_WITHOUT_RESERVATION");
    private static final Set<String> DIRECT_WARNINGS = Set.of(
            "LINE_WITHOUT_MACHINE_NEED",
            "LINE_ZERO_OUTPUT",
            "DEPENDENCY_ON_INACTIVE_LINE",
            "QUANTITY_DEPENDENCY_MATERIAL_MISSING");

    List<Finding> inspect(Schedule schedule, ProductionModelDto model, List<Machine> machines,
                          List<ShiftTemplate> shifts, List<Skill> skills,
                          List<MachineShiftRequirement> requirements, List<String> builderWarnings,
                          List<Task> candidateTasks) {
        if (schedule == null || model == null || !Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            return List.of();
        }

        List<Finding> result = new ArrayList<>();
        Long siteId = schedule.getSite() == null ? null : schedule.getSite().getId();
        Map<Long, Machine> machinesById = index(machines, Machine::getId);
        Map<Long, ShiftTemplate> shiftsById = index(shifts, ShiftTemplate::getId);
        Map<Long, Skill> skillsById = index(skills, Skill::getId);
        List<ProductionLineDto> lines = model.getLines() == null ? List.of() : model.getLines();

        if (!Objects.equals(model.getSiteId(), siteId) || schedule.getSite() == null
                || !Boolean.TRUE.equals(schedule.getSite().getActive())) {
            add(result, "PRODUCTION_REFERENCE_BROKEN", ScheduleFindingSeverity.BLOCKING,
                    "The APS snapshot site is missing, inactive or different from the schedule site.",
                    "Site", model.getSiteId());
        }
        if (ChronoUnit.DAYS.between(schedule.getStartDate(), schedule.getEndDate()) + 1 > planning.getMaxHorizonDaysWithoutWindows()
                && !Boolean.TRUE.equals(schedule.getRollingWindowsEnabled())) {
            add(result, "HORIZON_TOO_LONG", ScheduleFindingSeverity.BLOCKING,
                    "Production planning supports a maximum horizon of "
                            + planning.getMaxHorizonDaysWithoutWindows() + " days without rolling windows.",
                    "Schedule", schedule.getId());
        }

        Set<Long> activeLineIds = new HashSet<>();
        Map<Long, ProductionLineDto> linesById = new HashMap<>();
        for (ProductionLineDto line : lines) {
            if (line != null && Boolean.TRUE.equals(line.getActive())
                    && Objects.equals(line.getSiteId(), siteId) && line.getId() != null) {
                activeLineIds.add(line.getId());
                linesById.put(line.getId(), line);
            }
        }
        Map<Long, MaterialDto> materialsById = new HashMap<>();
        for (MaterialDto material : safe(model.getMaterials())) {
            if (material != null && material.getId() != null) {
                materialsById.put(material.getId(), material);
            }
        }

        for (ProductionLineDto line : lines) {
            if (line == null || !Boolean.TRUE.equals(line.getActive())) {
                continue;
            }
            if (!Objects.equals(line.getSiteId(), siteId)) {
                add(result, "PRODUCTION_REFERENCE_BROKEN", ScheduleFindingSeverity.BLOCKING,
                        lineLabel(line) + " references a site different from the schedule.",
                        "Site", line.getSiteId());
                continue;
            }
            checkProject(result, model, line, siteId);
            checkLineReferences(result, line, siteId, machinesById, shiftsById, skillsById, requirements,
                    materialsById);
            checkDependencies(result, line, activeLineIds, linesById, materialsById);
            if (ProductionRequestBuilder.guaranteedQuantity(line) <= 0) {
                add(result, "LINE_ZERO_OUTPUT", ScheduleFindingSeverity.BLOCKING,
                        lineLabel(line) + " has no positive guaranteed output.",
                        "ProductionLine", line.getId());
            }
            checkTarget(result, schedule, model, line, candidateTasks == null ? List.of() : candidateTasks);
        }

        for (String warning : builderWarnings == null ? List.<String>of() : builderWarnings) {
            String[] parts = warning.split(":", 3);
            if (parts.length < 2 || !PRODUCTION_WARNINGS.contains(parts[0])) {
                continue;
            }
            if ("SHARED_MATERIAL_WITHOUT_RESERVATION".equals(parts[0])) {
                MaterialDto material = materialsById.get(parseLong(parts[1]));
                result.add(new Finding(parts[0], ScheduleFindingSeverity.WARNING,
                        localizedMessage(parts[0], "Material " + (material == null ? parts[1] : material.getName())
                                + " is consumed by multiple projects without a reservation for each project."),
                        "Material", parts[1]));
                continue;
            }
            if (DIRECT_WARNINGS.contains(parts[0])) {
                continue;
            }
            Long lineId = parseLong(parts[1]);
            ProductionLineDto line = lines.stream().filter(Objects::nonNull)
                    .filter(value -> Objects.equals(value.getId(), lineId)).findFirst().orElse(null);
            String objectId = lineId == null ? parts[1] : lineId.toString();
            if (parts.length > 2 && ("LINE_NO_QUALIFIED_OPERATOR".equals(parts[0])
                    || "LINE_NO_QUALIFIED_SUPERVISOR".equals(parts[0])
                    || "LINE_STAFF_ABSENT".equals(parts[0]))) {
                objectId += ":" + parts[2];
            }
            result.add(new Finding(parts[0], warningSeverity(parts[0]),
                    warningMessage(parts[0]),
                    "ProductionLine", objectId));
        }
        return distinct(result);
    }

    static boolean isProductionWarning(String warning) {
        if (warning == null) {
            return false;
        }
        int separator = warning.indexOf(':');
        return PRODUCTION_WARNINGS.contains(separator < 0 ? warning : warning.substring(0, separator));
    }

    private void checkProject(List<Finding> result, ProductionModelDto model, ProductionLineDto line, Long siteId) {
        ProjectDto project = line.getProject();
        if (project == null || project.getId() == null || !Boolean.TRUE.equals(project.getActive())
                || !Objects.equals(project.getSiteId(), siteId)
                || model.getProjects() == null || model.getProjects().stream().noneMatch(value ->
                value != null && Objects.equals(value.getId(), project.getId())
                        && Boolean.TRUE.equals(value.getActive()) && Objects.equals(value.getSiteId(), siteId))) {
            add(result, "PRODUCTION_REFERENCE_BROKEN", ScheduleFindingSeverity.BLOCKING,
                    lineLabel(line) + " references a missing, inactive or cross-site project.",
                    "Project", project == null ? null : project.getId());
        }
    }

    private void checkLineReferences(List<Finding> result, ProductionLineDto line, Long siteId,
                                     Map<Long, Machine> machines, Map<Long, ShiftTemplate> shifts,
                                     Map<Long, Skill> skills, List<MachineShiftRequirement> requirements,
                                     Map<Long, MaterialDto> materials) {
        if (line.getMachineNeeds() == null || line.getMachineNeeds().isEmpty()) {
            add(result, "LINE_WITHOUT_MACHINE_NEED", ScheduleFindingSeverity.BLOCKING,
                    lineLabel(line) + " has no machine need.", "ProductionLine", line.getId());
        }
        Set<Long> referencedMachines = new TreeSet<>();
        for (LineNeedMachineDto reference : safe(line.getNeedMachines())) {
            Long machineId = reference == null ? null : reference.getMachineId();
            Machine machine = machines.get(machineId);
            if (machineId == null || machine == null || !Boolean.TRUE.equals(machine.getActive())
                    || machine.getSite() == null || !Objects.equals(machine.getSite().getId(), siteId)) {
                add(result, "PRODUCTION_REFERENCE_BROKEN", ScheduleFindingSeverity.BLOCKING,
                        lineLabel(line) + " references a missing, inactive or cross-site machine.",
                        "Machine", machineId);
            } else {
                referencedMachines.add(machineId);
            }
        }
        for (Long machineId : referencedMachines) {
            boolean hasProfile = safe(requirements).stream().anyMatch(requirement ->
                    Boolean.TRUE.equals(requirement.getActive()) && requirement.getMachine() != null
                            && Objects.equals(requirement.getMachine().getId(), machineId)
                            && requirement.getShiftTemplate() != null
                            && Boolean.TRUE.equals(requirement.getShiftTemplate().getActive())
                            && requirement.getShiftTemplate().getSite() != null
                            && Objects.equals(requirement.getShiftTemplate().getSite().getId(), siteId));
            if (!hasProfile) {
                add(result, "MACHINE_WITHOUT_OPERATOR_PROFILE", ScheduleFindingSeverity.BLOCKING,
                        lineLabel(line) + " uses machine " + machineId
                                + " without an active machine shift operator profile.",
                        "Machine", machineId);
            }
        }
        for (LineShiftDto reference : safe(line.getAllowedShifts())) {
            Long shiftId = reference == null ? null : reference.getShiftTemplateId();
            ShiftTemplate shift = shifts.get(shiftId);
            if (shiftId == null || shift == null || !Boolean.TRUE.equals(shift.getActive())
                    || shift.getSite() == null || !Objects.equals(shift.getSite().getId(), siteId)) {
                add(result, "PRODUCTION_REFERENCE_BROKEN", ScheduleFindingSeverity.BLOCKING,
                        lineLabel(line) + " references a missing, inactive or cross-site shift.",
                        "ShiftTemplate", shiftId);
            }
        }
        if (line.getSupervisorSkillId() != null) {
            Skill skill = skills.get(line.getSupervisorSkillId());
            if (skill == null || !Boolean.TRUE.equals(skill.getActive())) {
                add(result, "PRODUCTION_REFERENCE_BROKEN", ScheduleFindingSeverity.BLOCKING,
                        lineLabel(line) + " references a missing or inactive supervisor skill.",
                        "Skill", line.getSupervisorSkillId());
            }
        }
        for (LineMaterialFlowDto flow : safe(line.getMaterialFlows())) {
            MaterialDto material = flow == null ? null : materials.get(flow.getMaterialId());
            if (flow == null || flow.getMaterialId() == null || flow.getDirection() == null
                    || flow.getQuantityPerRun() == null || flow.getQuantityPerRun().signum() <= 0
                    || material == null || !Boolean.TRUE.equals(material.getActive())
                    || !Objects.equals(material.getSiteId(), siteId)
                    || flow.getDirection() == LineMaterialDirection.OUTPUT
                    && material.getKind() != MaterialKind.COMPONENT) {
                add(result, "PRODUCTION_REFERENCE_BROKEN", ScheduleFindingSeverity.BLOCKING,
                        lineLabel(line) + " references a missing, invalid or cross-site material flow.",
                        "Material", flow == null ? null : flow.getMaterialId());
            }
        }
        for (MachineShiftRequirement requirement : safe(requirements)) {
            if (requirement.getMachine() == null || !referencedMachines.contains(requirement.getMachine().getId())) {
                continue;
            }
            ShiftTemplate shift = requirement.getShiftTemplate();
            if (Boolean.TRUE.equals(requirement.getActive()) && (shift == null
                    || !Boolean.TRUE.equals(shift.getActive()) || shift.getSite() == null
                    || !Objects.equals(shift.getSite().getId(), siteId))) {
                add(result, "PRODUCTION_REFERENCE_BROKEN", ScheduleFindingSeverity.BLOCKING,
                        "A machine operator profile references a missing, inactive or cross-site shift.",
                        "ShiftTemplate", shift == null ? null : shift.getId());
            }
            for (CoverageSkillNeed skillNeed : safe(requirement.getSkillNeeds())) {
                Skill skill = skillNeed == null ? null : skillNeed.getSkill();
                if (skill != null && (skills.get(skill.getId()) == null
                        || !Boolean.TRUE.equals(skills.get(skill.getId()).getActive()))) {
                    add(result, "PRODUCTION_REFERENCE_BROKEN", ScheduleFindingSeverity.BLOCKING,
                            "A machine operator profile references a missing or inactive skill.",
                            "Skill", skill.getId());
                }
            }
        }
    }

    private void checkDependencies(List<Finding> result, ProductionLineDto line, Set<Long> activeLineIds,
                                   Map<Long, ProductionLineDto> linesById, Map<Long, MaterialDto> materials) {
        for (LineDependencyDto dependency : safe(line.getDependencies())) {
            if (dependency == null) {
                continue;
            }
            if (dependency.getType() == LineDependencyType.QUANTITY) {
                ProductionLineDto upstream = linesById.get(dependency.getUpstreamLineId());
                long outputCount = upstream == null ? 0 : safe(upstream.getMaterialFlows()).stream()
                        .filter(Objects::nonNull)
                        .filter(flow -> flow.getDirection() == LineMaterialDirection.OUTPUT)
                        .filter(flow -> {
                            MaterialDto material = materials.get(flow.getMaterialId());
                            return material != null && material.getKind() == MaterialKind.COMPONENT;
                        }).count();
                if (!activeLineIds.contains(dependency.getUpstreamLineId()) || outputCount != 1
                        || dependency.getQuantityThreshold() == null || dependency.getQuantityThreshold() < 1) {
                    add(result, "QUANTITY_DEPENDENCY_MATERIAL_MISSING", ScheduleFindingSeverity.BLOCKING,
                            lineLabel(line) + " has a quantity dependency without one active component output on its "
                                    + "upstream line.", "ProductionLine", line.getId());
                }
            } else if (dependency.getUpstreamLineId() == null
                    || !activeLineIds.contains(dependency.getUpstreamLineId())) {
                add(result, "DEPENDENCY_ON_INACTIVE_LINE", ScheduleFindingSeverity.BLOCKING,
                        lineLabel(line) + " depends on an inactive or missing upstream production line.",
                        "ProductionLine", line.getId());
            }
        }
    }

    private void checkTarget(List<Finding> result, Schedule schedule, ProductionModelDto model,
                             ProductionLineDto line, List<Task> tasks) {
        if (line.getTargetQuantity() == null || line.getTargetQuantity() <= 0 || line.getTargetPeriod() == null) {
            return;
        }
        int periodDays = line.getTargetPeriod() == TargetPeriod.WEEK ? 7 : 1;
        LocalDate firstPeriod = periodDays == 7
                ? schedule.getStartDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                : schedule.getStartDate();
        List<String> unreachablePeriods = new ArrayList<>();
        int periodCount = 0;
        long totalCapacity = 0;
        for (LocalDate periodStart = firstPeriod; !periodStart.isAfter(schedule.getEndDate());
             periodStart = periodStart.plusDays(periodDays)) {
            LocalDate from = periodStart.isBefore(schedule.getStartDate()) ? schedule.getStartDate() : periodStart;
            LocalDate until = periodStart.plusDays(periodDays);
            LocalDate to = until.isAfter(schedule.getEndDate().plusDays(1))
                    ? schedule.getEndDate().plusDays(1) : until;
            long days = ChronoUnit.DAYS.between(from, to);
            long target = (long) Math.ceil(line.getTargetQuantity() * (days / (double) periodDays));
            if (target <= 0) {
                continue;
            }
            periodCount++;
            long capacity = tasks.stream().filter(task -> ProductionTaskIds.isRun(task.id()))
                    .filter(task -> Objects.equals(parseLong(task.attributes().get("lineId")), line.getId()))
                    .filter(task -> date(task.attributes().get("workDate"))
                            .filter(value -> !value.isBefore(from) && value.isBefore(to)).isPresent())
                    .mapToLong(task -> longValue(task.attributes().get("guaranteedQuantity"))).sum();
            // Shifts already produced have no run task any more: their actuals count towards the period.
            Set<String> taskIds = tasks.stream().map(Task::id).collect(java.util.stream.Collectors.toSet());
            capacity += model.getActuals() == null ? 0 : model.getActuals().stream()
                    .filter(actual -> Objects.equals(actual.getLineId(), line.getId())
                            && actual.getWorkDate() != null && !actual.getWorkDate().isBefore(from)
                            && actual.getWorkDate().isBefore(to) && actual.getProducedQuantity() != null
                            && (actual.getShiftTemplateId() == null || !taskIds.contains(ProductionTaskIds.runId(
                            line.getId(), actual.getWorkDate(), actual.getShiftTemplateId()))))
                    .mapToLong(actual -> actual.getProducedQuantity()).sum();
            totalCapacity += capacity;
            if (capacity < target) {
                String period = periodDays == 1 ? from.toString() : from + " > " + to.minusDays(1);
                unreachablePeriods.add(period + " : " + capacity + "/" + target);
            }
        }
        if (!unreachablePeriods.isEmpty()) {
            // Message key followed by its arguments, separated by '|': the UI translates it with the detail.
            String key = totalCapacity == 0 ? "targetUnreachableNoSlot" : "targetUnreachableDetail";
            String examples = String.join("; ", unreachablePeriods.subList(0, Math.min(5, unreachablePeriods.size())));
            String lineName = Objects.toString(line.getName(), String.valueOf(line.getId())).replace('|', '/');
            result.add(new Finding("TARGET_UNREACHABLE", ScheduleFindingSeverity.WARNING,
                    "@schedule.production.finding." + key + ".message|" + lineName + "|" + unreachablePeriods.size()
                            + "|" + periodCount + "|" + examples,
                    "ProductionLine", line.getId() == null ? null : line.getId().toString()));
        }
    }

    private ScheduleFindingSeverity warningSeverity(String code) {
        return switch (code) {
            case "LINE_WITHOUT_MACHINE_NEED", "LINE_ZERO_OUTPUT",
                    "ALTERNATIVE_MACHINES_PROFILE_MISMATCH", "DEPENDENCY_ON_INACTIVE_LINE",
                    "QUANTITY_DEPENDENCY_MATERIAL_MISSING" -> ScheduleFindingSeverity.BLOCKING;
            default -> ScheduleFindingSeverity.WARNING;
        };
    }

    private String warningMessage(String code) {
        return switch (code) {
            case "LINE_NO_QUALIFIED_OPERATOR" -> "@schedule.production.explanation.noQualifiedStaff.message";
            case "LINE_STAFF_ABSENT" -> "@schedule.production.explanation.staffAbsent.message";
            default -> localizedMessage(code, "@schedule.production.finding.preflightIssue.message");
        };
    }

    private String localizedMessage(String code, String fallback) {
        String key = switch (code) {
            case "PRODUCTION_REFERENCE_BROKEN" -> "referenceBroken";
            case "HORIZON_TOO_LONG" -> "horizonTooLong";
            case "LINE_WITHOUT_MACHINE_NEED" -> "lineWithoutMachineNeed";
            case "LINE_ZERO_OUTPUT" -> "lineZeroOutput";
            case "LINE_WITHOUT_DEMAND" -> "lineWithoutDemand";
            case "LINE_SHIFT_NOT_OPERABLE" -> "lineShiftNotOperable";
            case "LINE_NO_QUALIFIED_SUPERVISOR" -> "lineNoQualifiedSupervisor";
            case "MACHINE_WITHOUT_OPERATOR_PROFILE" -> "machineWithoutOperatorProfile";
            case "ALTERNATIVE_MACHINES_PROFILE_MISMATCH" -> "alternativeMachinesProfileMismatch";
            case "QUANTITY_DEPENDENCY_MATERIAL_MISSING" -> "quantityDependencyMaterialMissing";
            case "DEPENDENCY_ON_INACTIVE_LINE" -> "dependencyOnInactiveLine";
            case "TARGET_UNREACHABLE" -> "targetUnreachable";
            case "SHARED_MATERIAL_WITHOUT_RESERVATION" -> "sharedMaterialWithoutReservation";
            default -> null;
        };
        return key == null ? fallback : "@schedule.production.finding." + key + ".message";
    }

    private String lineLabel(ProductionLineDto line) {
        String name = line.getName() == null || line.getName().isBlank()
                ? Objects.toString(line.getCode(), "line " + line.getId()) : line.getName();
        return "Production line " + name;
    }

    private <T> Map<Long, T> index(List<T> values, java.util.function.Function<T, Long> key) {
        Map<Long, T> result = new HashMap<>();
        for (T value : safe(values)) {
            if (value != null && key.apply(value) != null) {
                result.put(key.apply(value), value);
            }
        }
        return result;
    }

    private <T> List<T> safe(List<T> values) {
        return values == null ? List.of() : values;
    }

    private Optional<LocalDate> date(Object value) {
        if (value instanceof LocalDate date) {
            return Optional.of(date);
        }
        if (value instanceof String text) {
            try {
                return Optional.of(LocalDate.parse(text));
            } catch (DateTimeParseException ignored) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }

    private Long parseLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text) {
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private long longValue(Object value) {
        Long parsed = parseLong(value);
        return parsed == null ? 0 : parsed;
    }

    private void add(List<Finding> findings, String code, ScheduleFindingSeverity severity,
                     String message, String objectType, Long objectId) {
        findings.add(new Finding(code, severity, localizedMessage(code, message), objectType,
                objectId == null ? null : objectId.toString()));
    }

    private List<Finding> distinct(List<Finding> findings) {
        return new ArrayList<>(new LinkedHashSet<>(findings));
    }
}
