package eu.isygoit.api;

import eu.isygoit.dto.data.ScheduleCreateRequest;
import eu.isygoit.dto.data.ScheduleAssignmentLockRequest;
import eu.isygoit.dto.data.ScheduleAssignmentUpdateRequest;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.ScheduleOptionsDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

public interface ScheduleServiceApi {
    @PostMapping
    ResponseEntity<ScheduleDto> create(@RequestBody ScheduleCreateRequest request);

    @GetMapping
    ResponseEntity<List<ScheduleDto>> list();

    @GetMapping("/{id}")
    ResponseEntity<ScheduleDto> get(@PathVariable("id") Long id);

    @PutMapping("/{id}/options")
    ResponseEntity<ScheduleDto> updateOptions(@PathVariable("id") Long id,
                                               @RequestBody ScheduleOptionsDto options);

    @PostMapping("/{id}/preflight")
    ResponseEntity<ScheduleDto> preflight(@PathVariable("id") Long id);

    @PostMapping("/{id}/generate")
    ResponseEntity<ScheduleDto> generate(@PathVariable("id") Long id);

    @GetMapping("/{id}/job")
    ResponseEntity<ScheduleDto> refreshJob(@PathVariable("id") Long id);

    @PostMapping("/{id}/stop")
    ResponseEntity<ScheduleDto> stop(@PathVariable("id") Long id);

    @PostMapping("/{id}/cancel")
    ResponseEntity<ScheduleDto> cancel(@PathVariable("id") Long id);

    @PostMapping("/{id}/import")
    ResponseEntity<ScheduleDto> importResult(@PathVariable("id") Long id);

    @PostMapping("/{id}/validate")
    ResponseEntity<ScheduleDto> validate(@PathVariable("id") Long id);

    @PutMapping("/{id}/assignments/{assignmentId}/lock")
    ResponseEntity<ScheduleDto> updateAssignmentLock(@PathVariable("id") Long id,
                                                      @PathVariable("assignmentId") Long assignmentId,
                                                      @RequestBody ScheduleAssignmentLockRequest request);

    @PostMapping("/{id}/assignments/{assignmentId}/swap/{otherAssignmentId}")
    ResponseEntity<ScheduleDto> swapAssignments(@PathVariable("id") Long id,
                                                 @PathVariable("assignmentId") Long assignmentId,
                                                 @PathVariable("otherAssignmentId") Long otherAssignmentId);

    @DeleteMapping("/{id}/assignments/{assignmentId}")
    ResponseEntity<ScheduleDto> deleteAssignment(@PathVariable("id") Long id,
                                                  @PathVariable("assignmentId") Long assignmentId);

    @PutMapping("/{id}/assignments/{assignmentId}")
    ResponseEntity<ScheduleDto> updateAssignment(@PathVariable("id") Long id,
                                                  @PathVariable("assignmentId") Long assignmentId,
                                                  @RequestBody ScheduleAssignmentUpdateRequest request);
}
