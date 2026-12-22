package eu.isygoit.service.impl;

import eu.isygoit.dto.data.LineUsageDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.data.ProductionOrderDto;
import eu.isygoit.dto.data.ProductionModelSummaryDto;
import eu.isygoit.dto.data.ProjectDto;
import eu.isygoit.dto.data.ProductionActualDto;
import eu.isygoit.dto.data.MaterialDto;
import eu.isygoit.dto.data.MaterialDeliveryDto;
import eu.isygoit.dto.data.SetupMatrixEntryDto;
import eu.isygoit.mapper.ProductionActualMapper;
import eu.isygoit.mapper.MaterialDeliveryMapper;
import eu.isygoit.mapper.MaterialMapper;
import eu.isygoit.mapper.ProductionLineMapper;
import eu.isygoit.mapper.ProductionOrderMapper;
import eu.isygoit.mapper.ProjectMapper;
import eu.isygoit.model.ProductionActual;
import eu.isygoit.model.ProductionLine;
import eu.isygoit.model.ProductionOrder;
import eu.isygoit.model.Project;
import eu.isygoit.model.Material;
import eu.isygoit.model.MaterialDelivery;
import eu.isygoit.model.SetupMatrixEntry;
import eu.isygoit.repository.MaterialDeliveryRepository;
import eu.isygoit.repository.MaterialRepository;
import eu.isygoit.repository.ProductionLineRepository;
import eu.isygoit.repository.ProductionOrderRepository;
import eu.isygoit.repository.ProductionActualRepository;
import eu.isygoit.repository.SetupMatrixEntryRepository;
import eu.isygoit.repository.ProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Read-only production data for the Workforce service: a consistent snapshot of a site's projects, lines, orders,
 * materials, deliveries and actuals. Everything is read in one read-only transaction.
 */
@Service
@Transactional(readOnly = true)
public class ProductionModelService {

    private final ProjectRepository projects;
    private final ProductionLineRepository lines;
    private final ProjectMapper projectMapper;
    private final ProductionLineMapper lineMapper;
    private final ProductionOrderRepository orders;
    private final ProductionOrderMapper orderMapper;
    private final ProductionActualRepository actuals;
    private final ProductionActualMapper actualMapper;
    private final MaterialRepository materials;
    private final MaterialMapper materialMapper;
    private final MaterialDeliveryRepository deliveries;
    private final MaterialDeliveryMapper deliveryMapper;
    private final SetupMatrixEntryRepository setupMatrixEntries;

    public ProductionModelService(ProjectRepository projects, ProductionLineRepository lines,
                                  ProjectMapper projectMapper, ProductionLineMapper lineMapper,
                                  ProductionOrderRepository orders, ProductionOrderMapper orderMapper,
                                  ProductionActualRepository actuals, ProductionActualMapper actualMapper,
                                  MaterialRepository materials, MaterialMapper materialMapper,
                                  MaterialDeliveryRepository deliveries, MaterialDeliveryMapper deliveryMapper,
                                  SetupMatrixEntryRepository setupMatrixEntries) {
        this.projects = projects;
        this.lines = lines;
        this.projectMapper = projectMapper;
        this.lineMapper = lineMapper;
        this.orders = orders;
        this.orderMapper = orderMapper;
        this.actuals = actuals;
        this.actualMapper = actualMapper;
        this.materials = materials;
        this.materialMapper = materialMapper;
        this.deliveries = deliveries;
        this.deliveryMapper = deliveryMapper;
        this.setupMatrixEntries = setupMatrixEntries;
    }

