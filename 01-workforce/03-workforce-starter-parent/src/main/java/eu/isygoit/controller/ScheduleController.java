package eu.isygoit.controller;

import eu.isygoit.api.ScheduleServiceApi;
import eu.isygoit.com.rest.controller.ResponseFactory;
import eu.isygoit.com.rest.controller.impl.ControllerUtils;
import eu.isygoit.dto.data.*;
import eu.isygoit.dto.response.ScenarioComparison;
import eu.isygoit.service.impl.ScheduleService;
import eu.isygoit.service.impl.ScheduleArchiveService;
import eu.isygoit.service.impl.SchedulePublicationService;
import eu.isygoit.service.impl.ScheduleProductionAnalyticsService;
import eu.isygoit.service.impl.ScheduleStaffCapacityService;
import eu.isygoit.service.impl.ScheduleMaterialReservationService;
import eu.isygoit.service.impl.UserPreferenceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;
import java.util.function.Supplier;

@Slf4j
@Validated
@RestController
@RequestMapping("/api/v1/private/workforce/schedules")
public class ScheduleController extends ControllerUtils implements ScheduleServiceApi {
    private final ScheduleService schedules;
    private final SchedulePublicationService publications;
    private final UserPreferenceService userPreferences;
    private final ScheduleArchiveService archives;
    private ScheduleProductionAnalyticsService productionAnalytics;
    private ScheduleStaffCapacityService staffCapacity;
    private ScheduleMaterialReservationService materialReservations;

    public ScheduleController(ScheduleService schedules, SchedulePublicationService publications,
                              UserPreferenceService userPreferences, ScheduleArchiveService archives) {
        this.schedules = schedules;
        this.publications = publications;
        this.userPreferences = userPreferences;
        this.archives = archives;
    }

    @Autowired
    void setProductionAnalytics(ScheduleProductionAnalyticsService productionAnalytics) {
        this.productionAnalytics = productionAnalytics;
    }

    @Autowired
    void setStaffCapacity(ScheduleStaffCapacityService staffCapacity) {
        this.staffCapacity = staffCapacity;
    }

    @Autowired
    void setMaterialReservations(ScheduleMaterialReservationService materialReservations) {
        this.materialReservations = materialReservations;
    }

