package eu.isygoit.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import eu.isygoit.dto.data.*;
import eu.isygoit.enums.LineDependencyType;
import eu.isygoit.enums.MaterialDeliveryStatus;
import eu.isygoit.enums.MaterialKind;
import eu.isygoit.enums.ProductionImportType;
import eu.isygoit.enums.ProductionOrderStatus;
import eu.isygoit.enums.ProductionPriority;
import eu.isygoit.enums.TargetPeriod;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.model.LineDependency;
import eu.isygoit.model.LineMachineNeed;
import eu.isygoit.model.LineNeedMachine;
import eu.isygoit.model.LineShift;
import eu.isygoit.model.Material;
import eu.isygoit.model.MaterialDelivery;
import eu.isygoit.model.ProductionLine;
import eu.isygoit.model.ProductionOrder;
import eu.isygoit.model.Project;
import eu.isygoit.repository.MaterialDeliveryRepository;
import eu.isygoit.repository.MaterialRepository;
import eu.isygoit.repository.ProductionLineRepository;
import eu.isygoit.repository.ProductionOrderRepository;
import eu.isygoit.repository.ProjectRepository;
import eu.isygoit.service.impl.ProductionLineService;
import eu.isygoit.service.impl.ProductionOrderService;
import eu.isygoit.service.impl.ProjectService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;

@Service
public class ProductionImportService {

    private static final int MAX_FILE_BYTES = 10 * 1024 * 1024;
    private static final int MAX_DATA_ROWS = 5_000;

    private final ObjectMapper objectMapper;
    private final ProjectRepository projects;
    private final ProductionLineRepository lines;
    private final ProductionOrderRepository orders;
    private final MaterialRepository materials;
    private final MaterialDeliveryRepository deliveries;
    private final ProjectService projectService;
    private final ProductionLineService lineService;
    private final ProductionOrderService orderService;
    private final MaterialService materialService;
    private final WorkforceReferenceService workforce;

    public ProductionImportService(ObjectMapper objectMapper, ProjectRepository projects,
                                   ProductionLineRepository lines, ProductionOrderRepository orders,
                                   MaterialRepository materials, MaterialDeliveryRepository deliveries,
                                   ProjectService projectService, ProductionLineService lineService,
                                   ProductionOrderService orderService, MaterialService materialService,
                                   WorkforceReferenceService workforce) {
        this.objectMapper = objectMapper;
        this.projects = projects;
        this.lines = lines;
        this.orders = orders;
        this.materials = materials;
        this.deliveries = deliveries;
        this.projectService = projectService;
        this.lineService = lineService;
        this.orderService = orderService;
        this.materialService = materialService;
        this.workforce = workforce;
    }

