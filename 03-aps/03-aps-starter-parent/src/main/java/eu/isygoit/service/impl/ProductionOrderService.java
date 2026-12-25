package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.ProductionOrderStatus;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.ProductionLine;
import eu.isygoit.model.ProductionOrder;
import eu.isygoit.model.Project;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.repository.ProductionLineRepository;
import eu.isygoit.repository.ProductionOrderRepository;
import eu.isygoit.repository.ProjectRepository;
import eu.isygoit.service.IProductionOrderService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Customer orders. The project and the line must be active and the line must belong to the project; the site is the
 * site of the project; the reference is unique per site. An order is never deleted: cancelling it closes it.
 */
@Slf4j
@Service
@Transactional
@InjectCodeGen(value = NextCodeService.class)
@InjectRepository(value = ProductionOrderRepository.class)
public class ProductionOrderService
        extends CodeAssignableTenantService<Long, ProductionOrder, ProductionOrderRepository>
        implements IProductionOrderService {

    private final ProjectRepository projects;
    private final ProductionLineRepository lines;

    public ProductionOrderService(ProjectRepository projects, ProductionLineRepository lines) {
        this.projects = projects;
        this.lines = lines;
    }

    @Override
    public ProductionOrder create(String tenant, ProductionOrder order) {
        prepare(tenant, order, true);
        order.setId(null);
        return super.create(tenant, order);
    }

    @Override
    public ProductionOrder update(String tenant, ProductionOrder order) {
        if (order == null || order.getId() == null) {
            throw new BadRequestException("A production order id is required.");
        }
        repository().findByTenantIgnoreCaseAndId(tenant, order.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Production order not found with id: "
                        + order.getId()));
        prepare(tenant, order, false);
        return super.update(tenant, order);
    }

    private void prepare(String tenant, ProductionOrder order, boolean creation) {
        if (order == null) {
            throw new BadRequestException("A production order is required.");
        }
        if (order.getReference() == null || order.getReference().isBlank()) {
            throw new BadRequestException("An order reference is required.");
        }
        order.setReference(order.getReference().trim());
        if (order.getProject() == null || order.getProject().getId() == null
                || order.getLine() == null || order.getLine().getId() == null) {
            throw new BadRequestException("A project and a production line are required for the order.");
        }
        Project project = projects.findByTenantIgnoreCaseAndId(tenant, order.getProject().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected project is unavailable for this tenant."));
        ProductionLine line = lines.findByTenantIgnoreCaseAndId(tenant, order.getLine().getId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException(
                        "The selected production line is unavailable for this tenant."));
        if (line.getProject() == null || !Objects.equals(line.getProject().getId(), project.getId())) {
            throw new BadRequestException("The production line '" + line.getName()
                    + "' does not belong to the project '" + project.getName() + "'.");
        }
        order.setProject(project);
        order.setLine(line);
        order.setSiteId(project.getSiteId());
        repository().findByTenantIgnoreCaseAndSiteIdAndReferenceIgnoreCase(tenant, order.getSiteId(),
                        order.getReference())
                .filter(existing -> !Objects.equals(existing.getId(), order.getId()))
                .ifPresent(existing -> {
                    throw new BadRequestException(
                            "An order with the reference '" + order.getReference() + "' already exists on this site.");
                });
        if (order.getQuantity() == null || order.getQuantity() < 1) {
            throw new BadRequestException("The quantity of the order must be at least 1.");
        }
        if (order.getDueDate() == null) {
            throw new BadRequestException("A due date is required for the order.");
        }
        if (creation && order.getDueDate().isBefore(LocalDate.now())) {
            throw new BadRequestException("The due date of a new order cannot be in the past.");
        }
        if (order.getPriority() == null) {
            order.setPriority(project.getPriority());
        }
        if (order.getSplitAllowed() == null) {
            order.setSplitAllowed(true);
        }
        if (!order.getSplitAllowed()) {
            order.setMinLotSize(null);
        } else if (order.getMinLotSize() != null
                && (order.getMinLotSize() < 1 || order.getMinLotSize() > order.getQuantity())) {
            throw new BadRequestException("The minimum lot size must be between 1 and the quantity of the order.");
        }
        if (order.getStatus() == null) {
            order.setStatus(ProductionOrderStatus.PLANNED);
        }
        order.setActive(order.getStatus() != ProductionOrderStatus.CANCELLED);
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(ProductionOrder.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("ORD")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    /**
     * Deleting an order cancels it (closes it, inactive): the history of the orders is kept.
     */
    @Override
    public void delete(String tenant, Long id) {
        ProductionOrder order = findById(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Production order not found with id: " + id));
        if (order.getStatus() != ProductionOrderStatus.CANCELLED) {
            order.setStatus(ProductionOrderStatus.CANCELLED);
            order.setActive(false);
            super.update(tenant, order);
            log.info("Cancelled production order {} for tenant {}", id, tenant);
        }
    }

    @Override
    public void deleteBatch(String tenant, List<ProductionOrder> orders) {
        for (ProductionOrder order : orders) {
            delete(tenant, order.getId());
        }
    }

    /**
     * The generic batch operations save directly through the repository: route each item through create/update so
     * that validation and tenant isolation apply.
     */
    @Override
    public List<ProductionOrder> createBatch(String tenant, List<ProductionOrder> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @Override
    public List<ProductionOrder> updateBatch(String tenant, List<ProductionOrder> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
