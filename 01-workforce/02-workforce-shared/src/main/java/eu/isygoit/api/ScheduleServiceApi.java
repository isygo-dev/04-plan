package eu.isygoit.api;

import eu.isygoit.dto.data.ScheduleCreateRequest;
import eu.isygoit.dto.data.ScheduleAssignmentLockRequest;
import eu.isygoit.dto.data.ScheduleAssignmentUpdateRequest;
import eu.isygoit.dto.data.ScheduleArchiveSummaryDto;
import eu.isygoit.dto.data.ScheduleDto;
import eu.isygoit.dto.data.UserPreferenceDto;
import eu.isygoit.dto.data.ScheduleOptionsDto;
import eu.isygoit.dto.data.ScheduleReoptimizationRequest;
import eu.isygoit.dto.data.ScheduleAssignmentAuditDto;
import eu.isygoit.dto.data.SchedulePublicationDto;
import eu.isygoit.dto.data.SchedulePublishRequest;
import eu.isygoit.dto.data.ScheduleMetricsDto;
import eu.isygoit.dto.data.ScheduleScenarioDto;
import eu.isygoit.dto.data.ScheduleScenarioRequest;
import eu.isygoit.dto.response.ScenarioComparison;
import eu.isygoit.dto.data.MyScheduleDto;
import eu.isygoit.dto.data.ScheduleExplanationDto;
import eu.isygoit.dto.data.SchedulePublicationNotificationDto;
import eu.isygoit.dto.data.ScheduleQualificationAlertDto;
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

    @PostMapping("/{id}/archive")
    ResponseEntity<ScheduleArchiveSummaryDto> archiveAndDelete(@PathVariable("id") Long id);

    @PostMapping("/{id}/reset")
    ResponseEntity<ScheduleDto> resetToDraft(@PathVariable("id") Long id);

    @PostMapping("/{id}/cancel")
    ResponseEntity<ScheduleDto> cancel(@PathVariable("id") Long id);

    @PostMapping("/{id}/reoptimize")
    ResponseEntity<ScheduleDto> reoptimize(@PathVariable("id") Long id,
                                           @RequestBody ScheduleReoptimizationRequest request);

    @GetMapping("/{id}/assignment-audit")
    ResponseEntity<List<ScheduleAssignmentAuditDto>> assignmentAudit(@PathVariable("id") Long id);

    @PostMapping("/{id}/publish")
    ResponseEntity<SchedulePublicationDto> publish(@PathVariable("id") Long id,
                                                    @RequestBody(required = false) SchedulePublishRequest request);

    @GetMapping("/{id}/publications")
    ResponseEntity<List<SchedulePublicationDto>> publicationHistory(@PathVariable("id") Long id);

    @PostMapping("/{id}/reopen")
    ResponseEntity<ScheduleDto> reopenForRevision(@PathVariable("id") Long id);

    @GetMapping("/{id}/metrics")
    ResponseEntity<ScheduleMetricsDto> metrics(@PathVariable("id") Long id);

    @GetMapping("/{id}/qualification-alerts")
    ResponseEntity<List<ScheduleQualificationAlertDto>> qualificationAlerts(@PathVariable("id") Long id);

    @PostMapping("/{id}/scenarios")
    ResponseEntity<ScheduleScenarioDto> createScenario(@PathVariable("id") Long id,
                                                       @RequestBody ScheduleScenarioRequest request);

    @GetMapping("/{id}/scenarios/compare")
    ResponseEntity<ScenarioComparison> compareScenarios(@PathVariable("id") Long id,
                                                         @RequestParam("left") Long leftJobId,
                                                         @RequestParam("right") Long rightJobId);

    @GetMapping("/{id}/explanation")
    ResponseEntity<ScheduleExplanationDto> explainJob(@PathVariable("id") Long id);

    @GetMapping("/mine")
    ResponseEntity<List<MyScheduleDto>> mySchedules();

    @GetMapping(value = "/mine/ical", produces = "text/calendar")
    ResponseEntity<byte[]> exportMyCalendar();

    @GetMapping("/mine/gantt-preferences")
    ResponseEntity<UserPreferenceDto> myGanttPreferences();

    @PutMapping("/mine/gantt-preferences")
    ResponseEntity<UserPreferenceDto> saveMyGanttPreferences(@RequestBody UserPreferenceDto preferences);

    @GetMapping("/mine/notifications")
    ResponseEntity<List<SchedulePublicationNotificationDto>> myNotifications();

    @PutMapping("/mine/notifications/{notificationId}/read")
    ResponseEntity<Void> markMyNotificationRead(@PathVariable("notificationId") Long notificationId);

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
