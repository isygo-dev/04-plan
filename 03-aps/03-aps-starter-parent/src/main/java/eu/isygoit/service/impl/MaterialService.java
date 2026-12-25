package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.enums.LineMaterialDirection;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.Material;
import eu.isygoit.model.ProductionLine;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.repository.MaterialDeliveryRepository;
import eu.isygoit.repository.MaterialRepository;
import eu.isygoit.repository.ProductionLineRepository;
import eu.isygoit.service.IMaterialService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
@Transactional
@InjectCodeGen(value = NextCodeService.class)
@InjectRepository(value = MaterialRepository.class)
public class MaterialService extends CodeAssignableTenantService<Long, Material, MaterialRepository>
        implements IMaterialService {

    private final WorkforceReferenceService workforce;
    private final ProductionLineRepository lines;

    private final MaterialDeliveryRepository deliveries;

    public MaterialService(WorkforceReferenceService workforce, ProductionLineRepository lines,
                           MaterialDeliveryRepository deliveries) {
        this.workforce = workforce;
        this.lines = lines;
        this.deliveries = deliveries;
    }

    @Override
    public Material create(String tenant, Material material) {
        prepare(tenant, material);
        material.setId(null);
        return super.create(tenant, material);
    }

    @Override
    public Material update(String tenant, Material material) {
        if (material == null || material.getId() == null) {
            throw new BadRequestException("A material id is required.");
        }
        Material original = repository().findByTenantIgnoreCaseAndId(tenant, material.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Material not found with id: " + material.getId()));
        prepare(tenant, material);
        siteOrUnitChangeIssue(tenant, original, material.getSiteId(), material.getUnit()).ifPresent(issue -> {
            throw new BadRequestException(issue);
        });
        if (Boolean.FALSE.equals(material.getActive())) {
            ensureNoActiveFlows(tenant, material);
        }
        Material saved = super.update(tenant, material);
        refreshFlowLabels(tenant, saved);
        return saved;
    }

    private void prepare(String tenant, Material material) {
        if (material == null || material.getSiteId() == null) {
            throw new BadRequestException("A material and its site are required.");
        }
        if (material.getName() == null || material.getName().isBlank()) {
            throw new BadRequestException("A material name is required.");
        }
        if (material.getKind() == null) {
            throw new BadRequestException("A material kind is required.");
        }
        if (material.getUnit() == null || material.getUnit().isBlank()) {
            throw new BadRequestException("A material unit is required.");
        }
        if (material.getUnitPrice() != null && material.getUnitPrice().signum() < 0) {
            throw new BadRequestException("A material unit price cannot be negative.");
        }
        if (material.getLossPercent() == null) {
            material.setLossPercent(0);
        }
        if (material.getActive() == null) {
            material.setActive(true);
        }
        if (material.getInitialStock() == null || material.getInitialStock().signum() < 0
                || material.getLossPercent() == null || material.getLossPercent() < 0
                || material.getLossPercent() > 100) {
            throw new BadRequestException("Initial stock must be non-negative and loss must be between 0 and 100 percent.");
        }
        material.setName(material.getName().trim());
        material.setUnit(material.getUnit().trim());
        material.setInitialStock(normalizeQuantity(material.getInitialStock(), "initial stock"));
        if (material.getMinStock() != null) {
            material.setMinStock(normalizeQuantity(material.getMinStock(), "minimum stock"));
        }
        if (material.getMaxStock() != null) {
            material.setMaxStock(normalizeQuantity(material.getMaxStock(), "maximum stock"));
        }
        if (material.getMinStock() != null && material.getMinStock().compareTo(material.getInitialStock()) > 0
                || material.getMaxStock() != null
                && material.getMaxStock().compareTo(material.getInitialStock()) < 0
                || material.getMinStock() != null && material.getMaxStock() != null
                && material.getMinStock().compareTo(material.getMaxStock()) > 0) {
            throw new BadRequestException("Material stock must satisfy minStock <= initialStock <= maxStock.");
        }
        SiteDto site = workforce.requireActiveSite(material.getSiteId());
        material.setSiteCode(site.getCode());
        material.setSiteName(site.getName());
        repository().findByTenantIgnoreCaseAndSiteIdAndNameIgnoreCase(tenant, material.getSiteId(), material.getName())
                .filter(existing -> !Objects.equals(existing.getId(), material.getId()))
                .ifPresent(existing -> {
                    throw new BadRequestException("A material named '" + material.getName()
                            + "' already exists on this site.");
                });
    }

    private static BigDecimal normalizeQuantity(BigDecimal value, String label) {
        if (value.signum() < 0 || value.stripTrailingZeros().scale() > 4) {
            throw new BadRequestException("The " + label + " must be non-negative and fit 4 decimal places.");
        }
        BigDecimal normalized = value.setScale(4);
        if (normalized.precision() > 19) {
            throw new BadRequestException("The " + label + " must be non-negative and fit 4 decimal places.");
        }
        return normalized;
    }

    private void refreshFlowLabels(String tenant, Material material) {
        for (ProductionLine line : lines.findByMaterialFlow(tenant, material.getId())) {
            boolean changed = false;
            for (eu.isygoit.model.LineMaterialFlow flow : line.getMaterialFlows()) {
                if (Objects.equals(flow.getMaterialId(), material.getId())
                        && (!Objects.equals(flow.getMaterialCode(), material.getCode())
                        || !Objects.equals(flow.getMaterialName(), material.getName()))) {
                    flow.setMaterialCode(material.getCode());
                    flow.setMaterialName(material.getName());
                    changed = true;
                }
            }
            if (changed) {
                lines.save(line);
            }
        }
    }

    /**
     * The quantities of the flows and deliveries are expressed in the unit of the material, on its site: neither can
     * change once the material is used.
     */
    Optional<String> siteOrUnitChangeIssue(String tenant, Material current, Long siteId, String unit) {
        if (Objects.equals(current.getSiteId(), siteId) && current.getUnit().equals(unit.trim())) {
            return Optional.empty();
        }
        if (lines.findByMaterialFlow(tenant, current.getId()).isEmpty()
                && !deliveries.existsByTenantIgnoreCaseAndMaterial_Id(tenant, current.getId())) {
            return Optional.empty();
        }
        return Optional.of("The site and unit of material '" + current.getName()
                + "' cannot change while lines or deliveries use it.");
    }

    /**
     * A material consumed or produced by an active line cannot be deactivated.
     */
    Optional<String> deactivationIssue(String tenant, Material material) {
        try {
            ensureNoActiveFlows(tenant, material);
            return Optional.empty();
        } catch (BadRequestException exception) {
            return Optional.of(exception.getMessage());
        }
    }

    private void ensureNoActiveFlows(String tenant, Material material) {
        List<String> users = lines.findActiveByMaterialFlow(tenant, material.getId(), LineMaterialDirection.INPUT)
                .stream().map(ProductionLine::getName).sorted().toList();
        if (!users.isEmpty()) {
            throw new BadRequestException("Material '" + material.getName()
                    + "' cannot be deactivated while active lines consume it (" + String.join(", ", users) + ").");
        }
        List<String> producers = lines.findActiveByMaterialFlow(tenant, material.getId(), LineMaterialDirection.OUTPUT)
                .stream().map(ProductionLine::getName).sorted().toList();
        if (!producers.isEmpty()) {
            throw new BadRequestException("Material '" + material.getName()
                    + "' cannot be deactivated while active lines produce it (" + String.join(", ", producers) + ").");
        }
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(Material.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("MAT")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    @Override
    public void delete(String tenant, Long id) {
        Material material = findById(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Material not found with id: " + id));
        if (Boolean.TRUE.equals(material.getActive())) {
            ensureNoActiveFlows(tenant, material);
            material.setActive(false);
            super.update(tenant, material);
        }
    }

    /**
     * The generic batch operations save directly through the repository: route each item through create/update so
     * that validation and tenant isolation apply.
     */
    @Override
    public List<Material> createBatch(String tenant, List<Material> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @Override
    public List<Material> updateBatch(String tenant, List<Material> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @Override
    public void deleteBatch(String tenant, List<Material> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }
}