    public static ProductionImportType parseType(String type) {
        if (type == null || type.isBlank()) {
            throw new BadRequestException("An import type is required.");
        }
        try {
            return ProductionImportType.valueOf(type.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Unsupported production import type: " + type);
        }
    }

    @Transactional(readOnly = true)
    public ProductionImportReportDto preview(String tenant, ProductionImportType type, MultipartFile file) {
        List<RowPlan> plans = analyze(tenant, type, read(type, file));
        return report(type, true, plans);
    }

    @Transactional
    public ProductionImportReportDto apply(String tenant, ProductionImportType type, MultipartFile file) {
        List<RowPlan> plans = analyze(tenant, type, read(type, file));
        if (plans.stream().anyMatch(RowPlan::blocking)) {
            List<RowPlan> unapplied = plans.stream()
                    .map(plan -> plan.blocking() ? plan : new RowPlan(plan.source(), plan.key(), "REJECTED", false,
                            "Not applied because another row has a blocking error.", plan.data()))
                    .toList();
            return report(type, false, unapplied);
        }
        List<RowPlan> ordered = type == ProductionImportType.LINES ? topologicalOrder(plans) : plans;
        if (type == ProductionImportType.LINES) {
            for (RowPlan plan : ordered) {
                LineData data = (LineData) plan.data();
                ProductionLine existing = data.existing();
                if (existing != null && dependencyCodesChanged(data)) {
                    existing.setDependencies(List.of());
                    lineService.update(tenant, existing);
                }
            }
        }
        List<RowPlan> applied = new ArrayList<>(ordered.size());
        for (RowPlan plan : ordered) {
            boolean update = applyRow(tenant, type, plan.data());
            applied.add(new RowPlan(plan.source(), plan.key(), update ? "UPDATED" : "CREATED",
                    false, update ? "Updated successfully." : "Created successfully.", plan.data()));
        }
        return report(type, false, applied);
    }

    private boolean dependencyCodesChanged(LineData data) {
        Set<String> existingCodes = data.existing().getDependencies() == null ? Set.of()
                : data.existing().getDependencies().stream()
                .map(LineDependency::getUpstreamLineCode)
                .filter(Objects::nonNull)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(java.util.stream.Collectors.toSet());
        Set<String> importedCodes = data.dependencies().stream()
                .map(dependency -> dependency.upstreamCode().toLowerCase(Locale.ROOT))
                .collect(java.util.stream.Collectors.toSet());
        return !existingCodes.equals(importedCodes);
    }

    public byte[] template(ProductionImportType type) {
        List<String> headers = headers(type);
        List<String> example = example(type);
        return (String.join(";", headers) + "\r\n" + example.stream().map(this::csvCell)
                .collect(java.util.stream.Collectors.joining(";")) + "\r\n").getBytes(StandardCharsets.UTF_8);
    }

    private List<RowPlan> analyze(String tenant, ProductionImportType type, CsvDocument document) {
        Set<String> importedLineCodes = type == ProductionImportType.LINES
                ? document.rows().stream().map(row -> normalized(row.values().get("CODE")))
                .filter(Objects::nonNull).collect(java.util.stream.Collectors.toSet()) : Set.of();
        WorkforceReferenceService.CodeLookup workforceReferences = workforce.newCodeLookup();
        List<RowPlan> plans = new ArrayList<>();
        for (CsvRow row : document.rows()) {
            String key = key(type, row.values());
            try {
                plans.add(validateRow(tenant, type, row, importedLineCodes, workforceReferences));
            } catch (BadRequestException | ImportValidationException exception) {
                plans.add(rejected(row, key, exception.getMessage()));
            }
        }
        plans = rejectDuplicates(plans, plan -> identityKey(type, plan.data()),
                "The import file contains a duplicate key.");
        plans = rejectDuplicates(plans, plan -> businessNameKey(type, plan.data()),
                "The import file contains a duplicate name on the same site or project.");
        if (type == ProductionImportType.LINES && plans.stream().noneMatch(RowPlan::blocking)) {
            Map<String, LineData> importedLines = new HashMap<>();
            plans.forEach(plan -> importedLines.put(((LineData) plan.data()).code().toLowerCase(Locale.ROOT),
                    (LineData) plan.data()));
            for (int i = 0; i < plans.size(); i++) {
                RowPlan plan = plans.get(i);
                LineData line = (LineData) plan.data();
                String issue = line.dependencies().stream()
                        .map(dependency -> importedLines.get(dependency.upstreamCode().toLowerCase(Locale.ROOT)))
                        .filter(Objects::nonNull)
                        .filter(upstream -> !upstream.active()
                                || !Objects.equals(upstream.project().getSiteId(), line.project().getSiteId()))
                        .map(upstream -> !upstream.active()
                                ? "An imported upstream production line is inactive."
                                : "An imported upstream production line belongs to another site.")
                        .findFirst().orElse(null);
                if (issue != null) {
                    plans.set(i, rejected(plan.source(), plan.key(), issue));
                }
            }
        }
        if (type == ProductionImportType.LINES && plans.stream().noneMatch(RowPlan::blocking)
                && topologicalCount(plans) != plans.size()) {
            return plans.stream().map(plan -> rejected(plan.source(), plan.key(),
                    "The production-line dependencies contain a cycle.")).toList();
        }
        if (type == ProductionImportType.LINES && plans.stream().noneMatch(RowPlan::blocking)
                && hasExistingLineCycle(tenant, plans)) {
            return plans.stream().map(plan -> rejected(plan.source(), plan.key(),
                    "The production-line dependencies would create a cycle with existing lines.")).toList();
        }
        return plans;
    }

    private boolean hasExistingLineCycle(String tenant, List<RowPlan> plans) {
        Map<Long, LineData> updatesById = new HashMap<>();
        Set<Long> targetSiteIds = new HashSet<>();
        for (RowPlan plan : plans) {
            LineData data = (LineData) plan.data();
            targetSiteIds.add(data.project().getSiteId());
            if (data.existing() != null) {
                updatesById.put(data.existing().getId(), data);
            }
        }

        for (Long siteId : targetSiteIds) {
            Map<Long, ProductionLine> siteLines = new HashMap<>();
            lines.findByTenantIgnoreCaseAndSiteId(tenant, siteId)
                    .forEach(line -> siteLines.put(line.getId(), line));
            for (LineData update : updatesById.values()) {
                if (Objects.equals(update.project().getSiteId(), siteId)) {
                    siteLines.put(update.existing().getId(), update.existing());
                } else {
                    siteLines.remove(update.existing().getId());
                }
            }

            Map<String, Long> idsByCode = new HashMap<>();
            Map<Long, String> names = new HashMap<>();
            siteLines.values().forEach(line -> {
                idsByCode.put(line.getCode().toLowerCase(Locale.ROOT), line.getId());
                names.put(line.getId(), line.getName());
            });
            Map<Long, List<Long>> upstreams = new HashMap<>();
            for (ProductionLine line : siteLines.values()) {
                LineData update = updatesById.get(line.getId());
                List<Long> upstreamIds;
                if (update == null) {
                    upstreamIds = line.getDependencies() == null ? List.of()
                            : line.getDependencies().stream().map(LineDependency::getUpstreamLineId).toList();
                } else {
                    upstreamIds = update.dependencies().stream()
                            .map(dependency -> idsByCode.get(dependency.upstreamCode().toLowerCase(Locale.ROOT)))
                            .filter(Objects::nonNull).toList();
                }
                upstreams.put(line.getId(), upstreamIds);
            }
            for (LineData update : updatesById.values()) {
                if (Objects.equals(update.project().getSiteId(), siteId)
                        && LineDependencyGraph.findCycle(upstreams, names, update.existing().getId()).isPresent()) {
                    return true;
                }
            }
        }
        return false;
    }

    private List<RowPlan> rejectDuplicates(List<RowPlan> plans, Function<RowPlan, String> key,
                                           String message) {
        Map<String, List<Integer>> indicesByKey = new HashMap<>();
        for (int i = 0; i < plans.size(); i++) {
            RowPlan plan = plans.get(i);
            if (!plan.blocking() && plan.data() != null) {
                String value = key.apply(plan);
                if (value != null) {
                    indicesByKey.computeIfAbsent(value, ignored -> new ArrayList<>()).add(i);
                }
            }
        }
        List<RowPlan> result = new ArrayList<>(plans);
        for (List<Integer> indices : indicesByKey.values()) {
            if (indices.size() > 1) {
                for (int index : indices) {
                    RowPlan duplicate = plans.get(index);
                    result.set(index, rejected(duplicate.source(), duplicate.key(), message));
                }
            }
        }
        return result;
    }

    private String identityKey(ProductionImportType type, Object data) {
        if (data == null) {
            return null;
        }
        return switch (type) {
            case PROJECTS -> ((ProjectData) data).code().toLowerCase(Locale.ROOT);
            case LINES -> ((LineData) data).code().toLowerCase(Locale.ROOT);
            case ORDERS -> {
                OrderData order = (OrderData) data;
                yield order.project().getSiteId() + ":" + order.reference().toLowerCase(Locale.ROOT);
            }
            case MATERIALS -> ((MaterialData) data).code().toLowerCase(Locale.ROOT);
            case DELIVERIES -> ((DeliveryData) data).reference().toLowerCase(Locale.ROOT);
        };
    }

    private String businessNameKey(ProductionImportType type, Object data) {
        return switch (type) {
            case PROJECTS -> {
                ProjectData project = (ProjectData) data;
                yield project.site().getId() + ":" + project.name().toLowerCase(Locale.ROOT);
            }
            case LINES -> {
                LineData line = (LineData) data;
                yield line.project().getSiteId() + ":" + line.name().toLowerCase(Locale.ROOT);
            }
            case MATERIALS -> {
                MaterialData material = (MaterialData) data;
                yield material.site().getId() + ":" + material.name().toLowerCase(Locale.ROOT);
            }
            default -> null;
        };
    }

    private RowPlan validateRow(String tenant, ProductionImportType type, CsvRow row, Set<String> importedLineCodes,
                                WorkforceReferenceService.CodeLookup workforceReferences) {
        Object data;
        boolean update;
        String key;
        switch (type) {
            case PROJECTS -> {
                ProjectData value = projectData(tenant, row.values(), workforceReferences);
                data = value;
                update = value.existing() != null;
                key = value.code();
            }
            case LINES -> {
                LineData value = lineData(tenant, row.values(), importedLineCodes, workforceReferences);
                data = value;
                update = value.existing() != null;
                key = value.code();
            }
            case ORDERS -> {
                OrderData value = orderData(tenant, row.values());
                data = value;
                update = value.existing() != null;
                key = value.reference();
            }
            case MATERIALS -> {
                MaterialData value = materialData(tenant, row.values(), workforceReferences);
                data = value;
                update = value.existing() != null;
                key = value.code();
            }
            case DELIVERIES -> {
                DeliveryData value = deliveryData(tenant, row.values(), workforceReferences);
                data = value;
                update = value.existing() != null;
                key = value.reference();
            }
            default -> throw new BadRequestException("Unsupported production import type.");
        }
        return new RowPlan(row, key, update ? "UPDATE" : "CREATE", false,
                update ? "Will update the existing record." : "Will create a new record.", data);
    }

    private ProjectData projectData(String tenant, Map<String, String> row,
                                    WorkforceReferenceService.CodeLookup workforceReferences) {
        String code = code(required(row, "CODE"), "CODE");
        SiteDto site = workforceReferences.requireActiveSiteCode(
                code(required(row, "SITE_CODE"), "SITE_CODE"));
        String name = bounded(required(row, "NAME"), "NAME", 100);
        ProductionPriority priority = enumValue(ProductionPriority.class, required(row, "PRIORITY"), "PRIORITY");
        LocalDate dueDate = date(optional(row, "DUE_DATE"), "DUE_DATE");
        String color = optional(row, "COLOR");
        if (color != null && !color.matches("^#[0-9A-Fa-f]{6}$")) {
            throw invalid("COLOR must use #RRGGBB.");
        }
        boolean active = booleanValue(optional(row, "ACTIVE"), true, "ACTIVE");
        Project existing = projects.findByTenantIgnoreCaseAndCodeIgnoreCase(tenant, code).orElse(null);
        if (existing != null && !Objects.equals(existing.getSiteId(), site.getId())
                && (!lines.findByTenantIgnoreCaseAndProjectId(tenant, existing.getId()).isEmpty()
                || !orders.findByTenantIgnoreCaseAndProjectIdAndStatusIn(tenant, existing.getId(),
                EnumSet.allOf(ProductionOrderStatus.class)).isEmpty())) {
            throw invalid("A project with production lines or orders cannot be moved to another site.");
        }
        if (existing != null && !active) {
            List<ProductionOrder> openOrders = orders.findByTenantIgnoreCaseAndProjectIdAndStatusIn(tenant,
                    existing.getId(), EnumSet.of(ProductionOrderStatus.PLANNED, ProductionOrderStatus.IN_PROGRESS));
            if (!openOrders.isEmpty()) {
                throw invalid("The project cannot be deactivated while it has open orders.");
            }
            if (lines.findByTenantIgnoreCaseAndProjectId(tenant, existing.getId()).stream()
                    .anyMatch(line -> Boolean.TRUE.equals(line.getActive()))) {
                throw invalid("The project cannot be deactivated while it has active production lines.");
            }
        }
        projects.findByTenantIgnoreCaseAndSiteIdAndNameIgnoreCase(tenant, site.getId(), name)
                .filter(value -> existing == null || !Objects.equals(value.getId(), existing.getId()))
                .ifPresent(value -> {
                    throw invalid("A project with the same name already exists on this site.");
                });
        return new ProjectData(code, site, name, bounded(optional(row, "DESCRIPTION"), "DESCRIPTION", 500),
                priority, dueDate, color, active, existing);
    }

    private LineData lineData(String tenant, Map<String, String> row, Set<String> importedLineCodes,
                              WorkforceReferenceService.CodeLookup workforceReferences) {
        String code = code(required(row, "CODE"), "CODE");
        String projectCode = code(required(row, "PROJECT_CODE"), "PROJECT_CODE");
        Project project = projects.findByTenantIgnoreCaseAndCodeIgnoreCase(tenant, projectCode)
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> invalid("PROJECT_CODE does not identify an active project."));
        String name = bounded(required(row, "NAME"), "NAME", 100);
        int rate = intValue(required(row, "RATE_PER_SHIFT"), "RATE_PER_SHIFT");
        if (rate < 1) {
            throw invalid("RATE_PER_SHIFT must be at least 1.");
        }
        Long targetQuantity = optionalLong(row, "TARGET_QUANTITY");
        TargetPeriod targetPeriod = enumValue(TargetPeriod.class, optional(row, "TARGET_PERIOD"), "TARGET_PERIOD");
        if ((targetQuantity == null) != (targetPeriod == null) || (targetQuantity != null && targetQuantity < 1)) {
            throw invalid("TARGET_QUANTITY and TARGET_PERIOD must both be provided and the quantity must be positive.");
        }
        int yield = optionalInt(row, "YIELD_PERCENT", 100, "YIELD_PERCENT");
        if (yield < 1 || yield > 100) {
            throw invalid("YIELD_PERCENT must be between 1 and 100.");
        }
        String skillCode = optional(row, "SUPERVISOR_SKILL_CODE");
        Integer supervisorLevel = optionalIntNullable(row, "SUPERVISOR_MIN_LEVEL", "SUPERVISOR_MIN_LEVEL");
        SkillDto supervisorSkill = null;
        if (skillCode != null || supervisorLevel != null) {
            if (skillCode == null || supervisorLevel == null || supervisorLevel < 1 || supervisorLevel > 5) {
                throw invalid("SUPERVISOR_SKILL_CODE and SUPERVISOR_MIN_LEVEL must both be valid.");
            }
            supervisorSkill = workforceReferences.requireActiveSkillCode(code(skillCode, "SUPERVISOR_SKILL_CODE"));
        }
        List<ShiftTemplateDto> shifts = shifts(requiredOrEmpty(row, "ALLOWED_SHIFT_CODES_JSON"),
                project.getSiteId(), workforceReferences);
        List<NeedData> needs = machineNeeds(requiredOrEmpty(row, "MACHINE_NEEDS_JSON"), project.getSiteId(),
                workforceReferences);
        List<DependencyData> dependencies = dependencies(requiredOrEmpty(row, "DEPENDENCIES_JSON"));
        ProductionLine existing = lines.findByTenantIgnoreCaseAndCodeIgnoreCase(tenant, code).orElse(null);
        validateDependencies(tenant, code, project, dependencies, importedLineCodes);
        lines.findByTenantIgnoreCaseAndSiteIdAndNameIgnoreCase(tenant, project.getSiteId(), name)
                .filter(value -> existing == null || !Objects.equals(value.getId(), existing.getId()))
                .ifPresent(value -> {
                    throw invalid("A production line with the same name already exists on this site.");
                });
        if (existing != null) {
            validateKeptMaterialFlows(tenant, existing, project.getSiteId());
        }
        if (existing != null && !Objects.equals(existing.getSiteId(), project.getSiteId())
                && !lines.findDependents(tenant, existing.getId()).isEmpty()) {
            throw invalid("A production line with dependent lines cannot be moved to another site.");
        }
        if (existing != null && existing.getProject() != null
                && !Objects.equals(existing.getProject().getId(), project.getId())
                && !orders.findByTenantIgnoreCaseAndLineIdAndStatusIn(tenant, existing.getId(),
                EnumSet.allOf(ProductionOrderStatus.class)).isEmpty()) {
            throw invalid("A production line referenced by orders cannot be moved to another project.");
        }
        boolean active = booleanValue(optional(row, "ACTIVE"), true, "ACTIVE");
        if (existing != null && !active) {
            if (lines.findDependents(tenant, existing.getId()).stream()
                    .anyMatch(dependent -> Boolean.TRUE.equals(dependent.getActive()))) {
                throw invalid("The production line cannot be deactivated while active lines depend on it.");
            }
            if (!orders.findByTenantIgnoreCaseAndLineIdAndStatusIn(tenant, existing.getId(),
                    EnumSet.of(ProductionOrderStatus.PLANNED, ProductionOrderStatus.IN_PROGRESS)).isEmpty()) {
                throw invalid("The production line cannot be deactivated while it has open orders.");
            }
        }
        return new LineData(code, project, name, bounded(optional(row, "OUTPUT_LABEL"), "OUTPUT_LABEL", 100),
                bounded(optional(row, "UNIT"), "UNIT", 30), rate,
                targetQuantity, targetPeriod, yield, bounded(optional(row, "SETUP_CLASS"), "SETUP_CLASS", 50),
                supervisorSkill, supervisorLevel, shifts, needs, dependencies, active, existing);
    }

