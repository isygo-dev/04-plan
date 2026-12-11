package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.audit.TenantContext;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.dto.data.*;
import eu.isygoit.dto.request.PlanningRequest;
import eu.isygoit.dto.request.SolverOptions;
import eu.isygoit.dto.request.Task;
import eu.isygoit.dto.data.PlanJobStatusDto;
import eu.isygoit.dto.response.SolveResult;
import eu.isygoit.dto.response.ValidationReportDto;
import eu.isygoit.enums.*;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.model.*;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.remote.plan.PlanJobFeignService;
import eu.isygoit.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Slf4j
@Service
@Transactional
@InjectCodeGen(value = NextCodeService.class)
public class ScheduleService extends CodeAssignableTenantService<Long, Schedule, ScheduleRepository> {
    private static final Pattern TASK_ID = Pattern.compile("^coverage-(\\d+)-(\\d{4}-\\d{2}-\\d{2})-(\\d+)$");

    private final ScheduleRepository schedules;
    private final ScheduleAssignmentRepository assignments;
    private final ScheduleFindingRepository findings;
    private final SiteRepository sites;
    private final RuleSetRepository ruleSets;
    private final EmployeeRepository employees;
    private final CoverageRequirementRepository coverageRequirements;
    private final EmployeeAvailabilityRepository availabilities;
    private final EmployeeAvailabilityBlockRepository availabilityBlocks;
    private final LeaveRequestRepository leaveRequests;
    private final EmployeeContractRepository contracts;
    private final WorkforceCalendarEntryRepository calendarEntries;
    private final EmployeePreferenceRepository preferences;
    private final PlanJobFeignService planJobs;
    private final PlanningRequestBuilder requestBuilder;
    private final ScheduleVerifier verifier = new ScheduleVerifier();
    private final int maximumWeeks;

    public ScheduleService(ScheduleRepository schedules, ScheduleAssignmentRepository assignments,
                           ScheduleFindingRepository findings, SiteRepository sites, RuleSetRepository ruleSets,
                           EmployeeRepository employees, CoverageRequirementRepository coverageRequirements,
                           EmployeeAvailabilityRepository availabilities,
                           EmployeeAvailabilityBlockRepository availabilityBlocks,
                           LeaveRequestRepository leaveRequests, EmployeeContractRepository contracts,
                           WorkforceCalendarEntryRepository calendarEntries,
                           EmployeePreferenceRepository preferences, PlanJobFeignService planJobs,
                           PlanningRequestBuilder requestBuilder,
                           @Value("${workforce.planning.max-weeks:12}") int maximumWeeks) {
        this.schedules = schedules;
        this.assignments = assignments;
        this.findings = findings;
        this.sites = sites;
        this.ruleSets = ruleSets;
        this.employees = employees;
        this.coverageRequirements = coverageRequirements;
        this.availabilities = availabilities;
        this.availabilityBlocks = availabilityBlocks;
        this.leaveRequests = leaveRequests;
        this.contracts = contracts;
        this.calendarEntries = calendarEntries;
        this.preferences = preferences;
        this.planJobs = planJobs;
        this.requestBuilder = requestBuilder;
        this.maximumWeeks = maximumWeeks;
    }

