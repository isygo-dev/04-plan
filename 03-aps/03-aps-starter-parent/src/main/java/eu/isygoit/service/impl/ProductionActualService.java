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
        ensureUnique(tenant, actual);
        ProductionActual saved = super.create(tenant, actual);
        openConditionalDependencies(tenant, saved.getLine());
        return saved;
    }

    @Override
    public ProductionActual update(String tenant, ProductionActual actual) {
        if (actual == null || actual.getId() == null) {
            throw new BadRequestException("A production actual id is required.");
        }
        actuals.findByTenantIgnoreCaseAndId(tenant, actual.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Production actual not found."));
        prepare(tenant, actual);
        ensureUnique(tenant, actual);
        return super.update(tenant, actual);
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
                        && !Boolean.TRUE.equals(dependency.getConditionSatisfied())) {
                    dependency.setConditionSatisfied(true);
                    changed = true;
                }
            }
            if (changed) {
                lines.save(downstream);
            }
        }
    }
}