    public ProductionModelDto snapshot(String tenant, Long siteId) {
        List<Project> siteProjects = projects.findByTenantIgnoreCaseAndSiteId(tenant, siteId);
        List<ProductionLine> siteLines = lines.findByTenantIgnoreCaseAndSiteId(tenant, siteId);
        List<ProductionOrder> siteOrders = orders.findByTenantIgnoreCaseAndSiteId(tenant, siteId);
        List<ProductionActual> siteActuals = actuals.findByTenantIgnoreCaseAndLine_SiteIdOrderByWorkDateDesc(
                tenant, siteId);
        List<Material> siteMaterials = materials.findByTenantIgnoreCaseAndSiteId(tenant, siteId);
        List<MaterialDelivery> siteDeliveries = deliveries
                .findByTenantIgnoreCaseAndMaterial_SiteIdOrderByDeliveryDateAsc(tenant, siteId);
        List<SetupMatrixEntry> siteSetupEntries =
                setupMatrixEntries.findByTenantIgnoreCaseAndSiteIdOrderByFromClassAscToClassAsc(tenant, siteId);
        List<ProjectDto> activeProjects = siteProjects.stream()
                .filter(project -> Boolean.TRUE.equals(project.getActive()))
                .sorted(Comparator.comparing(Project::getId))
                .map(projectMapper::entityToDto)
                .toList();
        List<ProductionLineDto> activeLines = siteLines.stream()
                .filter(line -> Boolean.TRUE.equals(line.getActive()))
                .sorted(Comparator.comparing(ProductionLine::getId))
                .map(lineMapper::entityToDto)
                .toList();
        List<ProductionOrderDto> openOrders = siteOrders.stream()
                .filter(order -> Boolean.TRUE.equals(order.getActive()) && order.getStatus() != null
                        && order.getStatus().isOpen())
                .sorted(Comparator.comparing(ProductionOrder::getId))
                .map(orderMapper::entityToDto)
                .toList();
        List<MaterialDto> activeMaterials = siteMaterials.stream()
                .filter(material -> Boolean.TRUE.equals(material.getActive()))
                .sorted(Comparator.comparing(Material::getId))
                .map(materialMapper::entityToDto)
                .toList();
        List<MaterialDeliveryDto> materialDeliveries = siteDeliveries.stream()
                .filter(delivery -> delivery.getMaterial() != null
                        && Boolean.TRUE.equals(delivery.getMaterial().getActive()))
                .sorted(Comparator.comparing(MaterialDelivery::getDeliveryDate)
                        .thenComparing(MaterialDelivery::getId))
                .map(deliveryMapper::entityToDto)
                .toList();
        List<ProductionActualDto> actualDtos = siteActuals.stream()
                .map(actualMapper::entityToDto)
                .peek(actual -> actual.setShiftName(siteLines.stream()
                        .filter(line -> Objects.equals(line.getId(), actual.getLineId()))
                        .flatMap(line -> line.getAllowedShifts().stream())
                        .filter(shift -> Objects.equals(shift.getShiftTemplateId(), actual.getShiftTemplateId()))
                        .map(eu.isygoit.model.LineShift::getShiftName)
                        .findFirst().orElse(null)))
                .toList();
        return ProductionModelDto.builder()
                .generatedAt(Instant.now())
                .dataVersion(dataVersion(siteProjects, siteLines, siteOrders, siteActuals, siteMaterials,
                        siteDeliveries, siteSetupEntries))
                .siteId(siteId)
                .projects(activeProjects)
                .lines(activeLines)
                .orders(openOrders)
                .materials(activeMaterials)
                .deliveries(materialDeliveries)
                .actuals(actualDtos)
                .setupMatrixEntries(siteSetupEntries.stream()
                        .map(ProductionModelService::setupMatrixDto).toList())
                .build();
    }

    public ProductionModelSummaryDto summary(String tenant, Long siteId) {
        List<Project> siteProjects = projects.findByTenantIgnoreCaseAndSiteId(tenant, siteId);
        List<ProductionLine> siteLines = lines.findByTenantIgnoreCaseAndSiteId(tenant, siteId);
        List<ProductionOrder> siteOrders = orders.findByTenantIgnoreCaseAndSiteId(tenant, siteId);
        List<ProductionActual> siteActuals = actuals.findByTenantIgnoreCaseAndLine_SiteIdOrderByWorkDateDesc(
                tenant, siteId);
        List<Material> siteMaterials = materials.findByTenantIgnoreCaseAndSiteId(tenant, siteId);
        List<MaterialDelivery> siteDeliveries = deliveries
                .findByTenantIgnoreCaseAndMaterial_SiteIdOrderByDeliveryDateAsc(tenant, siteId);
        List<SetupMatrixEntry> siteSetupEntries =
                setupMatrixEntries.findByTenantIgnoreCaseAndSiteIdOrderByFromClassAscToClassAsc(tenant, siteId);
        return ProductionModelSummaryDto.builder()
                .siteId(siteId)
                .activeProjects((int) siteProjects.stream().filter(p -> Boolean.TRUE.equals(p.getActive())).count())
                .activeLines((int) siteLines.stream().filter(l -> Boolean.TRUE.equals(l.getActive())).count())
                .openOrders((int) siteOrders.stream().filter(o -> Boolean.TRUE.equals(o.getActive())
                        && o.getStatus() != null && o.getStatus().isOpen()).count())
                .dataVersion(dataVersion(siteProjects, siteLines, siteOrders, siteActuals, siteMaterials,
                        siteDeliveries, siteSetupEntries))
                .build();
    }