    @Override
    public ResponseEntity<ScheduleDto> create(ScheduleCreateRequest request) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("create", "schedule", "new", senderTenant,
                () -> ResponseFactory.responseOk(schedules.create(senderTenant, request)));
    }

    @Override
    public ResponseEntity<List<ScheduleDto>> list() {
        return ResponseEntity.ok(schedules.list(requestContextService().getCurrentContext().getSenderTenant()));
    }

    @Override
    public ResponseEntity<eu.isygoit.dto.common.PaginatedResponseDto<ScheduleDto>> findAllFilteredByCriteria(
            String criteria, Integer page, Integer size, Long siteId) {
        return ResponseEntity.ok(schedules.findAllFilteredByCriteria(
                requestContextService().getCurrentContext().getSenderTenant(), criteria,
                page == null ? 0 : page, size == null ? 20 : size, siteId));
    }

    @Override
    public ResponseEntity<List<eu.isygoit.dto.common.CriteriaFieldDto>> getAnnotatedCriteria() {
        return ResponseEntity.ok(schedules.getAnnotatedCriteria());
    }

    @Override
    public ResponseEntity<ScheduleDto> get(Long id) {
        return ResponseEntity.ok(schedules.get(requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> updateOptions(Long id, ScheduleOptionsDto options) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("update options", "schedule", id, senderTenant,
                () -> ResponseFactory.responseOk(schedules.updateOptions(senderTenant, id, options)));
    }

    @Override
    public ResponseEntity<ScheduleSolverSettingsDto> solverSettings(Long id) {
        return ResponseEntity.ok(schedules.solverSettings(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<ScheduleSolverSettingsDto> updateSolverSettings(Long id,
                                                                          ScheduleSolverSettingsDto settings) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("update solver settings", "schedule", id, senderTenant,
                () -> ResponseEntity.ok(schedules.updateSolverSettings(senderTenant, id, settings)));
    }

    @Override
    public ResponseEntity<ScheduleDto> preflight(Long id) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("preflight", "schedule", id, senderTenant,
                () -> ResponseFactory.responseOk(schedules.preflight(senderTenant, id)));
    }

    @Override
    public ResponseEntity<ScheduleDto> generate(Long id) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("generate", "schedule", id, senderTenant,
                () -> ResponseEntity.accepted().body(schedules.generate(senderTenant, id)));
    }

    @Override
    public ResponseEntity<ScheduleDto> refreshJob(Long id) {
        return ResponseEntity.ok(schedules.refreshJob(requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> stop(Long id) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("stop", "schedule", id, senderTenant,
                () -> ResponseEntity.accepted().body(schedules.stop(senderTenant, id)));
    }

    @Override
    public ResponseEntity<ScheduleArchiveSummaryDto> archiveAndDelete(Long id) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("archive and delete", "schedule", id, senderTenant,
                () -> ResponseFactory.responseOk(archives.archiveAndDelete(
                        senderTenant, id, authenticatedUsername())));
    }

    @Override
    public ResponseEntity<ScheduleDto> resetToDraft(Long id) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("reset to draft", "schedule", id, senderTenant,
                () -> ResponseFactory.responseOk(schedules.resetToDraft(senderTenant, id)));
    }

    @Override
    public ResponseEntity<ScheduleDto> cancel(Long id) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("cancel", "schedule", id, senderTenant,
                () -> ResponseFactory.responseOk(schedules.cancel(senderTenant, id)));
    }

    @Override
    public ResponseEntity<ScheduleDto> reoptimize(Long id, ScheduleReoptimizationRequest request) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("reoptimize", "schedule", id, senderTenant,
                () -> ResponseEntity.accepted().body(schedules.reoptimize(senderTenant, id, request)));
    }

    @Override
    public ResponseEntity<List<ScheduleAssignmentAuditDto>> assignmentAudit(Long id) {
        return ResponseEntity.ok(schedules.assignmentAudit(requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<SchedulePublicationDto> publish(Long id, SchedulePublishRequest request) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("publish", "schedule", id, senderTenant,
                () -> ResponseFactory.responseOk(publications.publish(senderTenant, id, request)));
    }

    @Override
    public ResponseEntity<List<SchedulePublicationDto>> publicationHistory(Long id) {
        return ResponseEntity.ok(publications.history(requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> reopenForRevision(Long id) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("reopen for revision", "schedule", id, senderTenant,
                () -> ResponseFactory.responseOk(publications.reopenForRevision(senderTenant, id)));
    }

    @Override
    public ResponseEntity<ScheduleMetricsDto> metrics(Long id) {
        return ResponseEntity.ok(schedules.metrics(requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<List<ScheduleMaterialReservationDto>> materialReservations(Long id) {
        return ResponseEntity.ok(materialReservations.list(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<ScheduleMaterialReservationDto> createMaterialReservation(
            Long id, ScheduleMaterialReservationDto reservation) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("create material reservation", "schedule", id, tenant,
                () -> ResponseFactory.responseOk(materialReservations.create(tenant, id, reservation)));
    }

    @Override
    public ResponseEntity<ScheduleMaterialReservationDto> updateMaterialReservation(
            Long id, Long reservationId, ScheduleMaterialReservationDto reservation) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("update material reservation", "schedule", id, tenant,
                () -> ResponseFactory.responseOk(materialReservations.update(tenant, id, reservationId, reservation)));
    }

    @Override
    public ResponseEntity<Void> deleteMaterialReservation(Long id, Long reservationId) {
        String tenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("delete material reservation", "schedule", id, tenant, () -> {
            materialReservations.delete(tenant, id, reservationId);
            return ResponseFactory.responseNoContent();
        });
    }

    @Override
    public ResponseEntity<ScheduleProductionGlobalDto> productionGlobal(Long id) {
        return ResponseEntity.ok(productionAnalytics.global(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<List<ScheduleProductionMachineSlotDto>> productionMachines(Long id) {
        return ResponseEntity.ok(productionAnalytics.machines(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<List<ScheduleMachineCapacityWeekDto>> productionMachineCapacityWeeks(Long id) {
        return ResponseEntity.ok(productionAnalytics.machineCapacityWeeks(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<ScheduleStabilityReportDto> stabilityReport(Long id) {
        return ResponseEntity.ok(schedules.stabilityReport(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<List<ScheduleSkillCapacityWeekDto>> productionSkillCapacityWeeks(Long id) {
        return ResponseEntity.ok(staffCapacity.skillCapacityWeeks(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<List<ScheduleBottleneckDto>> productionBottlenecks(Long id) {
        return ResponseEntity.ok(productionAnalytics.bottlenecks(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<List<ScheduleCriticalPathDto>> productionCriticalPaths(Long id, Long orderId) {
        return ResponseEntity.ok(productionAnalytics.criticalPaths(
                requestContextService().getCurrentContext().getSenderTenant(), id, orderId));
    }

    @Override
    public ResponseEntity<List<ScheduleProductionStockSeriesDto>> productionStocks(Long id) {
        return ResponseEntity.ok(productionAnalytics.stocks(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<List<ScheduleProductionEmployeeDto>> productionEmployees(Long id) {
        return ResponseEntity.ok(productionAnalytics.employees(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<ScheduleDependencyGraphDto> productionDependencyGraph(Long id) {
        return ResponseEntity.ok(productionAnalytics.dependencyGraph(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<ScheduleProductionDashboardDto> productionDashboard(Long id) {
        return ResponseEntity.ok(productionAnalytics.dashboard(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<List<ScheduleQualificationAlertDto>> qualificationAlerts(Long id) {
        return ResponseEntity.ok(schedules.qualificationAlerts(requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<ScheduleScenarioDto> createScenario(Long id, ScheduleScenarioRequest request) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("create scenario", "schedule", id, senderTenant,
                () -> ResponseEntity.accepted().body(schedules.createScenario(senderTenant, id, request)));
    }

    @Override
    public ResponseEntity<ScenarioComparison> compareScenarios(Long id, Long leftJobId, Long rightJobId) {
        return ResponseEntity.ok(schedules.compareScenarios(
                requestContextService().getCurrentContext().getSenderTenant(), id, leftJobId, rightJobId));
    }

    @Override
    public ResponseEntity<ScheduleScenarioComparisonDto> compareScenariosDetailed(
            Long id, Long leftJobId, Long rightJobId) {
        return ResponseEntity.ok(schedules.compareScenariosDetailed(
                requestContextService().getCurrentContext().getSenderTenant(), id, leftJobId, rightJobId));
    }

    @Override
    public ResponseEntity<java.util.List<eu.isygoit.dto.data.ScheduleCalculationDto>> calculations(Long id) {
        return ResponseEntity.ok(schedules.calculations(
                requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<ScheduleDto> importCalculation(Long id, Long jobId) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("import calculation", "schedule", id + ", job " + jobId, senderTenant,
                () -> ResponseFactory.responseOk(schedules.importCalculation(senderTenant, id, jobId)));
    }

    @Override
    public ResponseEntity<ScheduleDto> applyScenario(Long id, Long scenarioJobId) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("apply scenario", "schedule", id, senderTenant,
                () -> ResponseFactory.responseOk(schedules.applyScenario(senderTenant, id, scenarioJobId)));
    }

    @Override
    public ResponseEntity<ScheduleExplanationDto> explainJob(Long id) {
        return ResponseEntity.ok(schedules.explainJob(requestContextService().getCurrentContext().getSenderTenant(), id));
    }

    @Override
    public ResponseEntity<ScheduleLineSlotExplanationDto> explainLineSlot(
            Long id, Long lineId, java.time.LocalDate workDate, Long shiftTemplateId) {
        return ResponseEntity.ok(productionAnalytics.explainLineSlot(
                requestContextService().getCurrentContext().getSenderTenant(),
                id, lineId, workDate, shiftTemplateId));
    }

    @Override
    public ResponseEntity<ScheduleOrderExplanationDto> explainProductionOrder(Long id, Long orderId) {
        return ResponseEntity.ok(productionAnalytics.explainProductionOrder(
                requestContextService().getCurrentContext().getSenderTenant(), id, orderId));
    }

    @Override
    public ResponseEntity<List<MyScheduleDto>> mySchedules() {
        return ResponseEntity.ok(schedules.myPublishedSchedules(requestContextService().getCurrentContext().getSenderTenant(), authenticatedUsername()));
    }

    @Override
    public ResponseEntity<byte[]> exportMyCalendar() {
        byte[] content = schedules.myCalendar(requestContextService().getCurrentContext().getSenderTenant(), authenticatedUsername())
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/calendar; charset=UTF-8"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"workforce-schedule.ics\"")
                .body(content);
    }

    @Override
    public ResponseEntity<List<SchedulePublicationNotificationDto>> myNotifications() {
        return ResponseEntity.ok(publications.myNotifications(
                requestContextService().getCurrentContext().getSenderTenant(), authenticatedUsername()));
    }

    @Override
    public ResponseEntity<UserPreferenceDto> myGanttPreferences() {
        return ResponseEntity.ok(new UserPreferenceDto(userPreferences.getGanttPreferences(
                requestContextService().getCurrentContext().getSenderTenant(), authenticatedUsername())));
    }

    @Override
    public ResponseEntity<UserPreferenceDto> saveMyGanttPreferences(UserPreferenceDto preferences) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("save Gantt preferences", "user", "current user", senderTenant,
                () -> ResponseFactory.responseOk(new UserPreferenceDto(userPreferences.saveGanttPreferences(
                        senderTenant, authenticatedUsername(), preferences == null ? null : preferences.value()))));
    }

    @Override
    public ResponseEntity<Void> markMyNotificationRead(Long notificationId) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("mark notification as read", "notification", notificationId, senderTenant, () -> {
            publications.markMyNotificationRead(senderTenant, authenticatedUsername(), notificationId);
            return ResponseFactory.responseNoContent();
        });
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
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("import result", "schedule", id, senderTenant,
                () -> ResponseFactory.responseOk(schedules.importResult(senderTenant, id)));
    }

    @Override
    public ResponseEntity<ScheduleDto> validate(Long id) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("validate", "schedule", id, senderTenant,
                () -> ResponseFactory.responseOk(schedules.validate(senderTenant, id)));
    }

    @Override
    public ResponseEntity<ScheduleDto> updateAssignmentLock(Long id, Long assignmentId,
                                                            ScheduleAssignmentLockRequest request) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("update lock", "schedule assignment", id + ", assignment " + assignmentId, senderTenant,
                () -> ResponseFactory.responseOk(schedules.updateAssignmentLock(
                        senderTenant, id, assignmentId, request)));
    }

    @Override
    public ResponseEntity<ScheduleDto> swapAssignments(Long id, Long assignmentId, Long otherAssignmentId) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("swap assignments", "schedule", id + ", assignment " + assignmentId, senderTenant,
                () -> ResponseFactory.responseOk(schedules.swapAssignments(
                        senderTenant, id, assignmentId, otherAssignmentId)));
    }

    @Override
    public ResponseEntity<ScheduleDto> deleteAssignment(Long id, Long assignmentId) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("delete assignment", "schedule", id + ", assignment " + assignmentId, senderTenant,
                () -> ResponseFactory.responseOk(schedules.deleteAssignment(senderTenant, id, assignmentId)));
    }

    @Override
    public ResponseEntity<ScheduleDto> updateAssignment(Long id, Long assignmentId,
                                                        ScheduleAssignmentUpdateRequest request) {
        String senderTenant = requestContextService().getCurrentContext().getSenderTenant();
        return executeMutation("update assignment", "schedule", id + ", assignment " + assignmentId, senderTenant,
                () -> ResponseFactory.responseOk(schedules.updateAssignment(
                        senderTenant, id, assignmentId, request)));
    }

    private <T> ResponseEntity<T> executeMutation(String operation, String entity, Object entityId,
                                                  String senderTenant, Supplier<ResponseEntity<T>> action) {
        log.debug("Starting {} for {} id={} tenant={}", operation, entity, entityId, senderTenant);
        try {
            ResponseEntity<T> response = action.get();
            log.info("Successfully completed {} for {} id={} tenant={}", operation, entity, entityId, senderTenant);
            return response;
        } catch (Exception e) {
            log.error("Failed to {} {} id={} tenant={}", operation, entity, entityId, senderTenant, e);
            return getBackExceptionResponse(e);
        }
    }
}
