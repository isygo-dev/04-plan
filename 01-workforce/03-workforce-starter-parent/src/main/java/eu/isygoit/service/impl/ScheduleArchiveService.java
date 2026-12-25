package eu.isygoit.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import eu.isygoit.dto.common.CriteriaFieldDto;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.ScheduleArchiveDto;
import eu.isygoit.dto.data.ScheduleArchiveSummaryDto;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.SchedulePublicationDto;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.helper.CriteriaHelper;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleArchive;
import eu.isygoit.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/**
 * Archives a published schedule and removes it from the active plannings. The archive row is written and flushed
 * first, in the same transaction as the deletion, so a failure leaves the schedule untouched. What is kept is the
 * content as it was published; the schedule itself, its assignments, findings, order allocations and publications
 * are then deleted.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class ScheduleArchiveService {

    /** JSON content of an archive: the schedule with its assignments and findings, and the publication history. */
    record Snapshot(ScheduleDto schedule, List<SchedulePublicationDto> publications) {
    }

    private final ScheduleRepository schedules;
    private final ScheduleAssignmentRepository assignments;
    private final ScheduleFindingRepository findings;
    private final SchedulePublicationRepository publications;
    private final SchedulePublicationNotificationRepository notifications;
    private final ScheduleArchiveRepository archives;
    private final ScheduleService scheduleService;
    private final SchedulePublicationService publicationService;
    private final ObjectMapper objectMapper;
    private ScheduleOrderAllocationRepository orderAllocations;
    private ScheduleProductionLineSnapshotRepository productionLineSnapshots;
    private ScheduleProductionActualSnapshotRepository productionActualSnapshots;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setOrderAllocations(ScheduleOrderAllocationRepository orderAllocations) {
        this.orderAllocations = orderAllocations;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setProductionLineSnapshots(ScheduleProductionLineSnapshotRepository productionLineSnapshots) {
        this.productionLineSnapshots = productionLineSnapshots;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setProductionActualSnapshots(ScheduleProductionActualSnapshotRepository productionActualSnapshots) {
        this.productionActualSnapshots = productionActualSnapshots;
    }

    public ScheduleArchiveSummaryDto archiveAndDelete(String tenant, Long scheduleId, String username) {
        Schedule schedule = schedules.findForUpdate(tenant, scheduleId)
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
        if (schedule.getStatus() != ScheduleStatus.PUBLISHED) {
            throw new BadRequestException("Only a published schedule can be archived.");
        }
        ScheduleDto content = scheduleService.get(tenant, scheduleId);
        // The publication history keeps its figures; the per-version assignment lists are not repeated.
        List<SchedulePublicationDto> history = publicationService.history(tenant, scheduleId).stream()
                .map(value -> new SchedulePublicationDto(value.id(), value.version(), value.comment(),
                        value.publishedAt(), value.ruleSetVersion(), value.assignmentCount(), value.addedCount(),
                        value.removedCount(), value.changedCount(), List.of()))
                .toList();
        SchedulePublicationDto last = history.stream()
                .max(Comparator.comparing(value -> value.version() == null ? 0 : value.version())).orElse(null);

        ScheduleArchive archive = archives.save(ScheduleArchive.builder()
                .tenant(tenant)
                .scheduleCode(schedule.getCode())
                .siteName(schedule.getSite() == null ? null : schedule.getSite().getName())
                .ruleSetName(schedule.getRuleSet() == null ? null : schedule.getRuleSet().getName())
                .startDate(schedule.getStartDate())
                .endDate(schedule.getEndDate())
                .publicationVersion(last == null ? null : last.version())
                .publishedAt(last == null ? null : last.publishedAt())
                .assignmentCount(content.assignments().size())
                .archivedAt(Instant.now())
                .archivedBy(username)
                .snapshotJson(write(new Snapshot(content, history)))
                .build());
        archives.flush();

        // Children first, each step sent to the database before the next one (inserts and deletes are not flushed
        // in the order they were issued).
        notifications.deleteByTenantIgnoreCaseAndPublicationScheduleId(tenant, scheduleId);
        notifications.flush();
        publications.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        publications.flush();
        findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        if (orderAllocations != null) {
            orderAllocations.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
            orderAllocations.flush();
        }
        if (productionLineSnapshots != null) {
            productionLineSnapshots.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
            productionLineSnapshots.flush();
        }
        if (productionActualSnapshots != null) {
            productionActualSnapshots.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
            productionActualSnapshots.flush();
        }
        assignments.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        assignments.flush();
        schedules.delete(schedule);
        log.info("Workforce schedule {} archived as {} and deleted", schedule.getCode(), archive.getId());
        return summary(archive);
    }

    @Transactional(readOnly = true)
    public List<ScheduleArchiveSummaryDto> list(String tenant) {
        return archives.findByTenantIgnoreCaseOrderByArchivedAtDesc(tenant).stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public PaginatedResponseDto<ScheduleArchiveSummaryDto> findAllFilteredByCriteria(
            String tenant, String criteria, int page, int size) {
        var specification = CriteriaHelper.<ScheduleArchive>buildSpecification(tenant,
                CriteriaHelper.convertSqlWhereToCriteria(criteria), ScheduleArchive.class);
        Page<ScheduleArchiveSummaryDto> result = archives.findAll(specification,
                        PageRequest.of(page, size, Sort.by(Sort.Order.desc("archivedAt"), Sort.Order.desc("id"))))
                .map(this::summary);
        return PaginatedResponseDto.<ScheduleArchiveSummaryDto>builder()
                .content(result.getContent())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .pageNumber(result.getNumber())
                .pageSize(result.getSize())
                .build();
    }

    public List<CriteriaFieldDto> getAnnotatedCriteria() {
        return CriteriaHelper.getCriteriaData(ScheduleArchive.class);
    }

    @Transactional(readOnly = true)
    public ScheduleArchiveDto get(String tenant, Long id) {
        ScheduleArchive archive = archives.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Archived schedule not found."));
        try {
            Snapshot snapshot = objectMapper.readValue(archive.getSnapshotJson(), Snapshot.class);
            return new ScheduleArchiveDto(summary(archive), snapshot.schedule(), snapshot.publications());
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("The archived schedule content could not be read.", exception);
        }
    }

    private ScheduleArchiveSummaryDto summary(ScheduleArchive archive) {
        return new ScheduleArchiveSummaryDto(archive.getId(), archive.getScheduleCode(), archive.getSiteName(),
                archive.getRuleSetName(), archive.getStartDate(), archive.getEndDate(),
                archive.getPublicationVersion(), archive.getPublishedAt(), archive.getAssignmentCount(),
                archive.getArchivedAt(), archive.getArchivedBy());
    }

    private String write(Snapshot snapshot) {
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("The schedule content could not be archived.", exception);
        }
    }
}