    public ScheduleDto create(String tenant, ScheduleCreateRequest request) {
        if (request == null || request.siteId() == null || request.ruleSetId() == null
                || request.startDate() == null || request.endDate() == null) {
            throw new BadRequestException("Site, rule set and a complete date range are required.");
        }
        LocalDate start = request.startDate();
        LocalDate end = request.endDate();
        if (end.isBefore(start) || ChronoUnit.DAYS.between(start, end) + 1 > maximumWeeks * 7L) {
            throw new BadRequestException("The schedule period must be ordered and no longer than "
                    + maximumWeeks + " weeks.");
        }
        Site site = sites.findForScheduleUpdate(tenant, request.siteId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected site is unavailable for this tenant."));
        RuleSet ruleSet = ruleSets.findByTenantIgnoreCaseAndId(tenant, request.ruleSetId())
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .orElseThrow(() -> new BadRequestException("The selected rule set is unavailable for this tenant."));
        if (!schedules.findActiveOverlapping(tenant, site.getId(), start, end).isEmpty()) {
            throw new BadRequestException("An active schedule already overlaps this site and period.");
        }
        Schedule schedule = Schedule.builder().site(site).ruleSet(ruleSet).startDate(start).endDate(end)
                .status(ScheduleStatus.DRAFT).engine(SolverOptions.ENGINE_CP_SAT)
                .maxTimeSeconds(SolverOptions.DEFAULT_MAX_TIME_SECONDS).seed(SolverOptions.DEFAULT_SEED)
                .build();
        return toDto(super.create(tenant, schedule), tenant);
    }

    @Transactional(readOnly = true)
    public List<ScheduleDto> list(String tenant) {
        return schedules.findByTenantIgnoreCase(tenant).stream()
                .sorted(Comparator.comparing(Schedule::getStartDate).reversed()
                        .thenComparing(Schedule::getId))
                .map(schedule -> toDto(schedule, tenant)).toList();
    }

    @Transactional(readOnly = true)
    public ScheduleDto get(String tenant, Long id) {
        return toDto(requireSchedule(tenant, id), tenant);
    }

    public ScheduleDto updateOptions(String tenant, Long id, ScheduleOptionsDto options) {
        Schedule schedule = requireSchedule(tenant, id);
        ensureDraft(schedule);
        if (options == null) {
            throw new BadRequestException("Generation options are required.");
        }
        String engine = SolverOptions.normalizeEngine(options.engine());
        if (!Set.of(SolverOptions.ENGINE_CP_SAT, SolverOptions.ENGINE_TIMEFOLD, SolverOptions.ENGINE_AUTO)
                .contains(engine)) {
            throw new BadRequestException("Engine must be cp_sat, timefold, or auto.");
        }
        int maxTime = options.maxTimeSeconds() == null
                ? SolverOptions.DEFAULT_MAX_TIME_SECONDS : options.maxTimeSeconds();
        long seed = options.seed() == null ? SolverOptions.DEFAULT_SEED : options.seed();
        if (maxTime < 1 || maxTime > 3600 || seed != (int) seed) {
            throw new BadRequestException("Time limit must be 1–3600 seconds and seed must fit a 32-bit integer.");
        }
        schedule.setEngine(engine);
        schedule.setMaxTimeSeconds(maxTime);
        schedule.setSeed(seed);
        return toDto(schedules.save(schedule), tenant);
    }

    public ScheduleDto preflight(String tenant, Long id) {
        Schedule schedule = requireSchedule(tenant, id);
        ensureDraft(schedule);
        List<ScheduleFinding> currentFindings = evaluatePreflight(tenant, schedule, true);
        return toDto(schedule, tenant, currentFindings);
    }

    public ScheduleDto generate(String tenant, Long id) {
        Schedule schedule = requireSchedule(tenant, id);
        ensureDraft(schedule);
        List<ScheduleFinding> currentFindings = evaluatePreflight(tenant, schedule, true);
        if (currentFindings.stream().anyMatch(finding ->
                finding.getSeverity() == ScheduleFindingSeverity.BLOCKING)) {
            throw new BadRequestException("Generation is blocked by preflight findings.");
        }
        schedule.setGenerationAttempt(schedule.getGenerationAttempt() + 1);
        PlanningRequest request = buildRequest(tenant, schedule).request();
        var response = planJobs.submit(request);
        if (response == null || response.getBody() == null || response.getBody().getId() == null) {
            throw new IllegalStateException("Plan Core accepted no job identifier.");
        }
        schedule.setPlanJobId(response.getBody().getId());
        schedule.setPlanJobStatus(response.getBody().getStatus() == null
                ? "CREATED" : response.getBody().getStatus().name());
        schedule.setStatus(ScheduleStatus.GENERATING);
        return toDto(schedules.save(schedule), tenant);
    }

    public ScheduleDto refreshJob(String tenant, Long id) {
        Schedule schedule = requireSchedule(tenant, id);
        if (schedule.getPlanJobId() == null) {
            throw new BadRequestException("This schedule has no Plan Core job.");
        }
        PlanJobStatusDto status = planJobs.getStatus(schedule.getPlanJobId()).getBody();
        if (status == null) {
            throw new IllegalStateException("Plan Core returned no job status.");
        }
        schedule.setPlanJobStatus(status.status().name());
        switch (status.status()) {
            case SUCCEEDED -> schedule.setStatus(ScheduleStatus.GENERATED);
            case FAILED, INFEASIBLE, CANCELLED -> schedule.setStatus(ScheduleStatus.DRAFT);
            default -> schedule.setStatus(ScheduleStatus.GENERATING);
        }
        return toDto(schedules.save(schedule), tenant);
    }

    public ScheduleDto stop(String tenant, Long id) {
        Schedule schedule = requireSchedule(tenant, id);
        if (schedule.getPlanJobId() == null || schedule.getStatus() != ScheduleStatus.GENERATING) {
            throw new BadRequestException("There is no running generation to stop.");
        }
        PlanJobStatusDto status = planJobs.getStatus(schedule.getPlanJobId()).getBody();
        if (status == null) {
            throw new IllegalStateException("Plan Core returned no job status.");
        }
        if (status.status() == IEnumJobStatusCode.Types.CREATED
                || status.status() == IEnumJobStatusCode.Types.ACCEPTED) {
            planJobs.cancel(schedule.getPlanJobId());
            schedule.setPlanJobStatus(IEnumJobStatusCode.Types.CANCELLED.name());
        } else if (status.status() == IEnumJobStatusCode.Types.VALIDATING
                || status.status() == IEnumJobStatusCode.Types.NORMALIZING
                || status.status() == IEnumJobStatusCode.Types.SOLVING
                || status.status() == IEnumJobStatusCode.Types.STOPPING) {
            planJobs.stop(schedule.getPlanJobId());
            schedule.setPlanJobStatus(IEnumJobStatusCode.Types.STOPPING.name());
        } else {
            throw new BadRequestException("The Plan Core job is no longer running.");
        }
        schedule.setStatus(ScheduleStatus.DRAFT);
        return toDto(schedules.save(schedule), tenant);
    }

    public ScheduleDto cancel(String tenant, Long id) {
        Schedule schedule = requireSchedule(tenant, id);
        if (schedule.getPlanJobId() == null || schedule.getStatus() != ScheduleStatus.GENERATING) {
            throw new BadRequestException("There is no pending generation to cancel.");
        }
        PlanJobStatusDto status = planJobs.getStatus(schedule.getPlanJobId()).getBody();
        if (status == null || (status.status() != IEnumJobStatusCode.Types.CREATED
                && status.status() != IEnumJobStatusCode.Types.ACCEPTED)) {
            throw new BadRequestException("Only a Plan Core job that has not started can be cancelled.");
        }
        planJobs.cancel(schedule.getPlanJobId());
        schedule.setPlanJobStatus(IEnumJobStatusCode.Types.CANCELLED.name());
        schedule.setStatus(ScheduleStatus.DRAFT);
        return toDto(schedules.save(schedule), tenant);
    }

    public ScheduleDto importResult(String tenant, Long id) {
        Schedule schedule = requireSchedule(tenant, id);
        if (schedule.getPlanJobId() == null) {
            throw new BadRequestException("This schedule has no Plan Core job to import.");
        }
        Long jobId = schedule.getPlanJobId();
        if (schedule.getImportedJobIds().contains(jobId)) {
            return toDto(schedule, tenant);
        }
        PlanJobStatusDto status = planJobs.getStatus(jobId).getBody();
        if (status == null || !status.resultAvailable()) {
            throw new BadRequestException("The Plan Core job has no completed result to import.");
        }
        SolveResult result = planJobs.getResult(jobId).getBody();
        if (result == null || result.solution() == null
                || !(result.status() == IEnumSolverStatus.Types.OPTIMAL
                || result.status() == IEnumSolverStatus.Types.FEASIBLE
                || result.status() == IEnumSolverStatus.Types.STOPPED_FEASIBLE)) {
            throw new BadRequestException("Only a feasible Plan Core result can be imported.");
        }
        PlanningRequest submittedRequest = planJobs.getRequest(jobId).getBody();
        if (submittedRequest == null) {
            throw importDivergence(schedule, jobId,
                    "Plan Core returned no stored request for the completed job.");
        }
        Map<String, Task> submittedTasks = new HashMap<>();
        submittedRequest.tasks().forEach(task -> submittedTasks.put(task.id(), task));
        Map<String, Employee> submittedResources = new HashMap<>();
        employees.findByTenantIgnoreCase(tenant).stream()
                .filter(employee -> employee.getId() != null)
                .filter(employee -> employee.getSite() != null
                        && Objects.equals(employee.getSite().getId(), schedule.getSite().getId()))
                .forEach(employee -> submittedResources.put(
                        PlanningRequestBuilder.resourceId(schedule.getId(), employee.getId()), employee));
        List<CoverageRequirement> requirements = coverageRequirements.findByTenantIgnoreCase(tenant);
        Map<Long, CoverageRequirement> requirementsById = new HashMap<>();
        requirements.forEach(requirement -> requirementsById.put(requirement.getId(), requirement));
        Map<String, ScheduleAssignment> lockedByTask = new HashMap<>();
        assignments.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()).stream()
                .filter(value -> Boolean.TRUE.equals(value.getLocked()))
                .forEach(value -> lockedByTask.put(value.getSourceTaskId(), value));
        List<ScheduleAssignment> toImport = new ArrayList<>();
        Set<String> importedTaskIds = new HashSet<>();
        for (var assignment : result.solution().assignments()) {
            if (!importedTaskIds.add(assignment.taskId())) {
                throw importDivergence(schedule, jobId, "Plan Core returned a duplicate task assignment.");
            }
            Matcher parsed = TASK_ID.matcher(assignment.taskId());
            if (!parsed.matches() || assignment.resources() == null || assignment.resources().size() != 1) {
                throw importDivergence(schedule, jobId,
                        "Plan Core result contains an unknown Workforce task mapping.");
            }
            Task submittedTask = submittedTasks.get(assignment.taskId());
            String resourceId = assignment.resources().get(0).resourceId();
            if (submittedTask == null || !submittedTask.effectiveRequirements().get(0)
                    .selector().resourceIds().contains(resourceId)) {
                throw importDivergence(schedule, jobId,
                        "Plan Core result does not match the stored eligible-candidate request.");
            }
            ScheduleAssignment locked = lockedByTask.get(assignment.taskId());
            Employee employee = submittedResources.get(resourceId);
            if (employee == null) {
                throw importDivergence(schedule, jobId, "Plan Core result contains an unknown Workforce resource.");
            }
            Long employeeId = employee.getId();
            LocalDate workDate = LocalDate.parse(parsed.group(2));
            if (locked != null) {
                if (!Objects.equals(locked.getEmployee().getId(), employeeId)
                        || !Objects.equals(locked.getStartAt(), assignment.start())) {
                    throw importDivergence(schedule, jobId,
                            "Plan Core result diverged from a locked Workforce assignment.");
                }
                continue;
            }
            CoverageRequirement requirement = requirementsById.get(Long.valueOf(parsed.group(1)));
            if (requirement == null || !Objects.equals(requirement.getSite().getId(), schedule.getSite().getId())) {
                throw importDivergence(schedule, jobId,
                        "Plan Core result references a coverage requirement outside this tenant/site.");
            }
            if (!employee.isEligibleForPlanning(workDate) || employee.getSite() == null
                    || !Objects.equals(employee.getSite().getId(), schedule.getSite().getId())) {
                throw importDivergence(schedule, jobId, "Plan Core assigned an ineligible employee.");
            }
            boolean contracted = contracts.findByTenantIgnoreCase(tenant).stream().anyMatch(contract ->
                    contract.getEmployee() != null && Objects.equals(contract.getEmployee().getId(), employeeId)
                            && Boolean.TRUE.equals(contract.getActive())
                            && (contract.getStartDate() == null || !workDate.isBefore(contract.getStartDate()))
                            && (contract.getEndDate() == null || !workDate.isAfter(contract.getEndDate())));
            if (!contracted) {
                throw importDivergence(schedule, jobId,
                        "Plan Core assigned an employee without an active contract.");
            }
            toImport.add(ScheduleAssignment.builder().schedule(schedule).employee(employee)
                    .position(requirement.getPosition()).shiftTemplate(requirement.getShiftTemplate())
                    .workDate(workDate).startAt(assignment.start()).endAt(assignment.end())
                    .sourceJobId(jobId).sourceTaskId(assignment.taskId()).locked(false).build());
        }
        if (lockedByTask.keySet().stream().anyMatch(taskId -> !importedTaskIds.contains(taskId))) {
            throw importDivergence(schedule, jobId, "Plan Core omitted a locked Workforce assignment.");
        }
        List<ScheduleAssignment> assignmentsToVerify = new ArrayList<>(lockedByTask.values());
        assignmentsToVerify.addAll(toImport);
        List<ScheduleVerifier.Violation> violations = verifier.verify(schedule, assignmentsToVerify, requirements,
                availabilities.findByTenantIgnoreCase(tenant),
                availabilityBlocks.findByTenantIgnoreCase(tenant),
                leaveRequests.findByTenantIgnoreCase(tenant),
                contracts.findByTenantIgnoreCase(tenant),
                calendarEntries.findByTenantIgnoreCase(tenant));
        if (!violations.isEmpty()) {
            log.error("Independent Workforce verification rejected schedule {} and job {} with violations {}",
                    schedule.getId(), jobId, violations.stream().map(ScheduleVerifier.Violation::code).distinct().toList());
            throw importDivergence(schedule, jobId,
                    "Independent Workforce verification rejected the Plan Core result: "
                            + violations.get(0).code() + ".");
        }
        assignments.deleteByTenantIgnoreCaseAndScheduleIdAndLockedFalse(tenant, schedule.getId());
        assignments.saveAll(toImport);
        schedule.getImportedJobIds().add(jobId);
        schedule.setStatus(ScheduleStatus.GENERATED);
        schedule.setPlanJobStatus(status.status().name());
        schedules.save(schedule);
        return toDto(schedule, tenant);
    }

