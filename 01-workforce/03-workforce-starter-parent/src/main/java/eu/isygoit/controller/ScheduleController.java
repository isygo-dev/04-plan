package eu.isygoit.controller;

import eu.isygoit.api.ScheduleServiceApi;
import eu.isygoit.audit.TenantContext;
import eu.isygoit.dto.data.ScheduleAssignmentLockRequest;
import eu.isygoit.dto.data.ScheduleAssignmentUpdateRequest;
import eu.isygoit.dto.data.ScheduleCreateRequest;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.ScheduleOptionsDto;
import eu.isygoit.dto.data.ScheduleReoptimizationRequest;
import eu.isygoit.dto.data.ScheduleAssignmentAuditDto;
import eu.isygoit.dto.data.SchedulePublicationDto;
import eu.isygoit.dto.data.SchedulePublishRequest;
import eu.isygoit.dto.data.ScheduleMetricsDto;
import eu.isygoit.dto.data.ScheduleQualificationAlertDto;
import eu.isygoit.dto.data.ScheduleScenarioDto;
import eu.isygoit.dto.data.ScheduleScenarioRequest;
import eu.isygoit.dto.response.ScenarioComparison;
import eu.isygoit.dto.data.MyScheduleDto;
import eu.isygoit.dto.data.ScheduleExplanationDto;
import eu.isygoit.dto.data.SchedulePublicationNotificationDto;
import eu.isygoit.service.impl.ScheduleService;
import eu.isygoit.service.impl.SchedulePublicationService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/private/workforce/schedules")
public class ScheduleController implements ScheduleServiceApi {
    private final ScheduleService schedules;
    private final SchedulePublicationService publications;

    public ScheduleController(ScheduleService schedules, SchedulePublicationService publications) {
        this.schedules = schedules;
        this.publications = publications;
    }

    @Override
    public ResponseEntity<ScheduleDto> create(ScheduleCreateRequest request) {
        return ResponseEntity.ok(schedules.create(TenantContext.getTenantId(), request));
    }

    @Override
    public ResponseEntity<List<ScheduleDto>> list() {
        return ResponseEntity.ok(schedules.list(TenantContext.getTenantId()));
    }

    @Override
    public ResponseEntity<ScheduleDto> get(Long id) {
        return ResponseEntity.ok(schedules.get(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> updateOptions(Long id, ScheduleOptionsDto options) {
        return ResponseEntity.ok(schedules.updateOptions(TenantContext.getTenantId(), id, options));
    }

    @Override
    public ResponseEntity<ScheduleDto> preflight(Long id) {
        return ResponseEntity.ok(schedules.preflight(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> generate(Long id) {
        return ResponseEntity.accepted().body(schedules.generate(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> refreshJob(Long id) {
        return ResponseEntity.ok(schedules.refreshJob(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> stop(Long id) {
        return ResponseEntity.accepted().body(schedules.stop(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> cancel(Long id) {
        return ResponseEntity.ok(schedules.cancel(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> reoptimize(Long id, ScheduleReoptimizationRequest request) {
        return ResponseEntity.accepted().body(schedules.reoptimize(TenantContext.getTenantId(), id, request));
    }

    @Override
    public ResponseEntity<List<ScheduleAssignmentAuditDto>> assignmentAudit(Long id) {
        return ResponseEntity.ok(schedules.assignmentAudit(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<SchedulePublicationDto> publish(Long id, SchedulePublishRequest request) {
        return ResponseEntity.ok(publications.publish(TenantContext.getTenantId(), id, request));
    }

    @Override
    public ResponseEntity<List<SchedulePublicationDto>> publicationHistory(Long id) {
        return ResponseEntity.ok(publications.history(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> reopenForRevision(Long id) {
        return ResponseEntity.ok(publications.reopenForRevision(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<ScheduleMetricsDto> metrics(Long id) {
        return ResponseEntity.ok(schedules.metrics(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<List<ScheduleQualificationAlertDto>> qualificationAlerts(Long id) {
        return ResponseEntity.ok(schedules.qualificationAlerts(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<ScheduleScenarioDto> createScenario(Long id, ScheduleScenarioRequest request) {
        return ResponseEntity.accepted().body(schedules.createScenario(TenantContext.getTenantId(), id, request));
    }

    @Override
    public ResponseEntity<ScenarioComparison> compareScenarios(Long id, Long leftJobId, Long rightJobId) {
        return ResponseEntity.ok(schedules.compareScenarios(
                TenantContext.getTenantId(), id, leftJobId, rightJobId));
    }

    @Override
    public ResponseEntity<ScheduleExplanationDto> explainJob(Long id) {
        return ResponseEntity.ok(schedules.explainJob(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<List<MyScheduleDto>> mySchedules() {
        return ResponseEntity.ok(schedules.myPublishedSchedules(TenantContext.getTenantId(), authenticatedUsername()));
    }

    @Override
    public ResponseEntity<byte[]> exportMyCalendar() {
        byte[] content = schedules.myCalendar(TenantContext.getTenantId(), authenticatedUsername())
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/calendar; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"workforce-schedule.ics\"")
                .body(content);
    }

    @Override
    public ResponseEntity<List<SchedulePublicationNotificationDto>> myNotifications() {
        return ResponseEntity.ok(publications.myNotifications(
                TenantContext.getTenantId(), authenticatedUsername()));
    }

    @Override
    public ResponseEntity<Void> markMyNotificationRead(Long notificationId) {
        publications.markMyNotificationRead(TenantContext.getTenantId(),
                authenticatedUsername(), notificationId);
        return ResponseEntity.noContent().build();
    }

    private String authenticatedUsername() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new IllegalStateException("An authenticated employee identity is required.");
        }
        return authentication.getName();
    }

    @Override
    public ResponseEntity<ScheduleDto> importResult(Long id) {
        return ResponseEntity.ok(schedules.importResult(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> validate(Long id) {
        return ResponseEntity.ok(schedules.validate(TenantContext.getTenantId(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> updateAssignmentLock(Long id, Long assignmentId,
                                                            ScheduleAssignmentLockRequest request) {
        return ResponseEntity.ok(schedules.updateAssignmentLock(
                TenantContext.getTenantId(), id, assignmentId, request));
    }

    @Override
    public ResponseEntity<ScheduleDto> swapAssignments(Long id, Long assignmentId, Long otherAssignmentId) {
        return ResponseEntity.ok(schedules.swapAssignments(
                TenantContext.getTenantId(), id, assignmentId, otherAssignmentId));
    }

    @Override
    public ResponseEntity<ScheduleDto> deleteAssignment(Long id, Long assignmentId) {
        return ResponseEntity.ok(schedules.deleteAssignment(TenantContext.getTenantId(), id, assignmentId));
    }

    @Override
    public ResponseEntity<ScheduleDto> updateAssignment(Long id, Long assignmentId,
                                                        ScheduleAssignmentUpdateRequest request) {
        return ResponseEntity.ok(schedules.updateAssignment(
                TenantContext.getTenantId(), id, assignmentId, request));
    }
}
