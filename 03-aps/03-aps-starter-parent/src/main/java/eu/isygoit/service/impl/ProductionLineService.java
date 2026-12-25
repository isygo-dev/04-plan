package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.dto.data.MachineDto;
import eu.isygoit.dto.data.ShiftTemplateDto;
import eu.isygoit.dto.data.SkillDto;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.enums.LineDependencyType;
import eu.isygoit.enums.LineMaterialDirection;
import eu.isygoit.enums.ProductionOrderStatus;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.LineDependency;
import eu.isygoit.model.LineMachineNeed;
import eu.isygoit.model.LineNeedMachine;
import eu.isygoit.model.LineMaterialFlow;
import eu.isygoit.model.LineShift;
import eu.isygoit.model.ProductionLine;
import eu.isygoit.model.Material;
import eu.isygoit.model.Project;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.repository.ProductionLineRepository;
import eu.isygoit.repository.ProductionOrderRepository;
import eu.isygoit.repository.MaterialRepository;
import eu.isygoit.repository.ProjectRepository;
import eu.isygoit.service.IProductionLineService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Production lines (chains). A line is saved atomically with its machine needs, compatible machines and allowed
 * shifts; every Workforce reference (machine, skill, shift) is validated and its label captured.
 */
@Slf4j
@Service
@Transactional
@InjectCodeGen(value = NextCodeService.class)
@InjectRepository(value = ProductionLineRepository.class)
public class ProductionLineService extends CodeAssignableTenantService<Long, ProductionLine, ProductionLineRepository>
        implements IProductionLineService {

    private static final String DEFAULT_UNIT = "pièce";

    private final ProjectRepository projects;
    private final WorkforceReferenceService workforce;
    private final ProductionOrderRepository orders;
    private final MaterialRepository materials;

    public ProductionLineService(ProjectRepository projects, WorkforceReferenceService workforce,
                                 ProductionOrderRepository orders, MaterialRepository materials) {
        this.projects = projects;
        this.workforce = workforce;
        this.orders = orders;
        this.materials = materials;
    }

    @Override
    public ProductionLine create(String tenant, ProductionLine line) {
        prepare(tenant, line);
        line.setId(null);
        return super.create(tenant, line);
    }

    @Override
    public ProductionLine update(String tenant, ProductionLine line) {
        if (line == null || line.getId() == null) {
            throw new BadRequestException("A production line id is required.");
        }
        repository().findByTenantIgnoreCaseAndId(tenant, line.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Production line not found with id: " + line.getId()));
        prepare(tenant, line);
        ProductionLine saved = super.update(tenant, line);
        refreshDependentLabels(tenant, saved);
        return saved;
    }

    @Override
    public void updateConditionalDependency(String tenant, Long downstreamLineId, Long upstreamLineId,
                                            boolean satisfied) {
        ProductionLine downstream = repository().findByTenantIgnoreCaseAndId(tenant, downstreamLineId)
                .orElseThrow(() -> new ObjectNotFoundException(
                        "Production line not found with id: " + downstreamLineId));
        LineDependency dependency = downstream.getDependencies() == null ? null
                : downstream.getDependencies().stream()
                .filter(value -> Objects.equals(value.getUpstreamLineId(), upstreamLineId))
                .filter(value -> value.getType() == LineDependencyType.CONDITIONAL)
                .findFirst().orElse(null);
        if (dependency == null) {
            throw new BadRequestException("The selected conditional dependency does not exist.");
        }
        dependency.setConditionSatisfied(satisfied);
        repository().save(downstream);
    }

    /**
     * Validates the line, resolves its references and refreshes the captured labels.
     */
    private void prepare(String tenant, ProductionLine line) {
        if (line == null) {
            throw new BadRequestException("A production line is required.");
        }
        line.setQualityControl(Boolean.TRUE.equals(line.getQualityControl()));
        applyProject(tenant, line);
        applyIdentity(tenant, line);
        applyTarget(line);
        applySupervisor(line);
        applyShifts(line);
        applyMachineNeeds(line);
        applyMaterialFlows(tenant, line);
        applyDependencies(tenant, line);
        if (Boolean.FALSE.equals(line.getActive()) && line.getId() != null) {
            ensureNoActiveDependents(tenant, line);
            ensureNoOpenOrders(tenant, line);
        }
    }

    private void applyProject(String tenant, ProductionLine line) {
        if (line.getProject() == null || line.getProject().getId() == null) {
            throw new BadRequestException("A project is required for the production line.");
        }
        Project project = projects.findByTenantIgnoreCaseAndId(tenant, line.getProject().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected project is unavailable for this tenant."));
        line.setProject(project);
        line.setSiteId(project.getSiteId());
        line.setSiteCode(project.getSiteCode());
        line.setSiteName(project.getSiteName());
    }

    private void applyIdentity(String tenant, ProductionLine line) {
        if (line.getName() == null || line.getName().isBlank()) {
            throw new BadRequestException("A production line name is required.");
        }
        line.setName(line.getName().trim());
        repository().findByTenantIgnoreCaseAndSiteIdAndNameIgnoreCase(tenant, line.getSiteId(), line.getName())
                .filter(existing -> !Objects.equals(existing.getId(), line.getId()))
                .ifPresent(existing -> {
                    throw new BadRequestException(
                            "A production line named '" + line.getName() + "' already exists on this site.");
                });
        line.setOutputLabel(trimToNull(line.getOutputLabel()));
        String unit = trimToNull(line.getUnit());
        line.setUnit(unit == null ? DEFAULT_UNIT : unit);
        line.setSetupClass(trimToNull(line.getSetupClass()));
        if (line.getRatePerShift() == null || line.getRatePerShift() < 1) {
            throw new BadRequestException("The output per shift must be at least 1.");
        }
        if (line.getYieldPercent() == null) {
            line.setYieldPercent(100);
        }
        if (line.getYieldPercent() < 1 || line.getYieldPercent() > 100) {
            throw new BadRequestException("The yield must be between 1 and 100 percent.");
        }
    }

    private void applyTarget(ProductionLine line) {
        boolean hasQuantity = line.getTargetQuantity() != null;
        boolean hasPeriod = line.getTargetPeriod() != null;
        if (hasQuantity != hasPeriod) {
            throw new BadRequestException("The production target needs both a quantity and a period.");
        }
        if (hasQuantity && line.getTargetQuantity() < 1) {
            throw new BadRequestException("The production target must be at least 1.");
        }
    }

    private void applySupervisor(ProductionLine line) {
        if (line.getSupervisorSkillId() == null) {
            line.setSupervisorSkillName(null);
            line.setSupervisorMinLevel(null);
            return;
        }
        if (line.getSupervisorMinLevel() == null || line.getSupervisorMinLevel() < 1
                || line.getSupervisorMinLevel() > 5) {
            throw new BadRequestException("The supervisor skill level must be between 1 and 5.");
        }
        SkillDto skill = workforce.requireActiveSkill(line.getSupervisorSkillId());
        line.setSupervisorSkillName(skill.getName());
    }

    private void applyShifts(ProductionLine line) {
        List<LineShift> normalized = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        if (line.getAllowedShifts() != null) {
            for (LineShift shift : line.getAllowedShifts()) {
                if (shift == null || shift.getShiftTemplateId() == null || !seen.add(shift.getShiftTemplateId())) {
                    throw new BadRequestException("Each allowed shift must be unique and have an id.");
                }
                ShiftTemplateDto ref = workforce.requireActiveShift(shift.getShiftTemplateId(),
                        line.getSiteId());
                normalized.add(new LineShift(ref.getId(), ref.getName()));
            }
        }
        line.setAllowedShifts(normalized);
    }

    private void applyMachineNeeds(ProductionLine line) {
        Map<String, LineMachineNeed> needsByKey = new LinkedHashMap<>();
        if (line.getMachineNeeds() != null) {
            for (LineMachineNeed need : line.getMachineNeeds()) {
                if (need == null || need.getLabel() == null || need.getLabel().isBlank()) {
                    throw new BadRequestException("Each machine need requires a label.");
                }
                if (need.getMachineCount() == null || need.getMachineCount() < 1) {
                    throw new BadRequestException("The machine count of '" + need.getLabel().trim()
                            + "' must be at least 1.");
                }
                String label = need.getLabel().trim();
                if (needsByKey.putIfAbsent(key(label), new LineMachineNeed(label, need.getMachineCount())) != null) {
                    throw new BadRequestException("The machine need '" + label + "' is declared twice.");
                }
            }
        }

        Map<Long, MachineDto> resolved = new HashMap<>();
        Map<String, Set<Long>> machinesByNeed = new HashMap<>();
        List<LineNeedMachine> normalizedMachines = new ArrayList<>();
        if (line.getNeedMachines() != null) {
            for (LineNeedMachine row : line.getNeedMachines()) {
                if (row == null || row.getNeedLabel() == null || row.getMachineId() == null) {
                    throw new BadRequestException("Each compatible machine requires a need and a machine.");
                }
                LineMachineNeed need = needsByKey.get(key(row.getNeedLabel().trim()));
                if (need == null) {
                    throw new BadRequestException("The machine need '" + row.getNeedLabel().trim()
                            + "' is not declared.");
                }
                if (!machinesByNeed.computeIfAbsent(key(need.getLabel()), k -> new HashSet<>())
                        .add(row.getMachineId())) {
                    throw new BadRequestException("A machine appears twice in the need '" + need.getLabel() + "'.");
                }
                int speed = row.getSpeedPercent() == null ? 100 : row.getSpeedPercent();
                if (speed < 1 || speed > 200) {
                    throw new BadRequestException("The machine speed must be between 1 and 200 percent.");
                }
                MachineDto machine = resolved.computeIfAbsent(row.getMachineId(),
                        id -> workforce.requireActiveMachine(id, line.getSiteId()));
                normalizedMachines.add(new LineNeedMachine(need.getLabel(), machine.getId(), machine.getCode(),
                        machine.getName(), speed));
            }
        }

        for (LineMachineNeed need : needsByKey.values()) {
            int available = machinesByNeed.getOrDefault(key(need.getLabel()), Set.of()).size();
            if (available < need.getMachineCount()) {
                throw new BadRequestException("The need '" + need.getLabel() + "' requires " + need.getMachineCount()
                        + " machine(s) but lists only " + available + " compatible machine(s).");
            }
        }
        line.setMachineNeeds(new ArrayList<>(needsByKey.values()));
        line.setNeedMachines(normalizedMachines);
    }

    private void applyMaterialFlows(String tenant, ProductionLine line) {
        List<LineMaterialFlow> normalized = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        if (line.getMaterialFlows() != null) {
            for (LineMaterialFlow flow : line.getMaterialFlows()) {
                if (flow == null || flow.getMaterialId() == null || flow.getDirection() == null
                        || flow.getQuantityPerRun() == null || flow.getQuantityPerRun().signum() <= 0) {
                    throw new BadRequestException("Each material flow requires a material, direction and positive quantity.");
                }
                if (flow.getQuantityPerRun().stripTrailingZeros().scale() > 4
                        || flow.getQuantityPerRun().setScale(4).precision() > 19) {
                    throw new BadRequestException("Material flow quantity must fit 4 decimal places.");
                }
                String key = flow.getMaterialId() + ":" + flow.getDirection();
                if (!seen.add(key)) {
                    throw new BadRequestException("A material flow direction is declared twice for the same material.");
                }
                Material material = materials.findByTenantIgnoreCaseAndId(tenant, flow.getMaterialId())
                        .filter(value -> Boolean.TRUE.equals(value.getActive()))
                        .orElseThrow(() -> new BadRequestException("The selected material is unavailable."));
                if (!Objects.equals(material.getSiteId(), line.getSiteId())) {
                    throw new BadRequestException("The material '" + material.getName()
                            + "' belongs to another site.");
                }
                if (flow.getDirection() == LineMaterialDirection.OUTPUT
                        && material.getKind() == eu.isygoit.enums.MaterialKind.COMPONENT) {
                    List<String> producers = repository().findActiveByMaterialFlow(tenant, material.getId(),
                                    LineMaterialDirection.OUTPUT).stream()
                            .filter(existing -> !Objects.equals(existing.getId(), line.getId()))
                            .map(ProductionLine::getName)
                            .sorted()
                            .toList();
                    if (!producers.isEmpty()) {
                        throw new BadRequestException("The component '" + material.getName()
                                + "' already has an OUTPUT flow on line(s): " + String.join(", ", producers) + ".");
                    }
                }
                normalized.add(new LineMaterialFlow(material.getId(), material.getCode(), material.getName(),
                        flow.getDirection(), flow.getQuantityPerRun().setScale(4)));
            }
        }
        line.setMaterialFlows(normalized);
    }

    /**
     * Validates the dependencies of the line (same site, active upstream lines, parameters of each type, no cycle) and
     * captures the labels of the upstream lines.
     */
    private void applyDependencies(String tenant, ProductionLine line) {
        List<LineDependency> normalized = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        if (line.getDependencies() != null) {
            for (LineDependency dependency : line.getDependencies()) {
                if (dependency == null || dependency.getUpstreamLineId() == null || dependency.getType() == null) {
                    throw new BadRequestException("Each dependency requires an upstream line and a type.");
                }
                if (Objects.equals(dependency.getUpstreamLineId(), line.getId())) {
                    throw new BadRequestException("A production line cannot depend on itself.");
                }
                if (!seen.add(dependency.getUpstreamLineId() + ":" + dependency.getType())) {
                    throw new BadRequestException("The same dependency is declared twice.");
                }
                ProductionLine upstream = repository()
                        .findByTenantIgnoreCaseAndId(tenant, dependency.getUpstreamLineId())
                        .orElseThrow(() -> new BadRequestException(
                                "The upstream line " + dependency.getUpstreamLineId() + " does not exist."));
                if (!Boolean.TRUE.equals(upstream.getActive())) {
                    throw new BadRequestException("The upstream line '" + upstream.getName() + "' is inactive.");
                }
                if (!Objects.equals(upstream.getSiteId(), line.getSiteId())) {
                    throw new BadRequestException(
                            "The upstream line '" + upstream.getName() + "' belongs to another site.");
                }
                normalized.add(normalizeDependency(dependency, upstream));
            }
        }
        if (line.getId() != null && !normalized.isEmpty()) {
            ensureNoCycle(tenant, line, normalized);
        }
        line.setDependencies(normalized);
    }

    private LineDependency normalizeDependency(LineDependency dependency, ProductionLine upstream) {
        LineDependencyType type = dependency.getType();
        Integer shiftOffset = null;
        Long threshold = null;
        String conditionLabel = null;
        Boolean conditionSatisfied = null;
        switch (type) {
            case SEQUENTIAL -> {
                shiftOffset = dependency.getShiftOffset() == null ? 0 : dependency.getShiftOffset();
                if (shiftOffset < 0) {
                    throw new BadRequestException("The delay of a sequential dependency cannot be negative.");
                }
            }
            case TEMPORAL -> {
                shiftOffset = dependency.getShiftOffset();
                if (shiftOffset == null || shiftOffset < 1) {
                    throw new BadRequestException("A temporal dependency requires a delay of at least 1 shift.");
                }
            }
            case QUANTITY -> {
                threshold = dependency.getQuantityThreshold();
                if (threshold == null || threshold < 1) {
                    throw new BadRequestException("A quantity dependency requires a threshold of at least 1.");
                }
            }
            case CONDITIONAL -> {
                conditionLabel = trimToNull(dependency.getConditionLabel());
                if (conditionLabel == null) {
                    throw new BadRequestException("A conditional dependency requires a condition label.");
                }
                conditionSatisfied = Boolean.TRUE.equals(dependency.getConditionSatisfied());
            }
            case SIMULTANEOUS -> {
                // no parameter
            }
        }
        return new LineDependency(upstream.getId(), upstream.getCode(), upstream.getName(), type, shiftOffset,
                threshold, conditionLabel, conditionSatisfied);
    }

    /**
     * Rejects the new dependencies when they close a cycle; the message shows the cycle, for example "A4 → A2 → A4".
     */
    private void ensureNoCycle(String tenant, ProductionLine line, List<LineDependency> newDependencies) {
        Map<Long, List<Long>> upstreams = new HashMap<>();
        Map<Long, String> names = new HashMap<>();
        for (ProductionLine other : repository().findByTenantIgnoreCaseAndSiteId(tenant, line.getSiteId())) {
            names.put(other.getId(), other.getName());
            if (!Objects.equals(other.getId(), line.getId()) && other.getDependencies() != null) {
                upstreams.put(other.getId(), other.getDependencies().stream()
                        .map(LineDependency::getUpstreamLineId).distinct().collect(Collectors.toList()));
            }
        }
        names.put(line.getId(), line.getName());
        upstreams.put(line.getId(), newDependencies.stream()
                .map(LineDependency::getUpstreamLineId).distinct().collect(Collectors.toList()));
        LineDependencyGraph.findCycle(upstreams, names, line.getId()).ifPresent(cycle -> {
            throw new BadRequestException(
                    "The dependency would create a cycle: " + String.join(" → ", cycle) + ".");
        });
    }

    private void ensureNoActiveDependents(String tenant, ProductionLine line) {
        List<String> dependents = repository().findDependents(tenant, line.getId()).stream()
                .filter(other -> Boolean.TRUE.equals(other.getActive()))
                .filter(other -> !Objects.equals(other.getId(), line.getId()))
                .map(ProductionLine::getName)
                .sorted()
                .collect(Collectors.toList());
        if (!dependents.isEmpty()) {
            throw new BadRequestException("The line '" + line.getName()
                    + "' cannot be deactivated: active lines depend on it (" + String.join(", ", dependents) + ").");
        }
    }

    private void ensureNoOpenOrders(String tenant, ProductionLine line) {
        List<String> references = orders.findByTenantIgnoreCaseAndLineIdAndStatusIn(tenant, line.getId(),
                        EnumSet.of(ProductionOrderStatus.PLANNED, ProductionOrderStatus.IN_PROGRESS)).stream()
                .map(order -> order.getReference()).sorted().collect(Collectors.toList());
        if (!references.isEmpty()) {
            throw new BadRequestException("The line '" + line.getName()
                    + "' cannot be deactivated: it has open orders (" + String.join(", ", references) + ").");
        }
    }

    /**
     * Keeps the captured labels of the downstream lines in step with a renamed upstream line.
     */
    private void refreshDependentLabels(String tenant, ProductionLine saved) {
        for (ProductionLine dependent : repository().findDependents(tenant, saved.getId())) {
            if (Objects.equals(dependent.getId(), saved.getId())) {
                continue;
            }
            boolean changed = false;
            for (LineDependency dependency : dependent.getDependencies()) {
                if (Objects.equals(dependency.getUpstreamLineId(), saved.getId())
                        && (!Objects.equals(dependency.getUpstreamLineName(), saved.getName())
                        || !Objects.equals(dependency.getUpstreamLineCode(), saved.getCode()))) {
                    dependency.setUpstreamLineName(saved.getName());
                    dependency.setUpstreamLineCode(saved.getCode());
                    changed = true;
                }
            }
            if (changed) {
                repository().save(dependent);
            }
        }
    }

    private static String key(String label) {
        return label.trim().toLowerCase(Locale.ROOT);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(ProductionLine.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("LIN")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    @Override
    public void delete(String tenant, Long id) {
        ProductionLine line = findById(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Production line not found with id: " + id));
        if (Boolean.TRUE.equals(line.getActive())) {
            ensureNoActiveDependents(tenant, line);
            ensureNoOpenOrders(tenant, line);
            line.setActive(false);
            super.update(tenant, line);
            log.info("Deactivated production line {} for tenant {}", id, tenant);
        }
    }

    @Override
    public void deleteBatch(String tenant, List<ProductionLine> lines) {
        for (ProductionLine line : lines) {
            delete(tenant, line.getId());
        }
    }

    /**
     * The generic batch operations save directly through the repository: route each item through create/update so
     * that validation and tenant isolation apply.
     */
    @Override
    public List<ProductionLine> createBatch(String tenant, List<ProductionLine> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @Override
    public List<ProductionLine> updateBatch(String tenant, List<ProductionLine> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