    /**
     * The import does not carry material flows: those of an existing line are kept and re-validated on save.
     */
    private void validateKeptMaterialFlows(String tenant, ProductionLine existing, Long siteId) {
        if (existing.getMaterialFlows() == null) {
            return;
        }
        for (var flow : existing.getMaterialFlows()) {
            boolean usable = materials.findByTenantIgnoreCaseAndId(tenant, flow.getMaterialId())
                    .filter(value -> Boolean.TRUE.equals(value.getActive()))
                    .filter(value -> Objects.equals(value.getSiteId(), siteId))
                    .isPresent();
            if (!usable) {
                throw invalid("A material flow of this line uses a material that is inactive or on another site.");
            }
        }
    }

    private List<ShiftTemplateDto> shifts(String json, Long siteId,
                                                   WorkforceReferenceService.CodeLookup workforceReferences) {
        if (json.isBlank()) {
            return List.of();
        }
        JsonNode values = jsonArray(json, "ALLOWED_SHIFT_CODES_JSON");
        Set<String> seen = new HashSet<>();
        List<ShiftTemplateDto> result = new ArrayList<>();
        for (JsonNode value : values) {
            if (!value.isTextual() || value.asText().isBlank()) {
                throw invalid("ALLOWED_SHIFT_CODES_JSON must contain non-empty shift codes.");
            }
            String code = code(value.asText(), "ALLOWED_SHIFT_CODES_JSON");
            if (!seen.add(code.toLowerCase(Locale.ROOT))) {
                throw invalid("ALLOWED_SHIFT_CODES_JSON contains a duplicate shift code.");
            }
            result.add(workforceReferences.requireActiveShiftCode(code, siteId));
        }
        return List.copyOf(result);
    }