    public ScheduleDto validate(String tenant, Long id) {
        Schedule schedule = requireSchedule(tenant, id);
        if (schedule.getStatus() != ScheduleStatus.GENERATED
                && schedule.getStatus() != ScheduleStatus.VALIDATED) {
            throw new BadRequestException("Only a generated schedule can be validated.");
        }
        List<ScheduleAssignment> currentAssignments =
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        List<ScheduleVerifier.Violation> violations;
        if (currentAssignments.isEmpty()) {
            violations = List.of(new ScheduleVerifier.Violation("NO_ASSIGNMENTS", "Schedule",
                    String.valueOf(schedule.getId()), "The schedule has no assignments to validate."));
        } else {
            violations = verifier.verify(schedule, currentAssignments,
                    coverageRequirements.findByTenantIgnoreCase(tenant),
                    availabilities.findByTenantIgnoreCase(tenant),
                    availabilityBlocks.findByTenantIgnoreCase(tenant),
                    leaveRequests.findByTenantIgnoreCase(tenant),
                    contracts.findByTenantIgnoreCase(tenant),
                    calendarEntries.findByTenantIgnoreCase(tenant));
        }
        findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        List<ScheduleFinding> validationFindings = violations.stream()
                .map(violation -> finding(tenant, schedule, violation.code(),
                        ScheduleFindingSeverity.BLOCKING, violation.message(),
                        violation.objectType(), violation.objectId()))
                .toList();
        List<ScheduleFinding> saved = findings.saveAll(validationFindings);
        schedule.setStatus(saved.isEmpty() ? ScheduleStatus.VALIDATED : ScheduleStatus.GENERATED);
        schedules.save(schedule);
        return toDto(schedule, tenant, saved);
    }

