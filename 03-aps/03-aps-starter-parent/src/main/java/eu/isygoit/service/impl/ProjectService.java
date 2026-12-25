package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.dto.data.SiteDto;
import eu.isygoit.enums.ProductionOrderStatus;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.AppNextCode;
import eu.isygoit.model.ProductionLine;
import eu.isygoit.model.Project;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.repository.ProductionLineRepository;
import eu.isygoit.repository.ProductionOrderRepository;
import eu.isygoit.repository.ProjectRepository;
import eu.isygoit.service.IProjectService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional
@InjectCodeGen(value = NextCodeService.class)
@InjectRepository(value = ProjectRepository.class)
public class ProjectService extends CodeAssignableTenantService<Long, Project, ProjectRepository>
        implements IProjectService {

    private final WorkforceReferenceService workforce;
    private final ProductionOrderRepository orders;

    private final ProductionLineRepository lines;

    public ProjectService(WorkforceReferenceService workforce, ProductionOrderRepository orders,
                          ProductionLineRepository lines) {
        this.workforce = workforce;
        this.orders = orders;
        this.lines = lines;
    }

    @Override
    public Project create(String tenant, Project project) {
        prepare(tenant, project);
        project.setId(null);
        return super.create(tenant, project);
    }

    @Override
    public Project update(String tenant, Project project) {
        if (project == null || project.getId() == null) {
            throw new BadRequestException("A project id is required.");
        }
        repository().findByTenantIgnoreCaseAndId(tenant, project.getId())
                .orElseThrow(() -> new ObjectNotFoundException("Project not found with id: " + project.getId()));
        prepare(tenant, project);
        if (Boolean.FALSE.equals(project.getActive())) {
            ensureNoOpenOrders(tenant, project);
            ensureNoActiveLines(tenant, project);
        }
        return super.update(tenant, project);
    }

    /**
     * Validates the project and refreshes its captured site labels.
     */
    private void prepare(String tenant, Project project) {
        if (project == null) {
            throw new BadRequestException("A project is required.");
        }
        if (project.getName() == null || project.getName().isBlank()) {
            throw new BadRequestException("A project name is required.");
        }
        project.setName(project.getName().trim());
        if (project.getPriority() == null) {
            throw new BadRequestException("A priority is required for the project.");
        }
        if (project.getColor() != null && !project.getColor().isBlank()
                && !project.getColor().matches("^#[0-9A-Fa-f]{6}$")) {
            throw new BadRequestException("The color must use the format #RRGGBB.");
        }
        SiteDto site = workforce.requireActiveSite(project.getSiteId());
        project.setSiteCode(site.getCode());
        project.setSiteName(site.getName());
        repository().findByTenantIgnoreCaseAndSiteIdAndNameIgnoreCase(tenant, project.getSiteId(), project.getName())
                .filter(existing -> !Objects.equals(existing.getId(), project.getId()))
                .ifPresent(existing -> {
                    throw new BadRequestException(
                            "A project named '" + project.getName() + "' already exists on this site.");
                });
    }

    /**
     * A project with open orders (planned or in progress) cannot be deactivated: the orders would lose their project.
     */
    private void ensureNoOpenOrders(String tenant, Project project) {
        if (project.getId() == null) {
            return;
        }
        List<String> references = orders.findByTenantIgnoreCaseAndProjectIdAndStatusIn(tenant, project.getId(),
                        EnumSet.of(ProductionOrderStatus.PLANNED, ProductionOrderStatus.IN_PROGRESS)).stream()
                .map(order -> order.getReference()).sorted().collect(Collectors.toList());
        if (!references.isEmpty()) {
            throw new BadRequestException("The project '" + project.getName()
                    + "' cannot be deactivated: it has open orders (" + String.join(", ", references) + ").");
        }
    }

    private void ensureNoActiveLines(String tenant, Project project) {
        List<String> names = lines.findByTenantIgnoreCaseAndProjectId(tenant, project.getId()).stream()
                .filter(line -> Boolean.TRUE.equals(line.getActive()))
                .map(ProductionLine::getName).sorted().toList();
        if (!names.isEmpty()) {
            throw new BadRequestException("The project '" + project.getName()
                    + "' cannot be deactivated: it has active production lines (" + String.join(", ", names) + ").");
        }
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder()
                .tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(Project.class.getSimpleName())
                .attribute(SchemaColumnConstantName.C_CODE)
                .prefix("PRJ")
                .valueLength(6L)
                .codeValue(1L)
                .increment(1)
                .build();
    }

    @Override
    public void delete(String tenant, Long id) {
        Project project = findById(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Project not found with id: " + id));
        if (Boolean.TRUE.equals(project.getActive())) {
            ensureNoOpenOrders(tenant, project);
            ensureNoActiveLines(tenant, project);
            project.setActive(false);
            super.update(tenant, project);
            log.info("Deactivated project {} for tenant {}", id, tenant);
        }
    }

    @Override
    public void deleteBatch(String tenant, List<Project> projects) {
        for (Project project : projects) {
            delete(tenant, project.getId());
        }
    }

    /**
     * The generic batch operations save directly through the repository: route each item through create/update so
     * that validation and tenant isolation apply.
     */
    @Override
    public List<Project> createBatch(String tenant, List<Project> objects) {
        return objects.stream().map(object -> create(tenant, object)).toList();
    }

    @Override
    public List<Project> updateBatch(String tenant, List<Project> objects) {
        return objects.stream().map(object -> update(tenant, object)).toList();
    }
}
