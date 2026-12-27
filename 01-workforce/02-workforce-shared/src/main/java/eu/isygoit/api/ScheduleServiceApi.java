package eu.isygoit.api;

import eu.isygoit.dto.data.*;
import eu.isygoit.dto.common.CriteriaFieldDto;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.response.ScenarioComparison;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

public interface ScheduleServiceApi {
    @PostMapping
    ResponseEntity<ScheduleDto> create(@RequestBody ScheduleCreateRequest request);

    @GetMapping
    ResponseEntity<List<ScheduleDto>> list();

    @GetMapping("/filter")
    ResponseEntity<PaginatedResponseDto<ScheduleDto>> findAllFilteredByCriteria(
            @RequestParam("criteria") String criteria,
            @RequestParam(value = "page", required = false, defaultValue = "0") Integer page,
            @RequestParam(value = "size", required = false, defaultValue = "20") Integer size,
            @RequestParam(value = "siteId", required = false) Long siteId);

    @GetMapping("/filter/criteria")
    ResponseEntity<List<CriteriaFieldDto>> getAnnotatedCriteria();

    @GetMapping("/{id}")
    ResponseEntity<ScheduleDto> get(@PathVariable("id") Long id);

    @PutMapping("/{id}/options")
    ResponseEntity<ScheduleDto> updateOptions(@PathVariable("id") Long id,
                                               @RequestBody ScheduleOptionsDto options);

    @GetMapping("/{id}/solver-settings")
    ResponseEntity<ScheduleSolverSettingsDto> solverSettings(@PathVariable("id") Long id);

    @PutMapping("/{id}/solver-settings")
    ResponseEntity<ScheduleSolverSettingsDto> updateSolverSettings(@PathVariable("id") Long id,
                                                                   @RequestBody ScheduleSolverSettingsDto settings);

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

    @GetMapping("/{id}/material-reservations")
    ResponseEntity<List<ScheduleMaterialReservationDto>> materialReservations(@PathVariable("id") Long id);

    @PostMapping("/{id}/material-reservations")
    ResponseEntity<ScheduleMaterialReservationDto> createMaterialReservation(
            @PathVariable("id") Long id, @RequestBody ScheduleMaterialReservationDto reservation);

    @PutMapping("/{id}/material-reservations/{reservationId}")
    ResponseEntity<ScheduleMaterialReservationDto> updateMaterialReservation(
            @PathVariable("id") Long id, @PathVariable("reservationId") Long reservationId,
            @RequestBody ScheduleMaterialReservationDto reservation);

    @DeleteMapping("/{id}/material-reservations/{reservationId}")
    ResponseEntity<Void> deleteMaterialReservation(@PathVariable("id") Long id,
                                                   @PathVariable("reservationId") Long reservationId);

    @GetMapping("/{id}/production/global")
    ResponseEntity<ScheduleProductionGlobalDto> productionGlobal(@PathVariable("id") Long id);

    @GetMapping("/{id}/production/machines")
    ResponseEntity<List<ScheduleProductionMachineSlotDto>> productionMachines(@PathVariable("id") Long id);

    @GetMapping("/{id}/production/machine-capacity-weeks")
    ResponseEntity<List<ScheduleMachineCapacityWeekDto>> productionMachineCapacityWeeks(
            @PathVariable("id") Long id);

    @GetMapping("/{id}/production/stocks")
    ResponseEntity<List<ScheduleProductionStockSeriesDto>> productionStocks(@PathVariable("id") Long id);

    @GetMapping("/{id}/production/employees")
    ResponseEntity<List<ScheduleProductionEmployeeDto>> productionEmployees(@PathVariable("id") Long id);

    @GetMapping("/{id}/stability-report")
    ResponseEntity<ScheduleStabilityReportDto> stabilityReport(@PathVariable("id") Long id);

    @GetMapping("/{id}/production/skill-capacity-weeks")
    ResponseEntity<List<ScheduleSkillCapacityWeekDto>> productionSkillCapacityWeeks(@PathVariable("id") Long id);

    @GetMapping("/{id}/production/bottlenecks")
    ResponseEntity<List<ScheduleBottleneckDto>> productionBottlenecks(@PathVariable("id") Long id);

    @GetMapping("/{id}/production/critical-path")
    ResponseEntity<List<ScheduleCriticalPathDto>> productionCriticalPaths(@PathVariable("id") Long id,
            @RequestParam(value = "orderId", required = false) Long orderId);

    @GetMapping("/{id}/production/dependency-graph")
    ResponseEntity<ScheduleDependencyGraphDto> productionDependencyGraph(@PathVariable("id") Long id);

    @GetMapping("/{id}/production/dashboard")
    ResponseEntity<ScheduleProductionDashboardDto> productionDashboard(@PathVariable("id") Long id);

    @GetMapping("/{id}/qualification-alerts")
    ResponseEntity<List<ScheduleQualificationAlertDto>> qualificationAlerts(@PathVariable("id") Long id);

    @PostMapping("/{id}/scenarios")
    ResponseEntity<ScheduleScenarioDto> createScenario(@PathVariable("id") Long id,
                                                       @RequestBody ScheduleScenarioRequest request);

    @GetMapping("/{id}/scenarios/compare")
    ResponseEntity<ScenarioComparison> compareScenarios(@PathVariable("id") Long id,
                                                         @RequestParam("left") Long leftJobId,
                                                         @RequestParam("right") Long rightJobId);

    @GetMapping("/{id}/scenarios/metrics-compare")
    ResponseEntity<ScheduleScenarioComparisonDto> compareScenariosDetailed(
            @PathVariable("id") Long id, @RequestParam("left") Long leftJobId,
            @RequestParam("right") Long rightJobId);

    @GetMapping("/{id}/calculations")
    ResponseEntity<java.util.List<eu.isygoit.dto.data.ScheduleCalculationDto>> calculations(@PathVariable("id") Long id);

    @PostMapping("/{id}/calculations/{jobId}/import")
    ResponseEntity<ScheduleDto> importCalculation(@PathVariable("id") Long id, @PathVariable("jobId") Long jobId);

    @PostMapping("/{id}/scenarios/{jobId}/apply")
    ResponseEntity<ScheduleDto> applyScenario(@PathVariable("id") Long id,
                                               @PathVariable("jobId") Long scenarioJobId);

    @GetMapping("/{id}/explanation")
    ResponseEntity<ScheduleExplanationDto> explainJob(@PathVariable("id") Long id);

    @GetMapping("/{id}/explain/line")
    ResponseEntity<ScheduleLineSlotExplanationDto> explainLineSlot(
            @PathVariable("id") Long id, @RequestParam("lineId") Long lineId,
            // ISO on both sides: without it the Feign client formats the date with the locale of the UI server.
            @RequestParam("workDate")
            @org.springframework.format.annotation.DateTimeFormat(
                    iso = org.springframework.format.annotation.DateTimeFormat.ISO.DATE) java.time.LocalDate workDate,
            @RequestParam("shiftTemplateId") Long shiftTemplateId);

    @GetMapping("/{id}/explain/order")
    ResponseEntity<ScheduleOrderExplanationDto> explainProductionOrder(
            @PathVariable("id") Long id, @RequestParam("orderId") Long orderId);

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
