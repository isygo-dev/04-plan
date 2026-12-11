package eu.isygoit.controller;

import eu.isygoit.api.ScheduleServiceApi;
import eu.isygoit.audit.TenantContext;
import eu.isygoit.dto.data.ScheduleAssignmentLockRequest;
import eu.isygoit.dto.data.ScheduleAssignmentUpdateRequest;
import eu.isygoit.dto.data.ScheduleCreateRequest;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.ScheduleOptionsDto;
import eu.isygoit.service.impl.ScheduleService;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/private/workforce/schedules")
public class ScheduleController implements ScheduleServiceApi {
    private final ScheduleService schedules;

    public ScheduleController(ScheduleService schedules) {
        this.schedules = schedules;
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