    public List<LineUsageDto> machineUsage(String tenant, Long machineId) {
        return lines.findActiveByMachine(tenant, machineId).stream()
                .sorted(Comparator.comparing(ProductionLine::getName))
                .map(line -> new LineUsageDto(line.getId(), line.getCode(), line.getName(),
                        line.getProject() == null ? null : line.getProject().getName()))
                .toList();
    }

    /**
     * Version of the production data of a site: the latest modification instant of its projects, lines, orders and actuals
     * (including the inactive ones, so that a deactivation or a cancellation changes it) and the number of elements.
     */
    private static String dataVersion(List<Project> siteProjects, List<ProductionLine> siteLines,
                                      List<ProductionOrder> siteOrders, List<ProductionActual> siteActuals,
                                      List<Material> siteMaterials, List<MaterialDelivery> siteDeliveries,
                                      List<SetupMatrixEntry> siteSetupEntries) {
        long latest = 0;
        for (Project project : siteProjects) {
            latest = Math.max(latest, epoch(project.getUpdateDate(), project.getCreateDate()));
        }
        for (ProductionLine line : siteLines) {
            latest = Math.max(latest, epoch(line.getUpdateDate(), line.getCreateDate()));
        }
        for (ProductionOrder order : siteOrders) {
            latest = Math.max(latest, epoch(order.getUpdateDate(), order.getCreateDate()));
        }
        for (ProductionActual actual : siteActuals) {
            latest = Math.max(latest, epoch(actual.getUpdateDate(), actual.getCreateDate()));
        }
        for (Material material : siteMaterials) {
            latest = Math.max(latest, epoch(material.getUpdateDate(), material.getCreateDate()));
        }
        for (MaterialDelivery delivery : siteDeliveries) {
            latest = Math.max(latest, epoch(delivery.getUpdateDate(), delivery.getCreateDate()));
        }
        for (SetupMatrixEntry entry : siteSetupEntries) {
            latest = Math.max(latest, epoch(entry.getUpdateDate(), entry.getCreateDate()));
        }
        List<String> lineStates = new ArrayList<>();
        for (ProductionLine line : siteLines) {
            String dependencies = line.getDependencies() == null ? ""
                    : line.getDependencies().stream().filter(Objects::nonNull)
                    .map(value -> Objects.toString(value.getUpstreamLineId(), "") + ":"
                            + Objects.toString(value.getType(), "") + ":"
                            + Objects.toString(value.getConditionSatisfied(), ""))
                    .sorted().collect(Collectors.joining(","));
            lineStates.add(Objects.toString(line.getId(), "") + ":"
                    + Boolean.TRUE.equals(line.getQualityControl()) + ":" + dependencies);
        }
        lineStates.sort(Comparator.naturalOrder());
        return latest + "-" + siteProjects.size() + "-" + siteLines.size() + "-" + siteOrders.size()
                + "-" + siteActuals.size() + "-" + siteMaterials.size() + "-" + siteDeliveries.size()
                + "-" + siteSetupEntries.size() + "-" + Integer.toUnsignedString(
                String.join("|", lineStates).hashCode());
    }

    private static SetupMatrixEntryDto setupMatrixDto(SetupMatrixEntry entry) {
        return new SetupMatrixEntryDto(entry.getId(), entry.getSiteId(), entry.getFromClass(),
                entry.getToClass(), entry.getSetupMinutes());
    }

    private static long epoch(LocalDateTime updated, LocalDateTime created) {
        LocalDateTime value = updated != null ? updated : created;
        return Objects.isNull(value) ? 0 : value.toInstant(ZoneOffset.UTC).toEpochMilli();
    }
}