    public ScheduleDto updateAssignmentLock(String tenant, Long scheduleId, Long assignmentId,
                                            ScheduleAssignmentLockRequest request) {
        Schedule schedule = requireSchedule(tenant, scheduleId);
        if (schedule.getStatus() != ScheduleStatus.GENERATED
                && schedule.getStatus() != ScheduleStatus.VALIDATED) {
            throw new BadRequestException("Assignments can only be locked on a generated schedule.");
        }
        if (request == null) {
            throw new BadRequestException("A lock state is required.");
        }
        ScheduleAssignment assignment = assignments.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId).stream()
                .filter(value -> Objects.equals(value.getId(), assignmentId))
                .findFirst().orElseThrow(() -> new ObjectNotFoundException("Schedule assignment not found."));
        if (Boolean.TRUE.equals(assignment.getLocked()) == request.locked()) {
            return toDto(schedule, tenant);
        }
        assignment.setLocked(request.locked());
        assignments.save(assignment);
        if (schedule.getStatus() == ScheduleStatus.VALIDATED) {
            schedule.setStatus(ScheduleStatus.GENERATED);
            findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        }
        schedules.save(schedule);
        return toDto(schedule, tenant);
    }

    public ScheduleDto swapAssignments(String tenant, Long scheduleId, Long assignmentId, Long otherAssignmentId) {
        Schedule schedule = requireSchedule(tenant, scheduleId);
        if (schedule.getStatus() != ScheduleStatus.GENERATED
                && schedule.getStatus() != ScheduleStatus.VALIDATED) {
            throw new BadRequestException("Assignments can only be swapped on a generated schedule.");
        }
        if (assignmentId == null || otherAssignmentId == null || Objects.equals(assignmentId, otherAssignmentId)) {
            throw new BadRequestException("Two different assignments are required for a swap.");
        }
        List<ScheduleAssignment> currentAssignments =
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        ScheduleAssignment assignment = currentAssignments.stream()
                .filter(value -> Objects.equals(value.getId(), assignmentId))
                .findFirst().orElseThrow(() -> new ObjectNotFoundException("Schedule assignment not found."));
        ScheduleAssignment other = currentAssignments.stream()
                .filter(value -> Objects.equals(value.getId(), otherAssignmentId))
                .findFirst().orElseThrow(() -> new ObjectNotFoundException("Schedule assignment not found."));
        if (Boolean.TRUE.equals(assignment.getLocked()) || Boolean.TRUE.equals(other.getLocked())) {
            throw new BadRequestException("Locked assignments cannot be swapped.");
        }
        if (Objects.equals(assignment.getEmployee().getId(), other.getEmployee().getId())) {
            return toDto(schedule, tenant);
        }

        List<ScheduleVerifier.Violation> existingViolations =
                verifyAssignments(tenant, schedule, currentAssignments);
        Employee employee = assignment.getEmployee();
        Employee otherEmployee = other.getEmployee();
        assignment.setEmployee(otherEmployee);
        other.setEmployee(employee);
        List<ScheduleVerifier.Violation> introduced =
                introducedViolations(existingViolations, verifyAssignments(tenant, schedule, currentAssignments));
        if (!introduced.isEmpty()) {
            assignment.setEmployee(employee);
            other.setEmployee(otherEmployee);
            throw assignmentViolation(introduced);
        }

        assignment.setOrigin(ScheduleAssignmentOrigin.MANUAL);
        other.setOrigin(ScheduleAssignmentOrigin.MANUAL);
        assignments.saveAll(List.of(assignment, other));
        schedule.setStatus(ScheduleStatus.GENERATED);
        findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        schedules.save(schedule);
        log.info("Manually swapped Workforce schedule {} assignments {} and {}", scheduleId,
                assignmentId, otherAssignmentId);
        return toDto(schedule, tenant);
    }

    public ScheduleDto deleteAssignment(String tenant, Long scheduleId, Long assignmentId) {
        Schedule schedule = requireSchedule(tenant, scheduleId);
        if (schedule.getStatus() != ScheduleStatus.GENERATED
                && schedule.getStatus() != ScheduleStatus.VALIDATED) {
            throw new BadRequestException("Assignments can only be deleted from a generated schedule.");
        }
        List<ScheduleAssignment> currentAssignments =
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        ScheduleAssignment assignment = currentAssignments.stream()
                .filter(value -> Objects.equals(value.getId(), assignmentId))
                .findFirst().orElseThrow(() -> new ObjectNotFoundException("Schedule assignment not found."));
        if (Boolean.TRUE.equals(assignment.getLocked())) {
            throw new BadRequestException("A locked assignment cannot be deleted.");
        }
        List<ScheduleVerifier.Violation> existingViolations =
                verifyAssignments(tenant, schedule, currentAssignments);
        List<ScheduleAssignment> remainingAssignments = currentAssignments.stream()
                .filter(value -> !Objects.equals(value.getId(), assignmentId)).toList();
        List<ScheduleVerifier.Violation> introduced =
                introducedViolations(existingViolations, verifyAssignments(tenant, schedule, remainingAssignments));
        if (!introduced.isEmpty()) {
            throw assignmentViolation(introduced);
        }

        assignments.delete(assignment);
        schedule.setStatus(ScheduleStatus.GENERATED);
        findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        schedules.save(schedule);
        log.info("Manually deleted Workforce schedule {} assignment {}", scheduleId, assignmentId);
        return toDto(schedule, tenant);
    }

    public ScheduleDto updateAssignment(String tenant, Long scheduleId, Long assignmentId,
                                        ScheduleAssignmentUpdateRequest request) {
        Schedule schedule = requireSchedule(tenant, scheduleId);
        if (schedule.getStatus() != ScheduleStatus.GENERATED
                && schedule.getStatus() != ScheduleStatus.VALIDATED) {
            throw new BadRequestException("Assignments can only be edited on a generated schedule.");
        }
        if (request == null || (request.employeeId() == null && request.workDate() == null)) {
            throw new BadRequestException("An employee or work date change is required.");
        }
        List<ScheduleAssignment> currentAssignments =
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        ScheduleAssignment assignment = currentAssignments.stream()
                .filter(value -> Objects.equals(value.getId(), assignmentId))
                .findFirst().orElseThrow(() -> new ObjectNotFoundException("Schedule assignment not found."));
        if (Boolean.TRUE.equals(assignment.getLocked())) {
            throw new BadRequestException("A locked assignment cannot be changed.");
        }
        Employee replacement = request.employeeId() == null ? assignment.getEmployee()
                : employees.findByTenantIgnoreCaseAndId(tenant, request.employeeId())
                .orElseThrow(() -> new BadRequestException("The selected employee is unavailable for this tenant."));
        LocalDate replacementDate = request.workDate() == null ? assignment.getWorkDate() : request.workDate();
        if (replacementDate.isBefore(schedule.getStartDate()) || replacementDate.isAfter(schedule.getEndDate())) {
            throw new BadRequestException("The assignment date must be within the schedule period.");
        }
        if (Objects.equals(replacement.getId(), assignment.getEmployee().getId())
                && Objects.equals(replacementDate, assignment.getWorkDate())) {
            return toDto(schedule, tenant);
        }

        CoverageRequirement movedRequirement = null;
        String movedSlotIndex = null;
        if (!Objects.equals(replacementDate, assignment.getWorkDate())) {
            Matcher taskId = assignment.getSourceTaskId() == null
                    ? null : TASK_ID.matcher(assignment.getSourceTaskId());
            if (taskId == null || !taskId.matches()) {
                throw new BadRequestException("The assignment cannot be moved because its coverage slot is unknown.");
            }
            Long requirementId = Long.valueOf(taskId.group(1));
            movedSlotIndex = taskId.group(3);
            movedRequirement = coverageRequirements.findByTenantIgnoreCase(tenant).stream()
                    .filter(requirement -> Boolean.TRUE.equals(requirement.getActive())
                            && requirement.getSite() != null
                            && Objects.equals(requirement.getSite().getId(), schedule.getSite().getId())
                            && Objects.equals(requirement.getId(), requirementId)
                            && requirement.getPosition() != null
                            && Objects.equals(requirement.getPosition().getId(), assignment.getPosition().getId())
                            && requirement.getShiftTemplate() != null
                            && Objects.equals(requirement.getShiftTemplate().getId(),
                                    assignment.getShiftTemplate().getId())
                            && (requirement.getStartDate() == null
                                    || !replacementDate.isBefore(requirement.getStartDate()))
                            && (requirement.getEndDate() == null
                                    || !replacementDate.isAfter(requirement.getEndDate()))
                            && matchesDay(requirement.getDayType(), replacementDate.getDayOfWeek()))
                    .findFirst().orElseThrow(() -> new BadRequestException(
                            "The assignment date has no active coverage requirement for this shift."));
        }

        List<ScheduleVerifier.Violation> existingViolations = verifyAssignments(tenant, schedule, currentAssignments);
        Employee previous = assignment.getEmployee();
        LocalDate previousDate = assignment.getWorkDate();
        Instant previousStart = assignment.getStartAt();
        Instant previousEnd = assignment.getEndAt();
        String previousTaskId = assignment.getSourceTaskId();
        assignment.setEmployee(replacement);
        assignment.setWorkDate(replacementDate);
        if (movedRequirement != null) {
            assignment.setSourceTaskId("coverage-" + movedRequirement.getId() + "-" + replacementDate + "-"
                    + movedSlotIndex);
            if (currentAssignments.stream().anyMatch(value -> value != assignment
                    && Objects.equals(value.getSourceTaskId(), assignment.getSourceTaskId()))) {
                assignment.setSourceTaskId(previousTaskId);
                throw new BadRequestException("The selected coverage slot is already assigned.");
            }
        }
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        ShiftTemplate shift = assignment.getShiftTemplate();
        LocalDate endDate = shift.getEndTime().isAfter(shift.getStartTime())
                ? replacementDate : replacementDate.plusDays(1);
        assignment.setStartAt(replacementDate.atTime(shift.getStartTime()).atZone(zone).toInstant());
        assignment.setEndAt(endDate.atTime(shift.getEndTime()).atZone(zone).toInstant());
        List<ScheduleVerifier.Violation> updatedViolations = verifyAssignments(tenant, schedule, currentAssignments);
        List<ScheduleVerifier.Violation> introduced = introducedViolations(existingViolations, updatedViolations);
        if (!introduced.isEmpty()) {
            assignment.setEmployee(previous);
            assignment.setWorkDate(previousDate);
            assignment.setStartAt(previousStart);
            assignment.setEndAt(previousEnd);
            assignment.setSourceTaskId(previousTaskId);
            throw assignmentViolation(introduced);
        }

        assignment.setOrigin(ScheduleAssignmentOrigin.MANUAL);
        assignments.save(assignment);
        schedule.setStatus(ScheduleStatus.GENERATED);
        findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        schedules.save(schedule);
        log.info("Manually reassigned Workforce schedule {} assignment {}", scheduleId, assignmentId);
        return toDto(schedule, tenant);
    }

    private List<ScheduleVerifier.Violation> introducedViolations(List<ScheduleVerifier.Violation> existing,
                                                                   List<ScheduleVerifier.Violation> updated) {
        Set<ScheduleVerifier.Violation> baseline = new HashSet<>(existing);
        return updated.stream().filter(value -> !baseline.contains(value)).toList();
    }

    private BadRequestException assignmentViolation(List<ScheduleVerifier.Violation> violations) {
        return new BadRequestException("Assignment change violates Workforce rules: "
                + violations.stream().map(ScheduleVerifier.Violation::code).distinct().sorted()
                .collect(java.util.stream.Collectors.joining(", ")));
    }

    private List<ScheduleVerifier.Violation> verifyAssignments(String tenant, Schedule schedule,
                                                                List<ScheduleAssignment> currentAssignments) {
        return verifier.verify(schedule, currentAssignments,
                coverageRequirements.findByTenantIgnoreCase(tenant),
                availabilities.findByTenantIgnoreCase(tenant),
                availabilityBlocks.findByTenantIgnoreCase(tenant),
                leaveRequests.findByTenantIgnoreCase(tenant),
                contracts.findByTenantIgnoreCase(tenant),
                calendarEntries.findByTenantIgnoreCase(tenant));
    }

    private boolean matchesDay(CoverageDayType type, DayOfWeek day) {
        return type == null || type == CoverageDayType.EVERY_DAY
                || (type == CoverageDayType.WEEKDAY && day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY)
                || (type == CoverageDayType.WEEKEND && (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY));
    }

    private IllegalStateException importDivergence(Schedule schedule, Long jobId, String reason) {
        log.error("Schedule result import rejected for schedule {} and Plan Core job {}: {}",
                schedule.getId(), jobId, reason);
        return new IllegalStateException(reason);
    }

    private List<ScheduleFinding> evaluatePreflight(String tenant, Schedule schedule, boolean validateWithCore) {
        findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        List<ScheduleFinding> result = new ArrayList<>();
        List<CoverageRequirement> requirements = coverageRequirements.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .filter(value -> value.getSite() != null
                        && Objects.equals(value.getSite().getId(), schedule.getSite().getId()))
                .filter(value -> value.getStartDate() == null || !value.getStartDate().isAfter(schedule.getEndDate()))
                .filter(value -> value.getEndDate() == null || !value.getEndDate().isBefore(schedule.getStartDate()))
                .toList();
        if (requirements.isEmpty()) {
            result.add(finding(tenant, schedule, "NO_COVERAGE_REQUIREMENTS", ScheduleFindingSeverity.BLOCKING,
                    "No active coverage requirements overlap this schedule period.", "Schedule", schedule.getId()));
        }
        List<Employee> siteEmployees = employees.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> value.getSite() != null
                        && Objects.equals(value.getSite().getId(), schedule.getSite().getId()))
                .toList();
        List<EmployeeContract> tenantContracts = contracts.findByTenantIgnoreCase(tenant);
        List<CoverageRequirement> activeRequirements = requirements.stream()
                .filter(value -> Boolean.TRUE.equals(value.getActive())).toList();
        List<EmployeeAvailability> tenantAvailabilities = availabilities.findByTenantIgnoreCase(tenant);
        List<EmployeeAvailabilityBlock> tenantBlocks = availabilityBlocks.findByTenantIgnoreCase(tenant);
        List<LeaveRequest> tenantLeaves = leaveRequests.findByTenantIgnoreCase(tenant);
        List<WorkforceCalendarEntry> tenantCalendar = calendarEntries.findByTenantIgnoreCase(tenant);
        List<EmployeePreference> tenantPreferences = preferences.findByTenantIgnoreCase(tenant);
        List<ScheduleAssignment> existingAssignments =
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());

        for (Employee employee : siteEmployees) {
            boolean eligibleAnyDay = false;
            for (LocalDate day = schedule.getStartDate(); !day.isAfter(schedule.getEndDate()); day = day.plusDays(1)) {
                if (employee.isEligibleForPlanning(day)) {
                    eligibleAnyDay = true;
                    break;
                }
            }
            boolean hasContract = tenantContracts.stream().anyMatch(contract ->
                    contract.getEmployee() != null
                            && Objects.equals(contract.getEmployee().getId(), employee.getId())
                            && Boolean.TRUE.equals(contract.getActive())
                            && contract.getStartDate() != null && !contract.getStartDate().isAfter(schedule.getEndDate())
                            && (contract.getEndDate() == null || !contract.getEndDate().isBefore(schedule.getStartDate())));
            if (eligibleAnyDay && !hasContract) {
                result.add(finding(tenant, schedule, "NO_ACTIVE_CONTRACT", ScheduleFindingSeverity.WARNING,
                        "An otherwise eligible employee has no active contract in the schedule period and will be excluded.",
                        "Employee", employee.getId()));
            }
        }
        for (LeaveRequest leave : tenantLeaves) {
            if (leave.getStatus() == LeaveRequestStatus.APPROVED
                    && (leave.getStartDate() == null || leave.getEndDate() == null
                    || leave.getEndDate().isBefore(leave.getStartDate()))) {
                result.add(finding(tenant, schedule, "APPROVED_LEAVE_INVALID",
                        ScheduleFindingSeverity.BLOCKING,
                        "An approved leave has an invalid date range and cannot be applied safely.",
                        "LeaveRequest", leave.getId()));
            }
        }
        PlanningRequestBuilder.BuildResult built = requestBuilder.build(schedule, siteEmployees, activeRequirements,
                tenantAvailabilities, tenantBlocks, tenantLeaves, tenantContracts, tenantCalendar,
                tenantPreferences, existingAssignments);
        if (built.request().tasks().isEmpty()) {
            result.add(finding(tenant, schedule, "NO_GENERATABLE_TASKS", ScheduleFindingSeverity.BLOCKING,
                    "No coverage tasks remain after applying the period, day type and site closures.",
                    "Schedule", schedule.getId()));
        }
        addCapacityFinding(tenant, schedule, built.request().tasks(), result);
        for (String warning : built.warnings()) {
            String[] parts = warning.split(":", 2);
            boolean noQualifiedEmployee = "NO_QUALIFIED_EMPLOYEE".equals(parts[0]);
            result.add(finding(tenant, schedule, parts[0], planningFindingSeverity(parts[0]),
                    noQualifiedEmployee
                            ? "No eligible, contracted employee has the required skills for coverage requirement "
                            + parts[1] + "."
                            : warningMessage(parts[0]),
                    noQualifiedEmployee ? "CoverageRequirement" : "PlanningInput",
                    parts.length > 1 ? parts[1] : null));
        }
        if (validateWithCore && result.stream().noneMatch(value ->
                value.getSeverity() == ScheduleFindingSeverity.BLOCKING)) {
            try {
                ResponseEntity<ValidationReportDto> validationResponse =
                        planJobs.validate(built.request(), built.request().solverOptions().engine());
                ValidationReportDto report = validationResponse == null ? null : validationResponse.getBody();
                if (report == null) {
                    result.add(finding(tenant, schedule, "CORE_VALIDATION_EMPTY",
                            ScheduleFindingSeverity.BLOCKING, "Plan Core returned no validation report.",
                            "PlanCore", null));
                } else {
                    report.getErrors().forEach(issue -> result.add(finding(tenant, schedule,
                            "CORE_" + issue.getCode(), ScheduleFindingSeverity.BLOCKING,
                            safeCoreMessage(issue), "PlanRequest", issue.getPath())));
                    report.getWarnings().forEach(issue -> result.add(finding(tenant, schedule,
                            "CORE_" + issue.getCode(), ScheduleFindingSeverity.WARNING,
                            safeCoreMessage(issue), "PlanRequest", issue.getPath())));
                    if (!report.isValid() && report.getErrors().isEmpty()) {
                        result.add(finding(tenant, schedule, "CORE_REQUEST_INVALID",
                                ScheduleFindingSeverity.BLOCKING, "Plan Core does not accept this request.",
                                "PlanRequest", null));
                    }
                }
            } catch (RuntimeException exception) {
                log.warn("Plan Core preflight validation unavailable for schedule {}", schedule.getId());
                result.add(finding(tenant, schedule, "CORE_VALIDATION_UNAVAILABLE",
                        ScheduleFindingSeverity.BLOCKING,
                        "Plan Core validation is unavailable; generation was not submitted.",
                        "PlanCore", null));
            }
        }
        List<ScheduleFinding> saved = findings.saveAll(result);
        return saved;
    }

    private void addCapacityFinding(String tenant, Schedule schedule, List<Task> tasks,
                                    List<ScheduleFinding> result) {
        List<Task> required = tasks.stream().filter(Task::requiredTask)
                .filter(task -> task.release() != null && task.duration() != null).toList();
        TreeSet<java.time.Instant> points = new TreeSet<>();
        for (Task task : required) {
            points.add(task.release());
            points.add(task.release().plusSeconds(task.duration() * 60L));
        }
        List<java.time.Instant> ordered = new ArrayList<>(points);
        for (int i = 0; i + 1 < ordered.size(); i++) {
            java.time.Instant from = ordered.get(i);
            java.time.Instant to = ordered.get(i + 1);
            List<Task> simultaneous = required.stream().filter(task -> task.release().isBefore(to)
                    && task.release().plusSeconds(task.duration() * 60L).isAfter(from)).toList();
            if (simultaneous.size() < 2) {
                continue;
            }
            Set<String> candidateResources = new HashSet<>();
            simultaneous.forEach(task -> candidateResources.addAll(
                    task.effectiveRequirements().get(0).selector().resourceIds()));
            if (candidateResources.size() < simultaneous.size()) {
                result.add(finding(tenant, schedule, "CAPACITY_TOTAL_INSUFFICIENT",
                        ScheduleFindingSeverity.BLOCKING,
                        "Overlapping required shifts need more distinct eligible employees than are available.",
                        "Schedule", schedule.getId()));
                return;
            }
        }
    }

    private PlanningRequestBuilder.BuildResult buildRequest(String tenant, Schedule schedule) {
        List<Employee> tenantEmployees = employees.findByTenantIgnoreCase(tenant);
        List<CoverageRequirement> requirements = coverageRequirements.findByTenantIgnoreCase(tenant);
        return requestBuilder.build(schedule, tenantEmployees, requirements,
                availabilities.findByTenantIgnoreCase(tenant), availabilityBlocks.findByTenantIgnoreCase(tenant),
                leaveRequests.findByTenantIgnoreCase(tenant), contracts.findByTenantIgnoreCase(tenant),
                calendarEntries.findByTenantIgnoreCase(tenant), preferences.findByTenantIgnoreCase(tenant),
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()));
    }

    private String safeCoreMessage(ValidationReportDto.Issue issue) {
        if (issue.getMessage() != null && !issue.getMessage().isBlank()) {
            return issue.getMessage();
        }
        return "Plan Core validation reported " + issue.getCode() + ".";
    }

    private String warningMessage(String code) {
        return switch (code) {
            case "SHIFT_PAUSE_NOT_MODELED" ->
                    "Plan Core has no break interval in this request model; shift coverage uses the full elapsed shift.";
            case "PREFERENCE_AVOID_UNSUPPORTED" ->
                    "Avoid preferences cannot be encoded as soft penalties by the current Plan Core request contract.";
            case "SHIFT_TIME_NOT_REPRESENTABLE" ->
                    "A shift could not be represented on the minute-based planning time grid.";
            case "UNSUPPORTED_WORKFORCE_RULE" ->
                    "This hard Workforce rule has no verified mapping to the current Plan Core constraint catalogue.";
            case "CONTRACT_MINIMUM_NOT_MODELED" ->
                    "Contract minimum hours are not represented by the current Workforce-to-Core request mapping.";
            case "CONTRACT_MAX_PERIOD_VARIATION_UNSUPPORTED" ->
                    "Different maximum-hours values across active contracts cannot be represented safely in one request.";
            case "CONTRACT_LIMIT_PERIOD_UNSUPPORTED" ->
                    "Contract hour limits change inside the schedule period and cannot be enforced safely by Plan Core.";
            case "CONTRACT_MAX_NOT_REPRESENTABLE" ->
                    "A contract maximum cannot be represented exactly using Plan Core's minute-based load units.";
            default -> "Planning input " + code + " requires review.";
        };
    }

    private ScheduleFindingSeverity planningFindingSeverity(String code) {
        if (code.equals("NO_QUALIFIED_EMPLOYEE") || code.equals("UNSUPPORTED_WORKFORCE_RULE")
                || code.startsWith("CONTRACT_MINIMUM")
                || code.startsWith("CONTRACT_MAX_") || code.startsWith("CONTRACT_LIMIT_")) {
            return ScheduleFindingSeverity.BLOCKING;
        }
        return ScheduleFindingSeverity.WARNING;
    }

    private ScheduleFinding finding(String tenant, Schedule schedule, String code,
                                    ScheduleFindingSeverity severity, String message,
                                    String objectType, Object objectId) {
        return ScheduleFinding.builder().tenant(tenant).schedule(schedule).code(trim(code, 60))
                .severity(severity).message(trim(message, 1000)).objectType(trim(objectType, 50))
                .objectId(objectId == null ? null : trim(String.valueOf(objectId), 80)).build();
    }

    private Schedule requireSchedule(String tenant, Long id) {
        return schedules.findByTenantIgnoreCaseAndId(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
    }

    private void ensureDraft(Schedule schedule) {
        if (schedule.getStatus() != ScheduleStatus.DRAFT) {
            throw new BadRequestException("Only a DRAFT schedule can be changed or generated.");
        }
    }

    private ScheduleDto toDto(Schedule schedule, String tenant) {
        return toDto(schedule, tenant, findings.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()));
    }

    private ScheduleDto toDto(Schedule schedule, String tenant, List<ScheduleFinding> scheduleFindings) {
        List<ScheduleAssignmentDto> assignmentDtos =
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()).stream()
                        .sorted(Comparator.comparing(ScheduleAssignment::getWorkDate)
                                .thenComparing(ScheduleAssignment::getStartAt)
                                .thenComparing(value -> value.getEmployee().getId()))
                        .map(value -> new ScheduleAssignmentDto(value.getId(), value.getEmployee().getId(),
                                value.getEmployee().getCode(), value.getEmployee().getFirstName(),
                                value.getEmployee().getLastName(), value.getPosition().getId(),
                                value.getPosition().getName(), value.getShiftTemplate().getId(),
                                value.getShiftTemplate().getName(), value.getWorkDate(), value.getStartAt(),
                                value.getEndAt(), Math.max(0, Math.toIntExact(ChronoUnit.MINUTES.between(
                                        value.getStartAt(), value.getEndAt()))
                                        - Objects.requireNonNullElse(value.getShiftTemplate().getPauseMinutes(), 0)),
                                Boolean.TRUE.equals(value.getLocked()),
                                value.getOrigin() == null ? ScheduleAssignmentOrigin.SOLVER : value.getOrigin()))
                        .toList();
        List<ScheduleFindingDto> findingDtos = scheduleFindings.stream()
                .map(value -> new ScheduleFindingDto(value.getCode(), value.getSeverity(), value.getMessage(),
                        value.getObjectType(), value.getObjectId())).toList();
        return new ScheduleDto(schedule.getId(), schedule.getCode(), schedule.getSite().getId(),
                schedule.getSite().getName(), schedule.getRuleSet().getId(), schedule.getRuleSet().getName(),
                schedule.getStartDate(), schedule.getEndDate(), schedule.getStatus(), schedule.getEngine(),
                schedule.getMaxTimeSeconds(), schedule.getSeed(), schedule.getPlanJobId(),
                schedule.getPlanJobStatus(), findingDtos, assignmentDtos);
    }

    private String trim(String value, int maxLength) {
        return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    @Override
    public AppNextCode initCodeGenerator() {
        return AppNextCode.builder().tenant(TenantConstants.SUPER_TENANT_NAME)
                .entity(Schedule.class.getSimpleName()).attribute(SchemaColumnConstantName.C_CODE)
                .prefix("SCH").valueLength(6L).codeValue(1L).increment(1).build();
    }
}
