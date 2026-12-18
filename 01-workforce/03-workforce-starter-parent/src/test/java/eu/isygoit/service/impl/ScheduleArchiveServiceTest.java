package eu.isygoit.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import eu.isygoit.dto.data.ScheduleArchiveDto;
import eu.isygoit.dto.data.ScheduleArchiveSummaryDto;
import eu.isygoit.dto.data.ScheduleAssignmentDto;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.SchedulePublicationDto;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.RuleSet;
import eu.isygoit.model.Schedule;
import eu.isygoit.model.ScheduleArchive;
import eu.isygoit.model.Site;
import eu.isygoit.repository.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ScheduleArchiveServiceTest {
    private final ScheduleRepository schedules = mock(ScheduleRepository.class);
    private final ScheduleAssignmentRepository assignments = mock(ScheduleAssignmentRepository.class);
    private final ScheduleFindingRepository findings = mock(ScheduleFindingRepository.class);
    private final SchedulePublicationRepository publications = mock(SchedulePublicationRepository.class);
    private final SchedulePublicationNotificationRepository notifications =
            mock(SchedulePublicationNotificationRepository.class);
    private final ScheduleArchiveRepository archives = mock(ScheduleArchiveRepository.class);
    private final ScheduleService scheduleService = mock(ScheduleService.class);
    private final SchedulePublicationService publicationService = mock(SchedulePublicationService.class);
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private final ScheduleArchiveService service = new ScheduleArchiveService(schedules, assignments, findings,
            publications, notifications, archives, scheduleService, publicationService, objectMapper);

    private Schedule schedule(ScheduleStatus status) {
        LocalDate day = LocalDate.of(2026, 12, 21);
        Schedule schedule = Schedule.builder().id(3L).tenant("t1").code("FAC-WEEK-20261221")
                .site(Site.builder().id(10L).name("Plant").timezone("UTC").build())
                .ruleSet(RuleSet.builder().id(7L).name("Rules").version(2).rules(List.of()).build())
                .startDate(day).endDate(day.plusDays(6)).status(status).build();
        when(schedules.findForUpdate("t1", 3L)).thenReturn(Optional.of(schedule));
        return schedule;
    }

    private ScheduleDto dto(Schedule schedule) {
        ScheduleAssignmentDto assignment = new ScheduleAssignmentDto(1L, 4L, "E4", "Ines", "Girard", null, null, 50L,
                "Morning", 60L, "M1", "Press", 80L, "T1", "Team A", schedule.getStartDate(),
                Instant.parse("2026-12-21T06:00:00Z"), Instant.parse("2026-12-21T14:00:00Z"), 450, false, null);
        return new ScheduleDto(3L, schedule.getCode(), 10L, "Plant", 7L, "Rules", schedule.getStartDate(),
                schedule.getEndDate(), ScheduleStatus.PUBLISHED, "cp_sat", 60, 0L, 105L, "SUCCEEDED", List.of(),
                List.of(assignment), List.of(), false, "UTC");
    }

    @Test
    void archivesTheSnapshotBeforeAnythingIsDeletedThenRemovesTheSchedule() {
        Schedule schedule = schedule(ScheduleStatus.PUBLISHED);
        when(scheduleService.get("t1", 3L)).thenReturn(dto(schedule));
        when(publicationService.history("t1", 3L)).thenReturn(List.of(new SchedulePublicationDto(
                9L, 1, "first", Instant.parse("2026-12-18T09:00:00Z"), 2, 1, 1, 0, 0, List.of())));
        when(archives.save(any(ScheduleArchive.class))).thenAnswer(invocation -> {
            ScheduleArchive saved = invocation.getArgument(0);
            saved.setId(55L);
            return saved;
        });

        ScheduleArchiveSummaryDto result = service.archiveAndDelete("t1", 3L, "alice");

        InOrder order = inOrder(archives, notifications, publications, findings, assignments, schedules);
        order.verify(archives).save(any(ScheduleArchive.class));
        order.verify(archives).flush();
        order.verify(notifications).deleteByTenantIgnoreCaseAndPublicationScheduleId("t1", 3L);
        order.verify(notifications).flush();
        order.verify(publications).deleteByTenantIgnoreCaseAndScheduleId("t1", 3L);
        order.verify(publications).flush();
        order.verify(findings).deleteByTenantIgnoreCaseAndScheduleId("t1", 3L);
        order.verify(assignments).deleteByTenantIgnoreCaseAndScheduleId("t1", 3L);
        order.verify(assignments).flush();
        order.verify(schedules).delete(schedule);
        assertEquals(55L, result.id());
        assertEquals("FAC-WEEK-20261221", result.scheduleCode());
        assertEquals("Plant", result.siteName());
        assertEquals(1, result.assignmentCount());
        assertEquals(1, result.publicationVersion());
        assertEquals("alice", result.archivedBy());
    }

    @Test
    void theSavedSnapshotCanBeReadBackWithItsAssignments() throws Exception {
        Schedule schedule = schedule(ScheduleStatus.PUBLISHED);
        when(scheduleService.get("t1", 3L)).thenReturn(dto(schedule));
        when(publicationService.history("t1", 3L)).thenReturn(List.of());
        when(archives.save(any(ScheduleArchive.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.archiveAndDelete("t1", 3L, "alice");

        ArgumentCaptor<ScheduleArchive> saved = ArgumentCaptor.forClass(ScheduleArchive.class);
        verify(archives).save(saved.capture());
        assertEquals("t1", saved.getValue().getTenant());
        assertEquals(1, saved.getValue().getAssignmentCount());
        assertTrue(saved.getValue().getSnapshotJson().contains("FAC-WEEK-20261221"));
        when(archives.findByTenantIgnoreCaseAndId("t1", 55L)).thenReturn(Optional.of(saved.getValue()));

        ScheduleArchiveDto read = service.get("t1", 55L);

        assertEquals("FAC-WEEK-20261221", read.schedule().code());
        assertEquals(1, read.schedule().assignments().size());
        assertEquals("Ines", read.schedule().assignments().get(0).firstName());
    }

    @Test
    void onlyAPublishedScheduleCanBeArchived() {
        for (ScheduleStatus status : List.of(ScheduleStatus.DRAFT, ScheduleStatus.GENERATING,
                ScheduleStatus.GENERATED, ScheduleStatus.VALIDATED)) {
            schedule(status);
            assertThrows(BadRequestException.class, () -> service.archiveAndDelete("t1", 3L, "alice"));
        }
        verify(archives, never()).save(any(ScheduleArchive.class));
        verify(schedules, never()).delete(any(Schedule.class));
    }

    @Test
    void anUnknownScheduleIsReported() {
        when(schedules.findForUpdate("t1", 3L)).thenReturn(Optional.empty());

        assertThrows(ObjectNotFoundException.class, () -> service.archiveAndDelete("t1", 3L, "alice"));
    }

    @Test
    void theListShowsSummariesOnly() {
        ScheduleArchive archive = ScheduleArchive.builder().id(55L).tenant("t1").scheduleCode("FAC-WEEK-20261221")
                .siteName("Plant").ruleSetName("Rules").startDate(LocalDate.of(2026, 12, 21))
                .endDate(LocalDate.of(2026, 12, 27)).assignmentCount(12).archivedAt(Instant.now())
                .archivedBy("alice").snapshotJson("{}").build();
        when(archives.findByTenantIgnoreCaseOrderByArchivedAtDesc("t1")).thenReturn(List.of(archive));

        List<ScheduleArchiveSummaryDto> result = service.list("t1");

        assertEquals(1, result.size());
        assertEquals("FAC-WEEK-20261221", result.get(0).scheduleCode());
        assertFalse(result.get(0).toString().contains("{}"));
    }
}