    private List<NeedData> machineNeeds(String json, Long siteId,
                                        WorkforceReferenceService.CodeLookup workforceReferences) {
        if (json.isBlank()) {
            return List.of();
        }
        JsonNode values = jsonArray(json, "MACHINE_NEEDS_JSON");
        Set<String> seenNeeds = new HashSet<>();
        List<NeedData> result = new ArrayList<>();
        for (JsonNode value : values) {
            String label = bounded(jsonText(value, "label", "MACHINE_NEEDS_JSON"), "label", 100);
            if (!seenNeeds.add(label.toLowerCase(Locale.ROOT))) {
                throw invalid("MACHINE_NEEDS_JSON contains a duplicate need label.");
            }
            int count = jsonInt(value, "machineCount", "MACHINE_NEEDS_JSON");
            if (count < 1) {
                throw invalid("Each machine need count must be at least 1.");
            }
            JsonNode machinesJson = value.path("machines");
            if (!machinesJson.isArray()) {
                throw invalid("Each machine need must contain a machines array.");
            }
            Set<String> seenMachines = new HashSet<>();
            List<MachineDto> machinesForNeed = new ArrayList<>();
            List<Integer> speeds = new ArrayList<>();
            for (JsonNode machineJson : machinesJson) {
                String machineCode = code(jsonText(machineJson, "code", "MACHINE_NEEDS_JSON"), "machine code");
                if (!seenMachines.add(machineCode.toLowerCase(Locale.ROOT))) {
                    throw invalid("A machine code is repeated in a machine need.");
                }
                int speed = machineJson.path("speedPercent").isMissingNode()
                        ? 100 : jsonInt(machineJson, "speedPercent", "MACHINE_NEEDS_JSON");
                if (speed < 1 || speed > 200) {
                    throw invalid("Machine speedPercent must be between 1 and 200.");
                }
                machinesForNeed.add(workforceReferences.requireActiveMachineCode(machineCode, siteId));
                speeds.add(speed);
            }
            if (machinesForNeed.size() < count) {
                throw invalid("A machine need lists fewer compatible machines than machineCount.");
            }
            result.add(new NeedData(label, count, machinesForNeed, speeds));
        }
        return List.copyOf(result);
    }

    private List<DependencyData> dependencies(String json) {
        if (json.isBlank()) {
            return List.of();
        }
        JsonNode values = jsonArray(json, "DEPENDENCIES_JSON");
        Set<String> seen = new HashSet<>();
        List<DependencyData> result = new ArrayList<>();
        for (JsonNode value : values) {
            String upstreamCode = code(jsonText(value, "upstreamCode", "DEPENDENCIES_JSON"), "upstreamCode");
            LineDependencyType type = enumValue(LineDependencyType.class,
                    jsonText(value, "type", "DEPENDENCIES_JSON"), "dependency type");
            if (!seen.add(upstreamCode.toLowerCase(Locale.ROOT) + ":" + type)) {
                throw invalid("DEPENDENCIES_JSON contains a duplicate upstreamCode/type pair.");
            }
            Integer shiftOffset = jsonOptionalInt(value, "shiftOffset");
            Long quantityThreshold = jsonOptionalLong(value, "quantityThreshold");
            String conditionLabel = bounded(jsonOptionalText(value, "conditionLabel"), "conditionLabel", 100);
            Boolean conditionSatisfied = jsonOptionalBoolean(value, "conditionSatisfied");
            validateDependencyFields(type, shiftOffset, quantityThreshold, conditionLabel, conditionSatisfied);
            result.add(new DependencyData(upstreamCode, type, shiftOffset, quantityThreshold,
                    conditionLabel, conditionSatisfied));
        }
        return List.copyOf(result);
    }

    private void validateDependencies(String tenant, String lineCode, Project project,
                                      List<DependencyData> dependencies, Set<String> importedLineCodes) {
        for (DependencyData dependency : dependencies) {
            if (dependency.upstreamCode().equalsIgnoreCase(lineCode)) {
                throw invalid("A production line cannot depend on itself.");
            }
            ProductionLine upstream = lines.findByTenantIgnoreCaseAndCodeIgnoreCase(tenant,
                    dependency.upstreamCode()).orElse(null);
            if (importedLineCodes.contains(dependency.upstreamCode().toLowerCase(Locale.ROOT))) {
                continue;
            }
            if (upstream != null) {
                if (!Boolean.TRUE.equals(upstream.getActive())) {
                    throw invalid("An upstream production line is inactive.");
                }
                if (!Objects.equals(upstream.getSiteId(), project.getSiteId())) {
                    throw invalid("An upstream production line belongs to another site.");
                }
            } else if (!importedLineCodes.contains(dependency.upstreamCode().toLowerCase(Locale.ROOT))) {
                throw invalid("An upstream production line code was not found.");
            }
        }
    }

