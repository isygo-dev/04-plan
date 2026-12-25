package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CrudTenantService;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.LineShift;
import eu.isygoit.model.LineDependency;
import eu.isygoit.model.ProductionActual;
import eu.isygoit.model.ProductionLine;
import eu.isygoit.enums.LineDependencyType;
import eu.isygoit.repository.ProductionActualRepository;
import eu.isygoit.repository.ProductionLineRepository;
import eu.isygoit.service.IProductionActualService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

@Service
@Transactional
@InjectRepository(value = ProductionActualRepository.class)
public class ProductionActualService
        extends CrudTenantService<Long, ProductionActual, ProductionActualRepository>
        implements IProductionActualService {

    private final ProductionActualRepository actuals;
    private final ProductionLineRepository lines;

    public ProductionActualService(ProductionActualRepository actuals, ProductionLineRepository lines) {
        this.actuals = actuals;
        this.lines = lines;
    }

    @Override
    public ProductionActual create(String tenant, ProductionActual actual) {
        prepare(tenant, actual);
        actual.setId(null);
        ensureUnique(tenant, actual);
        ProductionActual saved = super.create(tenant, actual);
        if (hasGoodOutput(saved)) {
            openConditionalDependencies(tenant, saved.getLine());
        }
        return saved;
    }

    @Override
    public ProductionActual update(String tenant, ProductionActual actual) {
        if (actual == null || actual.getId() == null) {
            throw new BadRequestException("A production actual id is required.");
        }
        ProductionActual previous = actuals.findByTenantIgnoreCaseAndId(tenant, actual.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Production actual not found."));
        // Captured before the merge, which overwrites the managed instance.
        boolean wasGood = hasGoodOutput(previous);
        ProductionLine previousLine = previous.getLine();
        prepare(tenant, actual);
        ensureUnique(tenant, actual);
        ProductionActual saved = super.update(tenant, actual);
        if (hasGoodOutput(saved)) {
            openConditionalDependencies(tenant, saved.getLine());
        }
        if (wasGood) {
            closeIfNoGoodOutput(tenant, previousLine);
        }
        return saved;
    }

    @Override
    public void delete(String tenant, Long id) {
        ProductionActual actual = actuals.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Production actual not found."));
        boolean wasGood = hasGoodOutput(actual);
        ProductionLine line = actual.getLine();
        super.delete(tenant, id);
        if (wasGood) {
            closeIfNoGoodOutput(tenant, line);
        }
    }

    /**
     * The generic batch operations save directly through the repository: route each item through the single-item
     * operations so that validation, tenant isolation and the quality gate apply.
     */
    @Override
    public List<ProductionActual> createBatch(String tenant, List<ProductionActual> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @Override
    public List<ProductionActual> updateBatch(String tenant, List<ProductionActual> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }

    @Override
    public void deleteBatch(String tenant, List<ProductionActual> objects) {
        objects.forEach(object -> delete(tenant, object.getId()));
    }

    /**
     * The produced quantity is the good output (it is what counts against the demand); scrap is recorded apart.
     */
    private static boolean hasGoodOutput(ProductionActual actual) {
        return actual.getProducedQuantity() != null && actual.getProducedQuantity() > 0;
    }

    private void closeIfNoGoodOutput(String tenant, ProductionLine controlLine) {
        boolean stillGood = actuals
                .findByTenantIgnoreCaseAndLine_IdOrderByWorkDateDescShiftTemplateIdAsc(tenant, controlLine.getId())
                .stream().anyMatch(ProductionActualService::hasGoodOutput);
        if (!stillGood) {
            setConditionalDependencies(tenant, controlLine, false);
        }
    }

    private void prepare(String tenant, ProductionActual actual) {
        if (actual == null || actual.getLine() == null || actual.getLine().getId() == null
                || actual.getWorkDate() == null || actual.getShiftTemplateId() == null) {
            throw new BadRequestException("A production line, work date and shift are required.");
        }
        if (actual.getProducedQuantity() == null || actual.getProducedQuantity() < 0
                || actual.getScrapQuantity() != null && actual.getScrapQuantity() < 0) {
            throw new BadRequestException("Produced and scrap quantities cannot be negative.");
        }
        ProductionLine line = lines.findByTenantIgnoreCaseAndId(tenant, actual.getLine().getId())
                .orElseThrow(() -> new BadRequestException("The selected production line is unavailable."));
        boolean shiftAllowed = line.getAllowedShifts() != null && line.getAllowedShifts().stream()
                .filter(Objects::nonNull)
                .map(LineShift::getShiftTemplateId)
                .anyMatch(actual.getShiftTemplateId()::equals);
        if (!shiftAllowed) {
            throw new BadRequestException("The selected shift is not allowed for this production line.");
        }
        actual.setLine(line);
        if (actual.getScrapQuantity() == null) {
            actual.setScrapQuantity(0L);
        }
        if (actual.getComment() != null) {
            actual.setComment(actual.getComment().trim());
        }
    }

    private void ensureUnique(String tenant, ProductionActual actual) {
        actuals.findByTenantIgnoreCaseAndLine_IdAndWorkDateAndShiftTemplateId(tenant,
                        actual.getLine().getId(), actual.getWorkDate(), actual.getShiftTemplateId())
                .filter(existing -> !Objects.equals(existing.getId(), actual.getId()))
                .ifPresent(existing -> {
                    throw new BadRequestException(
                            "A production actual already exists for this line, date and shift.");
                });
    }

    private void openConditionalDependencies(String tenant, ProductionLine controlLine) {
        setConditionalDependencies(tenant, controlLine, true);
    }

    private void setConditionalDependencies(String tenant, ProductionLine controlLine, boolean satisfied) {
        if (!Boolean.TRUE.equals(controlLine.getQualityControl())) {
            return;
        }
        for (ProductionLine downstream : lines.findByTenantIgnoreCaseAndSiteId(tenant, controlLine.getSiteId())) {
            if (downstream.getDependencies() == null) {
                continue;
            }
            boolean changed = false;
            for (LineDependency dependency : downstream.getDependencies()) {
                if (dependency.getType() == LineDependencyType.CONDITIONAL
                        && Objects.equals(dependency.getUpstreamLineId(), controlLine.getId())
                        && Boolean.TRUE.equals(dependency.getConditionSatisfied()) != satisfied) {
                    dependency.setConditionSatisfied(satisfied);
                    changed = true;
                }
            }
            if (changed) {
                lines.save(downstream);
            }
        }
    }
}
