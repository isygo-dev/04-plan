package eu.isygoit.service.impl;

import eu.isygoit.dto.data.LineUsageDto;
import eu.isygoit.dto.data.ProductionLineDto;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.data.ProductionModelSummaryDto;
import eu.isygoit.dto.data.ProjectDto;
import eu.isygoit.mapper.ProductionLineMapper;
import eu.isygoit.mapper.ProjectMapper;
import eu.isygoit.model.ProductionLine;
import eu.isygoit.model.Project;
import eu.isygoit.repository.ProductionLineRepository;
import eu.isygoit.repository.ProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Read-only production data for the Workforce service: a consistent snapshot of a site, its counters and the use of a
 * machine. Everything is read in one read-only transaction.
 */
@Service
@Transactional(readOnly = true)
public class ProductionModelService {

    private final ProjectRepository projects;
    private final ProductionLineRepository lines;
    private final ProjectMapper projectMapper;
    private final ProductionLineMapper lineMapper;

    public ProductionModelService(ProjectRepository projects, ProductionLineRepository lines,
                                  ProjectMapper projectMapper, ProductionLineMapper lineMapper) {
        this.projects = projects;
        this.lines = lines;
        this.projectMapper = projectMapper;
        this.lineMapper = lineMapper;
    }

    public ProductionModelDto snapshot(String tenant, Long siteId) {
        List<Project> siteProjects = projects.findByTenantIgnoreCaseAndSiteId(tenant, siteId);
        List<ProductionLine> siteLines = lines.findByTenantIgnoreCaseAndSiteId(tenant, siteId);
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
        return ProductionModelDto.builder()
                .generatedAt(Instant.now())
                .dataVersion(dataVersion(siteProjects, siteLines))
                .siteId(siteId)
                .projects(activeProjects)
                .lines(activeLines)
                .build();
    }

    public ProductionModelSummaryDto summary(String tenant, Long siteId) {
        List<Project> siteProjects = projects.findByTenantIgnoreCaseAndSiteId(tenant, siteId);
        List<ProductionLine> siteLines = lines.findByTenantIgnoreCaseAndSiteId(tenant, siteId);
        return ProductionModelSummaryDto.builder()
                .siteId(siteId)
                .activeProjects((int) siteProjects.stream().filter(p -> Boolean.TRUE.equals(p.getActive())).count())
                .activeLines((int) siteLines.stream().filter(l -> Boolean.TRUE.equals(l.getActive())).count())
                .dataVersion(dataVersion(siteProjects, siteLines))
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
     * Version of the production data of a site: the latest modification instant of its projects and lines (including
     * the inactive ones, so that a deactivation changes it) and the number of elements.
     */
    private static String dataVersion(List<Project> siteProjects, List<ProductionLine> siteLines) {
        long latest = 0;
        for (Project project : siteProjects) {
            latest = Math.max(latest, epoch(project.getUpdateDate(), project.getCreateDate()));
        }
        for (ProductionLine line : siteLines) {
            latest = Math.max(latest, epoch(line.getUpdateDate(), line.getCreateDate()));
        }
        return latest + "-" + siteProjects.size() + "-" + siteLines.size();
    }

    private static long epoch(LocalDateTime updated, LocalDateTime created) {
        LocalDateTime value = updated != null ? updated : created;
        return Objects.isNull(value) ? 0 : value.toInstant(ZoneOffset.UTC).toEpochMilli();
    }
}