    private OrderData orderData(String tenant, Map<String, String> row) {
        String reference = bounded(required(row, "REFERENCE"), "REFERENCE", 50);
        Project project = projects.findByTenantIgnoreCaseAndCodeIgnoreCase(tenant,
                        code(required(row, "PROJECT_CODE"), "PROJECT_CODE"))
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> invalid("PROJECT_CODE does not identify an active project."));
        ProductionLine line = lines.findByTenantIgnoreCaseAndCodeIgnoreCase(tenant,
                        code(required(row, "LINE_CODE"), "LINE_CODE"))
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> invalid("LINE_CODE does not identify an active production line."));
        if (line.getProject() == null || !Objects.equals(line.getProject().getId(), project.getId())) {
            throw invalid("LINE_CODE does not belong to PROJECT_CODE.");
        }
        ProductionOrder existing = orders.findByTenantIgnoreCaseAndSiteIdAndReferenceIgnoreCase(tenant,
                project.getSiteId(), reference).orElse(null);
        long quantity = longValue(required(row, "QUANTITY"), "QUANTITY");
        if (quantity < 1) {
            throw invalid("QUANTITY must be at least 1.");
        }
        LocalDate dueDate = date(required(row, "DUE_DATE"), "DUE_DATE");
        if (existing == null && dueDate.isBefore(LocalDate.now())) {
            throw invalid("The due date of a new order cannot be in the past.");
        }
        ProductionPriority priority = enumValue(ProductionPriority.class, optional(row, "PRIORITY"), "PRIORITY");
        boolean splitAllowed = booleanValue(optional(row, "SPLIT_ALLOWED"), true, "SPLIT_ALLOWED");
        Long minLotSize = optionalLong(row, "MIN_LOT_SIZE");
        if (minLotSize != null && (!splitAllowed || minLotSize < 1 || minLotSize > quantity)) {
            throw invalid("MIN_LOT_SIZE must be between 1 and QUANTITY when SPLIT_ALLOWED is true.");
        }
        ProductionOrderStatus status = enumValue(ProductionOrderStatus.class, optional(row, "STATUS"), "STATUS");
        if (status == null) {
            status = ProductionOrderStatus.PLANNED;
        }
        boolean active = booleanValue(optional(row, "ACTIVE"),
                status != ProductionOrderStatus.CANCELLED, "ACTIVE");
        if (active == (status == ProductionOrderStatus.CANCELLED)) {
            throw invalid("ACTIVE must be false only when STATUS is CANCELLED.");
        }
        return new OrderData(reference, project, line, quantity, dueDate, priority, splitAllowed, minLotSize,
                status, active, existing);
    }

    private MaterialData materialData(String tenant, Map<String, String> row,
                                      WorkforceReferenceService.CodeLookup workforceReferences) {
        String code = code(required(row, "CODE"), "CODE");
        SiteDto site = workforceReferences.requireActiveSiteCode(
                code(required(row, "SITE_CODE"), "SITE_CODE"));
        String name = bounded(required(row, "NAME"), "NAME", 100);
        MaterialKind kind = enumValue(MaterialKind.class, required(row, "KIND"), "KIND");
        String unit = bounded(required(row, "UNIT"), "UNIT", 30);
        BigDecimal initial = decimal(required(row, "INITIAL_STOCK"), "INITIAL_STOCK");
        BigDecimal min = decimal(optional(row, "MIN_STOCK"), "MIN_STOCK");
        BigDecimal max = decimal(optional(row, "MAX_STOCK"), "MAX_STOCK");
        int loss = optionalInt(row, "LOSS_PERCENT", 0, "LOSS_PERCENT");
        if (initial.signum() < 0 || (min != null && min.signum() < 0)
                || (max != null && max.signum() < 0) || loss < 0 || loss > 100) {
            throw invalid("Stock values must be non-negative and LOSS_PERCENT between 0 and 100.");
        }
        if ((min != null && min.compareTo(initial) > 0) || (max != null && max.compareTo(initial) < 0)
                || (min != null && max != null && min.compareTo(max) > 0)) {
            throw invalid("Stock must satisfy MIN_STOCK <= INITIAL_STOCK <= MAX_STOCK.");
        }
        boolean active = booleanValue(optional(row, "ACTIVE"), true, "ACTIVE");
        Material existing = materials.findByTenantIgnoreCaseAndCodeIgnoreCase(tenant, code).orElse(null);
        materials.findByTenantIgnoreCaseAndSiteIdAndNameIgnoreCase(tenant, site.getId(), name)
                .filter(value -> existing == null || !Objects.equals(value.getId(), existing.getId()))
                .ifPresent(value -> {
                    throw invalid("A material with the same name already exists on this site.");
                });
        if (existing != null) {
            materialService.siteOrUnitChangeIssue(tenant, existing, site.getId(), unit).ifPresent(issue -> {
                throw invalid(issue);
            });
            if (!active && Boolean.TRUE.equals(existing.getActive())) {
                materialService.deactivationIssue(tenant, existing).ifPresent(issue -> {
                    throw invalid(issue);
                });
            }
        }
        return new MaterialData(code, site, name, kind, unit, initial, min, max, loss, active, existing);
    }

    private DeliveryData deliveryData(String tenant, Map<String, String> row,
                                      WorkforceReferenceService.CodeLookup workforceReferences) {
        String reference = bounded(required(row, "REFERENCE"), "REFERENCE", 100);
        Material material = materials.findByTenantIgnoreCaseAndCodeIgnoreCase(tenant,
                        code(required(row, "MATERIAL_CODE"), "MATERIAL_CODE"))
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> invalid("MATERIAL_CODE does not identify an active material."));
        LocalDate deliveryDate = date(required(row, "DELIVERY_DATE"), "DELIVERY_DATE");
        String shiftCode = optional(row, "SHIFT_CODE");
        ShiftTemplateDto shift = shiftCode == null ? null
                : workforceReferences.requireActiveShiftCode(code(shiftCode, "SHIFT_CODE"), material.getSiteId());
        BigDecimal quantity = decimal(required(row, "QUANTITY"), "QUANTITY");
        if (quantity.signum() <= 0) {
            throw invalid("QUANTITY must be greater than zero.");
        }
        MaterialDeliveryStatus status = enumValue(MaterialDeliveryStatus.class,
                optional(row, "STATUS"), "STATUS");
        if (status == null) {
            status = MaterialDeliveryStatus.EXPECTED;
        }
        int delayHours = optionalInt(row, "DELAY_HOURS", 0, "DELAY_HOURS");
        if (delayHours < 0) {
            throw invalid("DELAY_HOURS cannot be negative.");
        }
        MaterialDelivery existing = deliveries.findByTenantIgnoreCaseAndReferenceIgnoreCase(tenant, reference)
                .orElse(null);
        return new DeliveryData(reference, material, deliveryDate, shift, quantity, status, delayHours, existing);
    }

    private boolean applyRow(String tenant, ProductionImportType type, Object data) {
        return switch (type) {
            case PROJECTS -> saveProject(tenant, (ProjectData) data);
            case LINES -> saveLine(tenant, (LineData) data);
            case ORDERS -> saveOrder(tenant, (OrderData) data);
            case MATERIALS -> saveMaterial(tenant, (MaterialData) data);
            case DELIVERIES -> saveDelivery(tenant, (DeliveryData) data);
        };
    }

    private boolean saveProject(String tenant, ProjectData data) {
        Project project = data.existing() == null ? new Project() : data.existing();
        project.setCode(data.code());
        project.setSiteId(data.site().getId());
        project.setName(data.name());
        project.setDescription(data.description());
        project.setPriority(data.priority());
        project.setDueDate(data.dueDate());
        project.setColor(data.color());
        project.setActive(data.active());
        if (data.existing() == null) {
            projectService.create(tenant, project);
            return false;
        }
        projectService.update(tenant, project);
        return true;
    }

    private boolean saveLine(String tenant, LineData data) {
        ProductionLine line = data.existing() == null ? new ProductionLine() : data.existing();
        line.setCode(data.code());
        line.setProject(data.project());
        line.setName(data.name());
        line.setOutputLabel(data.outputLabel());
        line.setUnit(data.unit());
        line.setRatePerShift(data.ratePerShift());
        line.setTargetQuantity(data.targetQuantity());
        line.setTargetPeriod(data.targetPeriod());
        line.setYieldPercent(data.yieldPercent());
        line.setSetupClass(data.setupClass());
        line.setSupervisorSkillId(data.supervisorSkill() == null ? null : data.supervisorSkill().getId());
        line.setSupervisorMinLevel(data.supervisorMinLevel());
        line.setAllowedShifts(data.shifts().stream()
                .map(shift -> new LineShift(shift.getId(), shift.getName())).toList());
        List<LineMachineNeed> machineNeeds = new ArrayList<>();
        List<LineNeedMachine> compatibleMachines = new ArrayList<>();
        for (NeedData need : data.needs()) {
            machineNeeds.add(new LineMachineNeed(need.label(), need.machineCount()));
            for (int i = 0; i < need.machines().size(); i++) {
                MachineDto machine = need.machines().get(i);
                compatibleMachines.add(new LineNeedMachine(need.label(), machine.getId(), machine.getCode(),
                        machine.getName(), need.speeds().get(i)));
            }
        }
        line.setMachineNeeds(machineNeeds);
        line.setNeedMachines(compatibleMachines);
        List<LineDependency> dependencies = new ArrayList<>();
        for (DependencyData dependency : data.dependencies()) {
            ProductionLine upstream = lines.findByTenantIgnoreCaseAndCodeIgnoreCase(tenant,
                            dependency.upstreamCode())
                    .orElseThrow(() -> invalid("The upstream line " + dependency.upstreamCode()
                            + " must be imported before its dependent line."));
            dependencies.add(new LineDependency(upstream.getId(), upstream.getCode(), upstream.getName(),
                    dependency.type(), dependency.shiftOffset(), dependency.quantityThreshold(),
                    dependency.conditionLabel(), dependency.conditionSatisfied()));
        }
        line.setDependencies(dependencies);
        line.setActive(data.active());
        if (data.existing() == null) {
            lineService.create(tenant, line);
            return false;
        }
        lineService.update(tenant, line);
        return true;
    }

    private boolean saveOrder(String tenant, OrderData data) {
        ProductionOrder order = data.existing() == null ? new ProductionOrder() : data.existing();
        order.setReference(data.reference());
        order.setProject(data.project());
        order.setLine(data.line());
        order.setQuantity(data.quantity());
        order.setDueDate(data.dueDate());
        order.setPriority(data.priority());
        order.setSplitAllowed(data.splitAllowed());
        order.setMinLotSize(data.minLotSize());
        order.setStatus(data.status());
        order.setActive(data.active());
        if (data.existing() == null) {
            orderService.create(tenant, order);
            return false;
        }
        orderService.update(tenant, order);
        return true;
    }

    private boolean saveMaterial(String tenant, MaterialData data) {
        Material material = data.existing() == null ? new Material() : data.existing();
        material.setCode(data.code());
        material.setSiteId(data.site().getId());
        material.setSiteCode(data.site().getCode());
        material.setSiteName(data.site().getName());
        material.setName(data.name());
        material.setKind(data.kind());
        material.setUnit(data.unit());
        material.setInitialStock(data.initialStock());
        material.setMinStock(data.minStock());
        material.setMaxStock(data.maxStock());
        material.setLossPercent(data.lossPercent());
        material.setActive(data.active());
        if (data.existing() == null) {
            materialService.create(tenant, material);
            return false;
        }
        materialService.update(tenant, material);
        return true;
    }

    private boolean saveDelivery(String tenant, DeliveryData data) {
        MaterialDelivery delivery = data.existing() == null ? new MaterialDelivery() : data.existing();
        delivery.setTenant(tenant);
        delivery.setReference(data.reference());
        delivery.setMaterial(data.material());
        delivery.setDeliveryDate(data.deliveryDate());
        delivery.setShiftTemplateId(data.shift() == null ? null : data.shift().getId());
        delivery.setShiftName(data.shift() == null ? null : data.shift().getName());
        delivery.setQuantity(data.quantity());
        delivery.setStatus(data.status());
        delivery.setDelayHours(data.delayHours());
        deliveries.save(delivery);
        return data.existing() != null;
    }

    private List<RowPlan> topologicalOrder(List<RowPlan> plans) {
        Map<String, RowPlan> byCode = new LinkedHashMap<>();
        plans.forEach(plan -> byCode.put(plan.key().toLowerCase(Locale.ROOT), plan));
        Map<String, Integer> indegree = new HashMap<>();
        Map<String, List<String>> dependents = new HashMap<>();
        byCode.keySet().forEach(code -> indegree.put(code, 0));
        for (RowPlan plan : plans) {
            LineData data = (LineData) plan.data();
            String downstream = data.code().toLowerCase(Locale.ROOT);
            for (DependencyData dependency : data.dependencies()) {
                String upstream = dependency.upstreamCode().toLowerCase(Locale.ROOT);
                if (byCode.containsKey(upstream)) {
                    indegree.compute(downstream, (ignored, count) -> count + 1);
                    dependents.computeIfAbsent(upstream, ignored -> new ArrayList<>()).add(downstream);
                }
            }
        }
        Deque<String> ready = new ArrayDeque<>();
        indegree.forEach((code, count) -> {
            if (count == 0) {
                ready.addLast(code);
            }
        });
        List<RowPlan> result = new ArrayList<>();
        while (!ready.isEmpty()) {
            String code = ready.removeFirst();
            result.add(byCode.get(code));
            for (String dependent : dependents.getOrDefault(code, List.of())) {
                int remaining = indegree.compute(dependent, (ignored, count) -> count - 1);
                if (remaining == 0) {
                    ready.addLast(dependent);
                }
            }
        }
        return result;
    }

    private int topologicalCount(List<RowPlan> plans) {
        return topologicalOrder(plans).size();
    }

    private ProductionImportReportDto report(ProductionImportType type, boolean simulation, List<RowPlan> plans) {
        List<ProductionImportRowDto> rows = plans.stream()
                .sorted(java.util.Comparator.comparingInt(plan -> plan.source().rowNumber()))
                .map(plan -> new ProductionImportRowDto(plan.source().rowNumber(), plan.key(), plan.action(),
                        plan.blocking(), plan.message()))
                .toList();
        int created = (int) rows.stream().filter(row -> "CREATE".equals(row.action())
                || "CREATED".equals(row.action())).count();
        int updated = (int) rows.stream().filter(row -> "UPDATE".equals(row.action())
                || "UPDATED".equals(row.action())).count();
        int rejected = (int) rows.stream().filter(row -> "REJECTED".equals(row.action())).count();
        return new ProductionImportReportDto(type, simulation, rows.size(), created, updated, rejected, rows);
    }

    private RowPlan rejected(CsvRow source, String key, String message) {
        return new RowPlan(source, key, "REJECTED", true, message, null);
    }

    private String key(ProductionImportType type, Map<String, String> row) {
        String column = type == ProductionImportType.ORDERS || type == ProductionImportType.DELIVERIES
                ? "REFERENCE" : "CODE";
        String value = row.get(column);
        return value == null || value.isBlank() ? null : value.trim();
    }

    private CsvDocument read(ProductionImportType type, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("A non-empty CSV file is required.");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            throw new BadRequestException("The CSV file exceeds the 10 MB limit.");
        }
        String text;
        try {
            text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(file.getBytes())).toString();
        } catch (IOException exception) {
            throw new BadRequestException("The file must be valid UTF-8 CSV.");
        }
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1);
        }
        List<List<String>> records = parseCsv(text);
        if (records.isEmpty()) {
            throw new BadRequestException("The CSV file is empty.");
        }
        List<String> header = records.get(0).stream()
                .map(value -> value.trim().toUpperCase(Locale.ROOT)).toList();
        List<String> expected = headers(type);
        if (header.size() != new LinkedHashSet<>(header).size()
                || !new HashSet<>(header).equals(new HashSet<>(expected))) {
            throw new BadRequestException("CSV headers must be exactly: " + String.join(";", expected));
        }
        List<CsvRow> rows = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            List<String> record = records.get(i);
            if (record.stream().allMatch(String::isBlank)) {
                continue;
            }
            if (record.size() != header.size()) {
                throw new BadRequestException("CSV record " + (i + 1) + " has the wrong number of columns.");
            }
            Map<String, String> values = new LinkedHashMap<>();
            for (int j = 0; j < header.size(); j++) {
                values.put(header.get(j), record.get(j).trim());
            }
            rows.add(new CsvRow(i + 1, values));
            if (rows.size() > MAX_DATA_ROWS) {
                throw new BadRequestException("The CSV file cannot contain more than 5,000 data rows.");
            }
        }
        if (rows.isEmpty()) {
            throw new BadRequestException("The CSV file contains no data rows.");
        }
        return new CsvDocument(rows);
    }

    private List<List<String>> parseCsv(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        boolean afterQuote = false;
        for (int i = 0; i < text.length(); i++) {
            char current = text.charAt(i);
            if (quoted) {
                if (current == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        cell.append('"');
                        i++;
                    } else {
                        quoted = false;
                        afterQuote = true;
                    }
                } else {
                    cell.append(current);
                }
            } else if (current == ';') {
                row.add(cell.toString());
                cell.setLength(0);
                afterQuote = false;
            } else if (current == '\r' || current == '\n') {
                if (current == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                row.add(cell.toString());
                cell.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
                afterQuote = false;
            } else if (current == '"' && cell.length() == 0 && !afterQuote) {
                quoted = true;
            } else if (current == '"' || afterQuote) {
                throw new BadRequestException("The CSV contains an invalid quote or characters after a quoted value.");
            } else {
                cell.append(current);
            }
        }
        if (quoted) {
            throw new BadRequestException("The CSV contains an unterminated quoted value.");
        }
        if (cell.length() > 0 || !row.isEmpty() || afterQuote) {
            row.add(cell.toString());
            rows.add(row);
        }
        return rows;
    }

    private List<String> headers(ProductionImportType type) {
        return switch (type) {
            case PROJECTS -> List.of("CODE", "SITE_CODE", "NAME", "DESCRIPTION", "PRIORITY", "DUE_DATE", "COLOR",
                    "ACTIVE");
            case LINES -> List.of("CODE", "PROJECT_CODE", "NAME", "OUTPUT_LABEL", "UNIT", "RATE_PER_SHIFT",
                    "TARGET_QUANTITY", "TARGET_PERIOD", "YIELD_PERCENT", "SETUP_CLASS", "SUPERVISOR_SKILL_CODE",
                    "SUPERVISOR_MIN_LEVEL", "ALLOWED_SHIFT_CODES_JSON", "MACHINE_NEEDS_JSON", "DEPENDENCIES_JSON",
                    "ACTIVE");
            case ORDERS -> List.of("REFERENCE", "PROJECT_CODE", "LINE_CODE", "QUANTITY", "DUE_DATE", "PRIORITY",
                    "SPLIT_ALLOWED", "MIN_LOT_SIZE", "STATUS", "ACTIVE");
            case MATERIALS -> List.of("CODE", "SITE_CODE", "NAME", "KIND", "UNIT", "INITIAL_STOCK", "MIN_STOCK",
                    "MAX_STOCK", "LOSS_PERCENT", "ACTIVE");
            case DELIVERIES -> List.of("REFERENCE", "MATERIAL_CODE", "DELIVERY_DATE", "SHIFT_CODE", "QUANTITY",
                    "STATUS", "DELAY_HOURS");
        };
    }

    private List<String> example(ProductionImportType type) {
        return switch (type) {
            case PROJECTS -> List.of("PRJ-EXAMPLE", "SITE-EXAMPLE", "Project example", "", "NORMAL",
                    "2027-01-31", "#3B82F6", "true");
            case LINES -> List.of("LIN-EXAMPLE", "PRJ-EXAMPLE", "Line example", "Widget", "unit", "10", "", "",
                    "100", "", "", "", "[\"SHIFT-EXAMPLE\"]",
                    "[{\"label\":\"cutting\",\"machineCount\":1,\"machines\":[{\"code\":\"MACHINE-EXAMPLE\","
                            + "\"speedPercent\":100}]}]", "[]", "true");
            case ORDERS -> List.of("ORDER-EXAMPLE", "PRJ-EXAMPLE", "LIN-EXAMPLE", "10", "2027-01-31",
                    "NORMAL", "true", "", "PLANNED", "true");
            case MATERIALS -> List.of("MAT-EXAMPLE", "SITE-EXAMPLE", "Raw material", "RAW", "kg", "1000",
                    "100", "5000", "0", "true");
            case DELIVERIES -> List.of("DEL-EXAMPLE", "MAT-EXAMPLE", "2027-01-01", "", "50", "EXPECTED", "0");
        };
    }

    private String csvCell(String value) {
        if (value.contains(";") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private JsonNode jsonArray(String value, String field) {
        try {
            JsonNode result = objectMapper.readTree(value);
            if (result == null || !result.isArray()) {
                throw invalid(field + " must be a JSON array.");
            }
            return result;
        } catch (JsonProcessingException exception) {
            throw invalid(field + " contains invalid JSON.");
        }
    }

    private String jsonText(JsonNode node, String field, String source) {
        JsonNode value = node.path(field);
        if (!value.isTextual() || value.asText().isBlank()) {
            throw invalid(source + " requires a non-empty " + field + ".");
        }
        return value.asText().trim();
    }

    private int jsonInt(JsonNode node, String field, String source) {
        JsonNode value = node.path(field);
        if (!value.isIntegralNumber() || !value.canConvertToInt()) {
            throw invalid(source + " requires an integer " + field + ".");
        }
        return value.asInt();
    }

    private Integer jsonOptionalInt(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        if (!value.isIntegralNumber() || !value.canConvertToInt()) {
            throw invalid(field + " must be an integer.");
        }
        return value.asInt();
    }

    private Long jsonOptionalLong(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        if (!value.isIntegralNumber() || !value.canConvertToLong()) {
            throw invalid(field + " must be an integer.");
        }
        return value.asLong();
    }

    private String jsonOptionalText(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        if (!value.isTextual()) {
            throw invalid(field + " must be text.");
        }
        return value.asText().isBlank() ? null : value.asText().trim();
    }

    private Boolean jsonOptionalBoolean(JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isMissingNode() || value.isNull()) {
            return null;
        }
        if (!value.isBoolean()) {
            throw invalid(field + " must be a boolean.");
        }
        return value.asBoolean();
    }

    private void validateDependencyFields(LineDependencyType type, Integer offset, Long threshold,
                                          String label, Boolean satisfied) {
        switch (type) {
            case SEQUENTIAL -> {
                if (threshold != null || label != null || satisfied != null) {
                    throw invalid("A sequential dependency accepts only shiftOffset.");
                }
                if (offset != null && offset < 0) {
                    throw invalid("A sequential shiftOffset cannot be negative.");
                }
            }
            case TEMPORAL -> {
                if (threshold != null || label != null || satisfied != null) {
                    throw invalid("A temporal dependency accepts only shiftOffset.");
                }
                if (offset == null || offset < 1) {
                    throw invalid("A temporal dependency requires shiftOffset >= 1.");
                }
            }
            case QUANTITY -> {
                if (offset != null || label != null || satisfied != null) {
                    throw invalid("A quantity dependency accepts only quantityThreshold.");
                }
                if (threshold == null || threshold < 1) {
                    throw invalid("A quantity dependency requires quantityThreshold >= 1.");
                }
            }
            case CONDITIONAL -> {
                if (offset != null || threshold != null) {
                    throw invalid("A conditional dependency accepts conditionLabel and conditionSatisfied only.");
                }
                if (label == null || label.isBlank()) {
                    throw invalid("A conditional dependency requires conditionLabel.");
                }
            }
            case SIMULTANEOUS -> {
                if (offset != null || threshold != null || label != null || satisfied != null) {
                    throw invalid("A simultaneous dependency does not accept additional fields.");
                }
            }
        }
    }

    private String required(Map<String, String> row, String field) {
        String value = optional(row, field);
        if (value == null) {
            throw invalid(field + " is required.");
        }
        return value;
    }

    private String requiredOrEmpty(Map<String, String> row, String field) {
        return Objects.toString(row.get(field), "").trim();
    }

    private String optional(Map<String, String> row, String field) {
        String value = row.get(field);
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String code(String value, String field) {
        String result = value.trim();
        if (result.length() > 20) {
            throw invalid(field + " cannot exceed 20 characters.");
        }
        return result;
    }

    private String bounded(String value, String field, int maxLength) {
        if (value != null && value.length() > maxLength) {
            throw invalid(field + " cannot exceed " + maxLength + " characters.");
        }
        return value;
    }

    private String normalized(String value) {
        return value == null || value.isBlank() ? null : value.trim().toLowerCase(Locale.ROOT);
    }

    private LocalDate date(String value, String field) {
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException exception) {
            throw invalid(field + " must use ISO date format yyyy-MM-dd.");
        }
    }

    private BigDecimal decimal(String value, String field) {
        if (value == null) {
            return null;
        }
        try {
            BigDecimal result = new BigDecimal(value.trim());
            BigDecimal normalized = result.stripTrailingZeros();
            if (normalized.scale() > 4 || normalized.precision() - normalized.scale() > 15) {
                throw invalid(field + " must fit a decimal with at most 15 integer and 4 fractional digits.");
            }
            return result;
        } catch (NumberFormatException exception) {
            throw invalid(field + " must be a decimal number using '.' as decimal separator.");
        }
    }

    private long longValue(String value, String field) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException exception) {
            throw invalid(field + " must be an integer.");
        }
    }

    private Long optionalLong(Map<String, String> row, String field) {
        String value = optional(row, field);
        return value == null ? null : longValue(value, field);
    }

    private int intValue(String value, String field) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            throw invalid(field + " must be an integer.");
        }
    }

    private int optionalInt(Map<String, String> row, String field, int fallback, String label) {
        String value = optional(row, field);
        return value == null ? fallback : intValue(value, label);
    }

    private Integer optionalIntNullable(Map<String, String> row, String field, String label) {
        String value = optional(row, field);
        return value == null ? null : intValue(value, label);
    }

    private boolean booleanValue(String value, boolean fallback, String field) {
        if (value == null) {
            return fallback;
        }
        if ("true".equalsIgnoreCase(value)) {
            return true;
        }
        if ("false".equalsIgnoreCase(value)) {
            return false;
        }
        throw invalid(field + " must be true or false.");
    }

    private <T extends Enum<T>> T enumValue(Class<T> type, String value, String field) {
        if (value == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw invalid(field + " has an unsupported value: " + value);
        }
    }

    private ImportValidationException invalid(String message) {
        return new ImportValidationException(message);
    }

    private record CsvRow(int rowNumber, Map<String, String> values) {
    }

    private record CsvDocument(List<CsvRow> rows) {
    }

    private record RowPlan(CsvRow source, String key, String action, boolean blocking, String message, Object data) {
    }

    private record ProjectData(String code, SiteDto site, String name, String description,
                               ProductionPriority priority, LocalDate dueDate, String color, boolean active,
                               Project existing) {
    }

    private record NeedData(String label, int machineCount, List<MachineDto> machines,
                            List<Integer> speeds) {
    }

    private record DependencyData(String upstreamCode, LineDependencyType type, Integer shiftOffset,
                                  Long quantityThreshold, String conditionLabel, Boolean conditionSatisfied) {
    }

    private record LineData(String code, Project project, String name, String outputLabel, String unit,
                            int ratePerShift, Long targetQuantity, TargetPeriod targetPeriod, int yieldPercent,
                            String setupClass, SkillDto supervisorSkill, Integer supervisorMinLevel,
                            List<ShiftTemplateDto> shifts, List<NeedData> needs,
                            List<DependencyData> dependencies, boolean active, ProductionLine existing) {
    }

    private record OrderData(String reference, Project project, ProductionLine line, long quantity,
                             LocalDate dueDate, ProductionPriority priority, boolean splitAllowed, Long minLotSize,
                             ProductionOrderStatus status, boolean active, ProductionOrder existing) {
    }

    private record MaterialData(String code, SiteDto site, String name, MaterialKind kind, String unit,
                                BigDecimal initialStock, BigDecimal minStock, BigDecimal maxStock, int lossPercent,
                                boolean active, Material existing) {
    }

    private record DeliveryData(String reference, Material material, LocalDate deliveryDate,
                                ShiftTemplateDto shift, BigDecimal quantity, MaterialDeliveryStatus status,
                                int delayHours, MaterialDelivery existing) {
    }

    private static final class ImportValidationException extends RuntimeException {
        private ImportValidationException(String message) {
            super(message);
        }
    }
}
