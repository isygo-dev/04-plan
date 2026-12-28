package eu.isygoit.service.impl;

import eu.isygoit.annotation.InjectCodeGen;
import eu.isygoit.annotation.InjectRepository;
import eu.isygoit.com.rest.service.tenancy.CodeAssignableTenantService;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.dto.common.CriteriaFieldDto;
import eu.isygoit.dto.common.PaginatedResponseDto;
import eu.isygoit.dto.data.*;
import eu.isygoit.dto.request.*;
import eu.isygoit.dto.response.CapabilitiesDto;
import eu.isygoit.dto.response.ScenarioComparison;
import eu.isygoit.dto.response.SolveResult;
import eu.isygoit.dto.response.ValidationReportDto;
import eu.isygoit.enums.*;
import eu.isygoit.exception.BadRequestException;
import eu.isygoit.exception.ObjectNotFoundException;
import eu.isygoit.helper.CriteriaHelper;
import eu.isygoit.model.*;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.remote.aps.ApsUnavailableException;
import eu.isygoit.remote.plan.PlanJobFeignService;
import eu.isygoit.repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional
@InjectRepository(value = ScheduleRepository.class)
@InjectCodeGen(value = NextCodeService.class)
public class ScheduleService extends CodeAssignableTenantService<Long, Schedule, ScheduleRepository> {
    private static final Pattern TASK_ID = Pattern.compile("^coverage-(\\d+)-(\\d{4}-\\d{2}-\\d{2})-(\\d+)$");
    private static final Pattern MACHINE_TASK_ID =
            Pattern.compile("^machine-(\\d+)-(\\d{4}-\\d{2}-\\d{2})-(\\d+)$");
    private static final Set<String> PRODUCTION_OUTCOME_FINDING_CODES =
            Set.of("ORDER_LATE", "TARGET_NOT_MET", "OVERPRODUCTION");

    private final ScheduleRepository schedules;
    private final ScheduleAssignmentRepository assignments;
    private final ScheduleFindingRepository findings;
    private final SiteRepository sites;
    private final RuleSetRepository ruleSets;
    private final EmployeeRepository employees;
    private final CoverageRequirementRepository coverageRequirements;
    private final MachineShiftRequirementRepository machineShiftRequirements;
    private final TeamRepository teams;
    private final EmployeeAvailabilityRepository availabilities;
    private final EmployeeAvailabilityBlockRepository availabilityBlocks;
    private final LeaveRequestRepository leaveRequests;
    private final EmployeeContractRepository contracts;
    private final WorkforceCalendarEntryRepository calendarEntries;
    private final EmployeePreferenceRepository preferences;
    private final PlanJobFeignService planJobs;
    private final PlanningRequestBuilder requestBuilder;
    private final ScheduleVerifier verifier = new ScheduleVerifier();
    private final ProductionPreflight productionPreflight = new ProductionPreflight();
    private final int maximumWeeks;
    private eu.isygoit.config.WorkforcePlanningProperties planning = new eu.isygoit.config.WorkforcePlanningProperties();

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setPlanningProperties(eu.isygoit.config.WorkforcePlanningProperties planning) {
        this.planning = planning;
        verifier.setPlanningProperties(planning);
        productionPreflight.setPlanningProperties(planning);
    }

    /** Optional so that the service still works (without production) where the APS client is not wired. */
    private ProductionModelClient productionClient;
    private OptimizationProfileService optimizationProfiles;
    private ScheduleLineRunRepository lineRuns;
    private ScheduleOrderAllocationRepository orderAllocations;
    private ScheduleProductionLineSnapshotRepository scheduleProductionLineSnapshotRepository;
    private ScheduleProductionActualSnapshotRepository scheduleProductionActualSnapshotRepository;
    private ScheduleMaterialReservationRepository scheduleMaterialReservations;
    private MachineUnavailabilityRepository machineUnavailabilities;
    private ProductionEventRepository productionEvents;
    private MachineRepository machines;
    private ShiftTemplateRepository shiftTemplates;
    private SkillRepository skills;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setLineRuns(ScheduleLineRunRepository lineRuns) {
        this.lineRuns = lineRuns;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setOrderAllocations(ScheduleOrderAllocationRepository orderAllocations) {
        this.orderAllocations = orderAllocations;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setScheduleProductionLineSnapshotRepository(ScheduleProductionLineSnapshotRepository scheduleProductionLineSnapshotRepository) {
        this.scheduleProductionLineSnapshotRepository = scheduleProductionLineSnapshotRepository;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setScheduleProductionActualSnapshotRepository(
            ScheduleProductionActualSnapshotRepository scheduleProductionActualSnapshotRepository) {
        this.scheduleProductionActualSnapshotRepository = scheduleProductionActualSnapshotRepository;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setScheduleMaterialReservations(ScheduleMaterialReservationRepository scheduleMaterialReservations) {
        this.scheduleMaterialReservations = scheduleMaterialReservations;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setMachineUnavailabilities(MachineUnavailabilityRepository machineUnavailabilities) {
        this.machineUnavailabilities = machineUnavailabilities;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setProductionEvents(ProductionEventRepository productionEvents) {
        this.productionEvents = productionEvents;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setProductionClient(ProductionModelClient productionClient) {
        this.productionClient = productionClient;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setOptimizationProfiles(OptimizationProfileService optimizationProfiles) {
        this.optimizationProfiles = optimizationProfiles;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setMachineRepository(MachineRepository machines) {
        this.machines = machines;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setShiftTemplateRepository(ShiftTemplateRepository shiftTemplates) {
        this.shiftTemplates = shiftTemplates;
    }

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    void setSkillRepository(SkillRepository skills) {
        this.skills = skills;
    }

    public ScheduleService(ScheduleRepository schedules, ScheduleAssignmentRepository assignments,
                           ScheduleFindingRepository findings, SiteRepository sites, RuleSetRepository ruleSets,
                           EmployeeRepository employees, CoverageRequirementRepository coverageRequirements,
                           MachineShiftRequirementRepository machineShiftRequirements, TeamRepository teams,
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
        this.machineShiftRequirements = machineShiftRequirements;
        this.teams = teams;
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

    /** A new schedule starts with the break settings configured on its rule set (the options can override them). */
    static void applyRuleSetBreakDefaults(Schedule schedule, RuleSet ruleSet) {
        if (ruleSet == null) {
            return;
        }
        if (ruleSet.getBreakLoadMode() != null) {
            schedule.setBreakLoadMode(ruleSet.getBreakLoadMode());
        }
        if (ruleSet.getBreakCoveragePolicy() != null) {
            schedule.setBreakCoveragePolicy(ruleSet.getBreakCoveragePolicy());
        }
        if (ruleSet.getBreakStaggerWindowMinutes() != null) {
            schedule.setBreakStaggerWindowMinutes(ruleSet.getBreakStaggerWindowMinutes());
        }
        if (ruleSet.getBreakMinPresentPercent() != null) {
            schedule.setBreakMinPresentPercent(ruleSet.getBreakMinPresentPercent());
        }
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
        OptimizationProfile optimizationProfile = optimizationProfiles == null ? null
                : request.optimizationProfileId() == null
                ? optimizationProfiles.defaultProfile(tenant)
                : optimizationProfiles.profile(tenant, request.optimizationProfileId());
        if (!schedules.findActiveOverlapping(tenant, site.getId(), start, end).isEmpty()) {
            throw new BadRequestException("An active schedule already overlaps this site and period.");
        }
        Schedule schedule = Schedule.builder().site(site).ruleSet(ruleSet).startDate(start).endDate(end)
                .optimizationProfile(optimizationProfile)
                .status(ScheduleStatus.DRAFT).engine(SolverOptions.ENGINE_CP_SAT)
                .maxTimeSeconds(Boolean.TRUE.equals(request.includeProduction())
                        ? ScheduleSolverSettingsDto.DEFAULT_PRODUCTION_TIME_SECONDS
                        : ScheduleSolverSettingsDto.DEFAULT_TIME_SECONDS)
                .seed(SolverOptions.DEFAULT_SEED)
                .includeProduction(Boolean.TRUE.equals(request.includeProduction()))
                .rollingWindowsEnabled(scheduleDays(start, end) > planning.getMaxHorizonDaysWithoutWindows())
                .build();
        applyRuleSetBreakDefaults(schedule, ruleSet);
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
    public PaginatedResponseDto<ScheduleDto> findAllFilteredByCriteria(
            String tenant, String criteria, int page, int size, Long siteId) {
        org.springframework.data.jpa.domain.Specification<Schedule> specification =
                WorkforceCriteriaSpecification.build(tenant, criteria, Schedule.class)
                        .and((root, query, builder) -> siteId == null ? builder.conjunction()
                                : builder.equal(root.get("site").get("id"), siteId));
        Page<ScheduleDto> result = schedules.findAll(specification,
                        PageRequest.of(page, size, Sort.by(Sort.Order.desc("startDate"), Sort.Order.asc("id"))))
                .map(schedule -> toDto(schedule, tenant));
        return PaginatedResponseDto.<ScheduleDto>builder()
                .content(result.getContent())
                .totalElements(result.getTotalElements())
                .totalPages(result.getTotalPages())
                .pageNumber(result.getNumber())
                .pageSize(result.getSize())
                .build();
    }

    public List<CriteriaFieldDto> getAnnotatedCriteria() {
        return CriteriaHelper.getCriteriaData(Schedule.class);
    }

    @Transactional(readOnly = true)
    public ScheduleDto get(String tenant, Long id) {
        return toDto(requireSchedule(tenant, id), tenant);
    }

    public ScheduleDto updateOptions(String tenant, Long id, ScheduleOptionsDto options) {
        Schedule schedule = requireScheduleForUpdate(tenant, id);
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
        schedule.setAllowUncoveredNeeds(Boolean.TRUE.equals(options.allowUncoveredNeeds()));
        if (options.optimizationProfileId() != null) {
            if (optimizationProfiles == null) {
                throw new IllegalStateException("Optimization-profile service is not configured.");
            }
            schedule.setOptimizationProfile(optimizationProfiles.profile(tenant, options.optimizationProfileId()));
        }
        if (options.breakStaggerWindowMinutes() != null
                && (options.breakStaggerWindowMinutes() < 0 || options.breakStaggerWindowMinutes() > 180)) {
            throw new BadRequestException("The break stagger window must be between 0 and 180 minutes.");
        }
        if (options.breakMinPresentPercent() != null
                && (options.breakMinPresentPercent() < 0 || options.breakMinPresentPercent() > 100)) {
            throw new BadRequestException("The share of operators that stay present must be between 0 and 100 percent.");
        }
        if (options.breakLoadMode() != null) {
            schedule.setBreakLoadMode(options.breakLoadMode());
        }
        if (options.breakCoveragePolicy() != null) {
            schedule.setBreakCoveragePolicy(options.breakCoveragePolicy());
        }
        if (options.breakStaggerWindowMinutes() != null) {
            schedule.setBreakStaggerWindowMinutes(options.breakStaggerWindowMinutes());
        }
        if (options.breakMinPresentPercent() != null) {
            schedule.setBreakMinPresentPercent(options.breakMinPresentPercent());
        }
        boolean rollingWindowsEnabled = options.rollingWindowsEnabled() == null
                ? Boolean.TRUE.equals(schedule.getRollingWindowsEnabled()) : options.rollingWindowsEnabled();
        schedule.setRollingWindowsEnabled(rollingWindowsEnabled
                || scheduleDays(schedule.getStartDate(), schedule.getEndDate()) > planning.getMaxHorizonDaysWithoutWindows());
        return toDto(schedules.save(schedule), tenant);
    }

    @Transactional(readOnly = true)
    public ScheduleSolverSettingsDto solverSettings(String tenant, Long id) {
        Schedule schedule = requireSchedule(tenant, id);
        return new ScheduleSolverSettingsDto(schedule.getSolverNumWorkers(), schedule.getSolverDeterministic(),
                schedule.getSolverProfile(), schedule.getSolverFeasibilityMode(), schedule.getSolverGapTolerance(),
                schedule.getSolverMaxConflicts(), schedule.getSolverLogSearch(),
                schedule.getSolverKeepIncumbentOnStop(), schedule.getSolverExplainInfeasibility(),
                schedule.getSolverExplainSeconds(), schedule.getSolverFallbackToTimefold(),
                schedule.getSolverObjectiveScale(), schedule.getSolverLexicographicMode());
    }

    /** Validates and stores the Plan Core tuning; a null component keeps the stored value. */
    public ScheduleSolverSettingsDto updateSolverSettings(String tenant, Long id,
                                                          ScheduleSolverSettingsDto settings) {
        Schedule schedule = requireScheduleForUpdate(tenant, id);
        ensureDraft(schedule);
        if (settings == null) {
            throw new BadRequestException("Solver settings are required.");
        }
        if (settings.numWorkers() != null) {
            if (settings.numWorkers() < 1 || settings.numWorkers() > ScheduleSolverSettingsDto.MAX_WORKERS) {
                throw new BadRequestException("Workers must be between 1 and "
                        + ScheduleSolverSettingsDto.MAX_WORKERS + ".");
            }
            schedule.setSolverNumWorkers(settings.numWorkers());
        }
        if (settings.deterministic() != null) {
            schedule.setSolverDeterministic(settings.deterministic());
        }
        if (settings.profile() != null) {
            schedule.setSolverProfile(enumName(SolverOptions.SolverProfile.class, settings.profile(), "profile"));
        }
        if (settings.feasibilityMode() != null) {
            schedule.setSolverFeasibilityMode(enumName(SolverOptions.FeasibilityMode.class,
                    settings.feasibilityMode(), "feasibility mode"));
        }
        if (settings.lexicographicMode() != null) {
            schedule.setSolverLexicographicMode(enumName(SolverOptions.LexicographicMode.class,
                    settings.lexicographicMode(), "lexicographic mode"));
        }
        if (settings.gapTolerance() != null) {
            if (!Double.isFinite(settings.gapTolerance()) || settings.gapTolerance() < 0 || settings.gapTolerance() > 1) {
                throw new BadRequestException("The gap tolerance must be between 0 and 1.");
            }
            schedule.setSolverGapTolerance(settings.gapTolerance());
        }
        if (settings.maxConflicts() != null) {
            if (settings.maxConflicts() < 0) {
                throw new BadRequestException("The conflict cap cannot be negative.");
            }
            schedule.setSolverMaxConflicts(settings.maxConflicts());
        }
        if (settings.explainTimeSeconds() != null) {
            if (settings.explainTimeSeconds() < 1 || settings.explainTimeSeconds() > 600) {
                throw new BadRequestException("The explanation time must be between 1 and 600 seconds.");
            }
            schedule.setSolverExplainSeconds(settings.explainTimeSeconds());
        }
        if (settings.objectiveScale() != null) {
            if (settings.objectiveScale() < 1 || settings.objectiveScale() > SolverOptions.MAX_OBJECTIVE_SCALE) {
                throw new BadRequestException("The objective scale must be between 1 and "
                        + SolverOptions.MAX_OBJECTIVE_SCALE + ".");
            }
            schedule.setSolverObjectiveScale(settings.objectiveScale());
        }
        if (settings.logSearch() != null) {
            schedule.setSolverLogSearch(settings.logSearch());
        }
        if (settings.keepIncumbentOnStop() != null) {
            schedule.setSolverKeepIncumbentOnStop(settings.keepIncumbentOnStop());
        }
        if (settings.explainInfeasibility() != null) {
            schedule.setSolverExplainInfeasibility(settings.explainInfeasibility());
        }
        if (settings.fallbackToTimefold() != null) {
            if (settings.fallbackToTimefold() && SolverOptions.ENGINE_TIMEFOLD.equals(schedule.getEngine())) {
                throw new BadRequestException("The Timefold fallback needs the cp_sat or auto engine.");
            }
            schedule.setSolverFallbackToTimefold(settings.fallbackToTimefold());
        }
        schedules.save(schedule);
        return solverSettings(tenant, id);
    }

    private static <E extends Enum<E>> String enumName(Class<E> type, String value, String label) {
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException exception) {
            throw new BadRequestException("Unknown " + label + ": " + value + ".");
        }
    }

    public ScheduleDto preflight(String tenant, Long id) {
        Schedule schedule = requireScheduleForUpdate(tenant, id);
        ensureDraft(schedule);
        List<ScheduleFinding> currentFindings = evaluatePreflight(tenant, schedule, true);
        return toDto(schedule, tenant, currentFindings);
    }

    /** How many attempt numbers are tried when Plan Core reports the client reference as already used. */
    static final int MAX_REFERENCE_ATTEMPTS = 25;

    /**
     * Runs a Plan Core submission with a fresh client reference. The reference is built from the schedule and its
     * attempt counter; a job created in Plan Core before a rolled-back Workforce transaction (or by a scenario) can
     * already own the next number, which Plan Core answers with a 409. The next numbers are then tried, up to
     * {@link #MAX_REFERENCE_ATTEMPTS}. The counter is advanced before every try, so on success it names the
     * attempt that was submitted.
     */
    <T> T withFreshReference(Schedule schedule, java.util.function.Supplier<T> submission) {
        for (int attempt = 1; ; attempt++) {
            schedule.setGenerationAttempt(schedule.getGenerationAttempt() + 1);
            try {
                return submission.get();
            } catch (feign.FeignException.Conflict conflict) {
                if (attempt >= MAX_REFERENCE_ATTEMPTS) {
                    throw conflict;
                }
                log.warn("Plan Core client reference of schedule {} attempt {} is already used; trying the next one",
                        schedule.getId(), schedule.getGenerationAttempt());
            }
        }
    }

    /**
     * Lists the blocking findings by code and count so the refusal says what to fix (the findings themselves are rolled
     * back with the failed request).
     */
    private static String blockingSummary(List<ScheduleFinding> findings) {
        Map<String, List<ScheduleFinding>> byCode = findings.stream()
                .filter(finding -> finding.getSeverity() == ScheduleFindingSeverity.BLOCKING)
                .collect(Collectors.groupingBy(ScheduleFinding::getCode, java.util.TreeMap::new, Collectors.toList()));
        return byCode.entrySet().stream().map(entry -> {
            String message = entry.getValue().get(0).getMessage();
            String shown = message == null ? "" : " - " + (message.length() > 160 ? message.substring(0, 160) + "..." : message);
            return entry.getKey() + " (" + entry.getValue().size() + ")" + shown;
        }).collect(Collectors.joining("; "));
    }

    public ScheduleDto generate(String tenant, Long id) {
        Schedule schedule = requireScheduleForUpdate(tenant, id);
        ensureDraft(schedule);
        List<ScheduleFinding> currentFindings = evaluatePreflight(tenant, schedule, true);
        if (currentFindings.stream().anyMatch(finding ->
                finding.getSeverity() == ScheduleFindingSeverity.BLOCKING)) {
            throw new BadRequestException("Generation is blocked by preflight findings: " + blockingSummary(currentFindings));
        }
        List<RollingPlanningWindow> windows = rollingWindows(schedule);
        if (rollingWindowsEnabled(schedule) && windows.size() > 1) {
            schedule.setRollingWindowIndex(1);
            schedule.setRollingWindowCount(windows.size());
            if (schedule.getImportedJobIds() != null) {
                schedule.getImportedJobIds().clear();
            }
            if (schedule.getScenarioJobIds() != null) {
                schedule.getScenarioJobIds().clear();
            }
            return submitRollingWindow(tenant, schedule, windows.get(0));
        }
        schedule.setRollingWindowIndex(null);
        schedule.setRollingWindowCount(null);
        var response = withFreshReference(schedule,
                () -> planJobs.submit(buildRequest(tenant, schedule).request()));
        if (response == null || response.getBody() == null || response.getBody().getId() == null) {
            throw new IllegalStateException("Plan Core accepted no job identifier.");
        }
        schedule.setPlanJobId(response.getBody().getId());
        if (schedule.getScenarioJobIds() == null) {
            schedule.setScenarioJobIds(new LinkedHashSet<>());
        }
        schedule.getScenarioJobIds().add(schedule.getPlanJobId());
        recordCalculation(schedule, schedule.getPlanJobId(), "GENERATION", strategyName(schedule));
        schedule.setPlanJobStatus(response.getBody().getStatus() == null
                ? "CREATED" : response.getBody().getStatus().name());
        markJobSubmitted(schedule);
        schedule.setStatus(ScheduleStatus.GENERATING);
        return toDto(schedules.save(schedule), tenant);
    }

    /** Starts the calculation counter for the job that was just submitted. */
    private static void markJobSubmitted(Schedule schedule) {
        schedule.setPlanJobSubmittedAt(Instant.now());
        schedule.setPlanJobCompletedAt(null);
    }

    /** Records the end of the calculation once Plan Core reports a terminal state. */
    private static void markJobFinished(Schedule schedule, PlanJobStatusDto status) {
        if (status.submittedAt() != null) {
            schedule.setPlanJobSubmittedAt(status.submittedAt());
        }
        boolean terminal = switch (status.status()) {
            case SUCCEEDED, FAILED, INFEASIBLE, CANCELLED -> true;
            default -> false;
        };
        if (terminal) {
            schedule.setPlanJobCompletedAt(status.completedAt() != null ? status.completedAt()
                    : schedule.getPlanJobCompletedAt() != null ? schedule.getPlanJobCompletedAt() : Instant.now());
        } else {
            schedule.setPlanJobCompletedAt(null);
        }
    }

    public ScheduleDto refreshJob(String tenant, Long id) {
        Schedule schedule = requireScheduleForUpdate(tenant, id);
        if (schedule.getPlanJobId() == null) {
            throw new BadRequestException("This schedule has no Plan Core job.");
        }
        PlanJobStatusDto status = planJobs.getStatus(schedule.getPlanJobId()).getBody();
        if (status == null) {
            throw new IllegalStateException("Plan Core returned no job status.");
        }
        schedule.setPlanJobStatus(status.status().name());
        markJobFinished(schedule, status);
        switch (status.status()) {
            case SUCCEEDED -> {
                if (isRollingGeneration(schedule)) {
                    if (!schedule.getImportedJobIds().contains(schedule.getPlanJobId())) {
                        importResult(tenant, id);
                    }
                    if (schedule.getImportedJobIds().size() < schedule.getRollingWindowCount()) {
                        int nextWindow = schedule.getImportedJobIds().size() + 1;
                        submitRollingWindow(tenant, schedule, rollingWindows(schedule).get(nextWindow - 1));
                    } else {
                        schedule.setRollingWindowIndex(schedule.getRollingWindowCount());
                        schedule.setStatus(ScheduleStatus.GENERATED);
                    }
                } else {
                    schedule.setStatus(ScheduleStatus.GENERATED);
                }
            }
            case FAILED, INFEASIBLE, CANCELLED -> {
                if (isRollingGeneration(schedule)) {
                    clearPartialRollingResults(tenant, schedule);
                    clearRollingProgress(schedule);
                }
                schedule.setStatus(ScheduleStatus.DRAFT);
                clearReoptimizationWindow(schedule);
                if (status.status() != IEnumJobStatusCode.Types.CANCELLED) {
                    explainFailedProduction(tenant, schedule, status.status().name());
                }
            }
            default -> schedule.setStatus(ScheduleStatus.GENERATING);
        }
        return toDto(schedules.save(schedule), tenant);
    }

    public ScheduleDto stop(String tenant, Long id) {
        Schedule schedule = requireScheduleForUpdate(tenant, id);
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
            schedule.setStatus(ScheduleStatus.DRAFT);
        } else if (status.status() == IEnumJobStatusCode.Types.VALIDATING
                || status.status() == IEnumJobStatusCode.Types.NORMALIZING
                || status.status() == IEnumJobStatusCode.Types.SOLVING
                || status.status() == IEnumJobStatusCode.Types.STOPPING) {
            planJobs.stop(schedule.getPlanJobId());
            schedule.setPlanJobStatus(IEnumJobStatusCode.Types.STOPPING.name());
            schedule.setStatus(ScheduleStatus.GENERATING);
        } else {
            throw new BadRequestException("The Plan Core job is no longer running.");
        }
        return toDto(schedules.save(schedule), tenant);
    }

    /**
     * Sends a generated or validated schedule back to DRAFT so it can be regenerated without being recreated: every
     * assignment (locked ones included), finding, imported job, scenario and manual-change audit entry is removed.
     * The generation counter is kept so the next run gets a new Plan Core reference. A published schedule must be
     * reopened for revision first, and a running generation must be stopped first.
     */
    public ScheduleDto resetToDraft(String tenant, Long id) {
        Schedule schedule = requireScheduleForUpdate(tenant, id);
        if (schedule.getStatus() != ScheduleStatus.GENERATED && schedule.getStatus() != ScheduleStatus.VALIDATED) {
            throw new BadRequestException("Only a generated or validated schedule can be sent back to draft.");
        }
        assignments.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        if (lineRuns != null) {
            lineRuns.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        }
        if (orderAllocations != null) {
            orderAllocations.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        }
        if (scheduleProductionLineSnapshotRepository != null) {
            scheduleProductionLineSnapshotRepository.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        }
        if (scheduleProductionActualSnapshotRepository != null) {
            scheduleProductionActualSnapshotRepository.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        }
        findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        schedule.setPlanJobId(null);
        schedule.setPlanJobStatus(null);
        schedule.setPlanJobSubmittedAt(null);
        schedule.setPlanJobCompletedAt(null);
        if (schedule.getImportedJobIds() != null) {
            schedule.getImportedJobIds().clear();
        }
        if (schedule.getScenarioJobIds() != null) {
            schedule.getScenarioJobIds().clear();
        }
        if (schedule.getAssignmentAudit() != null) {
            schedule.getAssignmentAudit().clear();
        }
        clearRollingProgress(schedule);
        schedule.setProductionDataVersion(null);
        schedule.setProductionGeneratedAt(null);
        clearReoptimizationWindow(schedule);
        schedule.setStatus(ScheduleStatus.DRAFT);
        log.info("Workforce schedule {} sent back to draft", id);
        return toDto(schedules.save(schedule), tenant);
    }

    public ScheduleDto cancel(String tenant, Long id) {
        Schedule schedule = requireScheduleForUpdate(tenant, id);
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
        if (isRollingGeneration(schedule)) {
            clearPartialRollingResults(tenant, schedule);
            clearRollingProgress(schedule);
        }
        schedule.setStatus(ScheduleStatus.DRAFT);
        return toDto(schedules.save(schedule), tenant);
    }

    public ScheduleDto importResult(String tenant, Long id) {
        Schedule schedule = schedules.findForUpdate(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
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
        List<MachineShiftRequirement> machineRequirements = machineShiftRequirements.findByTenantIgnoreCase(tenant);
        Map<Long, MachineShiftRequirement> machineRequirementsById = new HashMap<>();
        Map<String, Machine> submittedMachines = new HashMap<>();
        machineRequirements.stream().filter(value -> value.getId() != null && value.getMachine() != null
                        && value.getMachine().getId() != null)
                .forEach(requirement -> {
                    machineRequirementsById.put(requirement.getId(), requirement);
                    submittedMachines.put(PlanningRequestBuilder.machineResourceId(
                            schedule.getId(), requirement.getMachine().getId()), requirement.getMachine());
                });
        List<Team> tenantTeams = teams.findByTenantIgnoreCase(tenant);
        List<ScheduleAssignment> previousAssignments =
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        RollingPlanningWindow rollingWindow = currentRollingImportWindow(schedule);
        List<ScheduleLineRun> previousRuns = rollingWindow == null || lineRuns == null ? List.of()
                : lineRuns.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        Map<String, ScheduleAssignment> previousByTask = previousAssignments.stream()
                .filter(value -> value.getSourceTaskId() != null)
                .collect(Collectors.toMap(ScheduleAssignment::getSourceTaskId, value -> value,
                        (first, ignored) -> first));
        Map<String, ScheduleAssignment> fixedByTask = new HashMap<>();
        previousAssignments.stream()
                .filter(value -> Boolean.TRUE.equals(value.getLocked()) || fixedOutsideReoptimization(schedule, value)
                        || isRollingOverlapAssignment(rollingWindow, value))
                .filter(value -> value.getSourceTaskId() != null)
                .filter(value -> submittedTasks.containsKey(value.getSourceTaskId()))
                .forEach(value -> fixedByTask.put(value.getSourceTaskId(), value));
        List<ScheduleAssignment> toImport = new ArrayList<>();
        Set<String> importedTaskIds = new HashSet<>();
        List<eu.isygoit.dto.response.Assignment> productionAssignments = new ArrayList<>();
        for (var assignment : result.solution().assignments()) {
            if (!importedTaskIds.add(assignment.taskId())) {
                throw importDivergence(schedule, jobId, "Plan Core returned a duplicate task assignment.");
            }
            if (ProductionTaskIds.isProduction(assignment.taskId())) {
                productionAssignments.add(assignment);
                continue;
            }
            Matcher parsedCoverage = TASK_ID.matcher(assignment.taskId());
            Matcher parsedMachine = MACHINE_TASK_ID.matcher(assignment.taskId());
            boolean machineTask = parsedMachine.matches();
            if ((!machineTask && !parsedCoverage.matches()) || assignment.resources() == null) {
                throw importDivergence(schedule, jobId,
                        "Plan Core result contains an unknown Workforce task mapping.");
            }
            Task submittedTask = submittedTasks.get(assignment.taskId());
            Map<String, String> resourceIdsByRole = new HashMap<>();
            Map<String, Integer> resourceAmountsByRole = new HashMap<>();
            boolean duplicateRole = assignment.resources().stream()
                    .anyMatch(resource -> resource.role() == null
                            || resourceIdsByRole.putIfAbsent(resource.role(), resource.resourceId()) != null
                            || resourceAmountsByRole.putIfAbsent(resource.role(), resource.amount()) != null);
            if (submittedTask == null || duplicateRole
                    || assignment.resources().size() != submittedTask.effectiveRequirements().size()) {
                throw importDivergence(schedule, jobId,
                        "Plan Core result does not match the stored eligible-candidate request.");
            }
            for (var requirement : submittedTask.effectiveRequirements()) {
                String selectedResource = resourceIdsByRole.get(requirement.role());
                if (selectedResource == null || !requirement.selector().resourceIds().contains(selectedResource)
                        || !Objects.equals(resourceAmountsByRole.get(requirement.role()), requirement.count())) {
                    throw importDivergence(schedule, jobId,
                            "Plan Core result does not match the stored eligible-candidate request.");
                }
            }
            String employeeResourceId = resourceIdsByRole.get("employee");
            Employee employee = submittedResources.get(employeeResourceId);
            String machineResourceId = resourceIdsByRole.get("machine");
            Machine machine = submittedMachines.get(machineResourceId);
            LocalDate workDate = LocalDate.parse(machineTask ? parsedMachine.group(2) : parsedCoverage.group(2));
            ScheduleAssignment locked = fixedByTask.get(assignment.taskId());
            if (employee == null) {
                throw importDivergence(schedule, jobId, "Plan Core result contains an unknown Workforce resource.");
            }
            Long employeeId = employee.getId();
            Team team = null;
            MachineShiftRequirement machineRequirement = null;
            if (machineTask) {
                machineRequirement = machineRequirementsById.get(Long.valueOf(parsedMachine.group(1)));
                String selectedTeamResourceId = resourceIdsByRole.get("team");
                team = tenantTeams.stream().filter(value -> value.getId() != null
                                && Objects.equals(PlanningRequestBuilder.teamResourceId(
                                schedule.getId(), value.getId(), workDate), selectedTeamResourceId))
                        .findFirst().orElse(null);
                if (machineRequirement == null || machine == null || team == null
                        || !Boolean.TRUE.equals(machineRequirement.getActive())
                        || machineRequirement.getMachine() == null
                        || !Objects.equals(machineRequirement.getMachine().getId(), machine.getId())
                        || !isMachineRequirementForSchedule(machineRequirement, schedule, workDate)) {
                    throw importDivergence(schedule, jobId,
                            "Plan Core result references an invalid machine requirement, machine, or team.");
                }
            }
            if (locked != null) {
                if (!Objects.equals(locked.getEmployee().getId(), employeeId)
                        || !Objects.equals(locked.getStartAt(), assignment.start())
                        || !Objects.equals(locked.getEndAt(), assignment.end())
                        || (machineTask && (locked.getMachine() == null || locked.getTeam() == null
                        || !Objects.equals(locked.getMachine().getId(), machine.getId())
                        || !Objects.equals(locked.getTeam().getId(), team.getId())))) {
                    throw importDivergence(schedule, jobId,
                            "Plan Core result diverged from a locked Workforce assignment.");
                }
                continue;
            }
            if (!employee.isEligibleForPlanning(workDate) || employee.getSite() == null
                    || !Objects.equals(employee.getSite().getId(), schedule.getSite().getId())) {
                throw importDivergence(schedule, jobId, "Plan Core assigned an ineligible employee.");
            }
            if (!hasActiveContract(employee, workDate, contracts.findByTenantIgnoreCase(tenant))) {
                throw importDivergence(schedule, jobId,
                        "Plan Core assigned an employee without an active contract.");
            }
            if (machineTask) {
                if (!teamHasEmployeeForShift(team, employee, assignment.start(), assignment.end(), schedule)) {
                    throw importDivergence(schedule, jobId,
                            "Plan Core assigned an employee outside the selected team's membership period.");
                }
                toImport.add(ScheduleAssignment.builder().tenant(tenant).schedule(schedule).employee(employee)
                        .machine(machine).team(team).shiftTemplate(machineRequirement.getShiftTemplate())
                        .workDate(workDate).startAt(assignment.start()).endAt(assignment.end())
                        .sourceJobId(jobId).sourceTaskId(assignment.taskId()).locked(false).build());
                continue;
            }
            CoverageRequirement requirement = requirementsById.get(Long.valueOf(parsedCoverage.group(1)));
            if (requirement == null || requirement.getSite() == null
                    || !Objects.equals(requirement.getSite().getId(), schedule.getSite().getId())) {
                throw importDivergence(schedule, jobId,
                        "Plan Core result references coverage requirement " + parsedCoverage.group(1)
                                + " which no longer exists on this site (task " + assignment.taskId()
                                + "). The job was generated from different data: regenerate the schedule.");
            }
            toImport.add(ScheduleAssignment.builder().tenant(tenant).schedule(schedule).employee(employee)
                    .position(requirement.getPosition()).shiftTemplate(requirement.getShiftTemplate())
                    .workDate(workDate).startAt(assignment.start()).endAt(assignment.end())
                    .sourceJobId(jobId).sourceTaskId(assignment.taskId()).locked(false).build());
        }
        ProductionModelDto productionModel = null;
        if (Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            if (lineRuns == null || orderAllocations == null || scheduleProductionLineSnapshotRepository == null) {
                throw importDivergence(schedule, jobId,
                        "Production run, line snapshot and order allocation persistence is not configured.");
            }
            productionModel = requireProductionSnapshot(schedule);
            if (schedule.getProductionDataVersion() == null || productionModel.getDataVersion() == null
                    || !Objects.equals(schedule.getProductionDataVersion(), productionModel.getDataVersion())) {
                throw importDivergence(schedule, jobId,
                        "The APS production data changed after this schedule was generated.");
            }
        } else if (!productionAssignments.isEmpty()) {
            throw importDivergence(schedule, jobId,
                    "Plan Core returned production tasks for a schedule that excludes production.");
        }
        List<ScheduleLineRun> importedRuns = new ArrayList<>();
        List<ScheduleOrderAllocation> importedAllocations = new ArrayList<>();
        List<ScheduleProductionLineSnapshot> importedLineSnapshots = new ArrayList<>();
        List<ScheduleProductionActualSnapshot> importedActualSnapshots = new ArrayList<>();
        if (!productionAssignments.isEmpty()) {
            Map<Long, ShiftTemplate> shiftsById = new HashMap<>();
            machineRequirements.stream().filter(value -> value.getShiftTemplate() != null
                            && value.getShiftTemplate().getId() != null)
                    .forEach(value -> shiftsById.putIfAbsent(value.getShiftTemplate().getId(),
                            value.getShiftTemplate()));
            ProductionResultImporter.Imported production;
            try {
                production = ProductionResultImporter.importAll(tenant, schedule, jobId, productionAssignments,
                        submittedTasks, submittedResources, submittedMachines, tenantTeams, shiftsById,
                        fixedByTask.keySet(), productionModel);
            } catch (IllegalArgumentException exception) {
                throw importDivergence(schedule, jobId, exception.getMessage());
            }
            importedRuns.addAll(production.runs());
            List<EmployeeContract> tenantContracts = contracts.findByTenantIgnoreCase(tenant);
            for (ProductionResultImporter.OperatorDraft draft : production.operators()) {
                ScheduleAssignment fixed = fixedByTask.get(draft.taskId());
                if (fixed != null) {
                    if (!Objects.equals(fixed.getEmployee().getId(), draft.employee().getId())
                            || !Objects.equals(fixed.getStartAt(), draft.start())
                            || !Objects.equals(fixed.getEndAt(), draft.end())
                            || fixed.getMachine() == null || fixed.getTeam() == null
                            || !Objects.equals(fixed.getMachine().getId(), draft.machine().getId())
                            || !Objects.equals(fixed.getTeam().getId(), draft.team().getId())
                            || fixed.getShiftTemplate() == null
                            || !Objects.equals(fixed.getShiftTemplate().getId(), draft.shift().getId())) {
                        throw importDivergence(schedule, jobId,
                                "Plan Core result diverged from a locked Workforce assignment.");
                    }
                    continue;
                }
                Employee operator = draft.employee();
                if (!operator.isEligibleForPlanning(draft.workDate()) || operator.getSite() == null
                        || !Objects.equals(operator.getSite().getId(), schedule.getSite().getId())
                        || !hasActiveContract(operator, draft.workDate(), tenantContracts)
                        || !teamHasEmployeeForShift(draft.team(), operator, draft.start(), draft.end(), schedule)) {
                    throw importDivergence(schedule, jobId,
                            "Plan Core assigned an ineligible production operator.");
                }
                toImport.add(ScheduleAssignment.builder().tenant(tenant).schedule(schedule).employee(operator)
                        .machine(draft.machine()).team(draft.team()).shiftTemplate(draft.shift())
                        .workDate(draft.workDate()).startAt(draft.start()).endAt(draft.end())
                        .sourceJobId(jobId).sourceTaskId(draft.taskId()).locked(false).build());
            }
            for (ProductionResultImporter.SupervisorDraft draft : production.supervisors()) {
                ScheduleAssignment fixed = fixedByTask.get(draft.taskId());
                if (fixed != null) {
                    if (!Objects.equals(fixed.getEmployee().getId(), draft.employee().getId())
                            || !Objects.equals(fixed.getStartAt(), draft.start())
                            || !Objects.equals(fixed.getEndAt(), draft.end())
                            || fixed.getShiftTemplate() == null
                            || !Objects.equals(fixed.getShiftTemplate().getId(), draft.shift().getId())) {
                        throw importDivergence(schedule, jobId,
                                "Plan Core result diverged from a locked Workforce assignment.");
                    }
                    continue;
                }
                Employee supervisor = draft.employee();
                if (!supervisor.isEligibleForPlanning(draft.workDate()) || supervisor.getSite() == null
                        || !Objects.equals(supervisor.getSite().getId(), schedule.getSite().getId())
                        || !hasActiveContract(supervisor, draft.workDate(), tenantContracts)) {
                    throw importDivergence(schedule, jobId,
                            "Plan Core assigned an ineligible production supervisor.");
                }
                toImport.add(ScheduleAssignment.builder().tenant(tenant).schedule(schedule).employee(supervisor)
                        .shiftTemplate(draft.shift()).workDate(draft.workDate()).startAt(draft.start())
                        .endAt(draft.end()).sourceJobId(jobId).sourceTaskId(draft.taskId()).locked(false).build());
            }
        }
        if (rollingWindow != null && productionModel != null) {
            importedRuns = mergeRollingRuns(schedule, jobId, rollingWindow, previousRuns, importedRuns);
        }
        if (productionModel != null) {
            try {
                importedLineSnapshots.addAll(snapshotProductionLines(tenant, schedule, productionModel));
                importedActualSnapshots.addAll(snapshotProductionActuals(tenant, schedule, productionModel));
                importedAllocations.addAll(ProductionOrderAllocator.allocate(
                        tenant, schedule, productionModel, importedRuns, planning.getRunPrize()));
            } catch (IllegalArgumentException exception) {
                throw importDivergence(schedule, jobId, exception.getMessage());
            }
        }
        ProductionOutcomeCalculator.Outcome productionOutcome = null;
        if (productionModel != null) {
            try {
                productionOutcome = ProductionOutcomeCalculator.calculate(
                        schedule, importedLineSnapshots, importedRuns, importedAllocations, importedActualSnapshots);
            } catch (IllegalStateException exception) {
                throw importDivergence(schedule, jobId, exception.getMessage());
            }
        }
        if (fixedByTask.keySet().stream().anyMatch(taskId -> !importedTaskIds.contains(taskId))) {
            throw importDivergence(schedule, jobId, "Plan Core omitted a locked or out-of-window assignment.");
        }
        List<ScheduleAssignment> assignmentsToVerify = rollingWindow == null
                ? new ArrayList<>(fixedByTask.values()) : new ArrayList<>(previousAssignments);
        assignmentsToVerify.addAll(toImport);
        Schedule verificationSchedule = schedule;
        if (rollingWindow != null) {
            verificationSchedule = new Schedule();
            BeanUtils.copyProperties(schedule, verificationSchedule);
            verificationSchedule.setEndDate(rollingWindow.end());
        }
        List<ScheduleVerifier.Violation> violations = withoutBreakGaps(blockingViolations(schedule,
                verifyAssignments(tenant, verificationSchedule, assignmentsToVerify, importedRuns)));
        if (!violations.isEmpty()) {
            log.error("Independent Workforce verification rejected schedule {} and job {} with violations {}",
                    schedule.getId(), jobId, violations.stream().map(ScheduleVerifier.Violation::code).distinct().toList());
            // the messages name the dependency, line or employee at fault
            violations.stream().limit(20).forEach(violation -> log.error("Schedule {}: {} {} {} - {}",
                    schedule.getId(), violation.code(), violation.objectType(), violation.objectId(),
                    violation.message()));
            // every broken rule, then a few examples: the screen explains each rule to the user
            throw importDivergence(schedule, jobId,
                    "Independent Workforce verification rejected the Plan Core result: "
                            + violations.stream().map(ScheduleVerifier.Violation::code).distinct()
                            .collect(java.util.stream.Collectors.joining(", ")) + "."
                            + violations.stream().limit(10)
                            .map(violation -> "\n- " + violation.code() + ": " + violation.message())
                            .collect(java.util.stream.Collectors.joining()));
        }
        replaceEmployeeReplacementFindings(tenant, schedule, previousByTask, toImport,
                eventsForSchedule(tenant, schedule));
        deleteReplaceableAssignments(tenant, schedule, rollingWindow);
        if (lineRuns != null && (Boolean.TRUE.equals(schedule.getIncludeProduction()) || !importedRuns.isEmpty())) {
            lineRuns.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
            lineRuns.flush();
            lineRuns.saveAll(importedRuns);
        }
        if (orderAllocations != null && Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            orderAllocations.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
            orderAllocations.flush();
            orderAllocations.saveAll(importedAllocations);
        }
        if (scheduleProductionLineSnapshotRepository != null && Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            scheduleProductionLineSnapshotRepository.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
            scheduleProductionLineSnapshotRepository.flush();
            scheduleProductionLineSnapshotRepository.saveAll(importedLineSnapshots);
        }
        if (scheduleProductionActualSnapshotRepository != null && Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            scheduleProductionActualSnapshotRepository.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
            scheduleProductionActualSnapshotRepository.flush();
            scheduleProductionActualSnapshotRepository.saveAll(importedActualSnapshots);
        }
        if (productionOutcome != null) {
            replaceProductionOutcomeFindings(tenant, schedule, productionOutcome.findings());
        }
        if (productionModel != null && Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            replaceProductionDiagnosticFindings(tenant, schedule, ProductionResultDiagnostics.analyze(
                    schedule, productionModel, submittedTasks.values(), importedRuns, result));
            findings.saveAll(ProductionResultDiagnostics.shortages(schedule, productionModel, machineRequirements,
                            submittedResources.values()).stream()
                    .map(value -> finding(tenant, schedule, value.code(), value.severity(), value.message(),
                            value.objectType(), value.objectId()))
                    .toList());
        }
        if (schedule.getBreakCoveragePolicy() == BreakCoveragePolicy.STAGGER) {
            staggerBreaks(schedule, assignmentsToVerify);
        }
        assignments.saveAll(toImport);
        schedule.getImportedJobIds().add(jobId);
        if (schedule.getCalculations() != null) {
            schedule.getCalculations().stream().filter(value -> jobId.equals(value.getJobId()))
                    .forEach(value -> value.setImportedAt(Instant.now()));
        }
        if (rollingWindow != null && rollingWindow.number() == rollingWindow.total()
                && schedule.getScenarioJobIds() != null) {
            schedule.getScenarioJobIds().add(jobId);
        }
        clearReoptimizationWindow(schedule);
        schedule.setStatus(ScheduleStatus.GENERATED);
        schedule.setPlanJobStatus(status.status().name());
        markJobFinished(schedule, status);
        schedules.save(schedule);
        return toDto(schedule, tenant);
    }

    private void replaceEmployeeReplacementFindings(String tenant, Schedule schedule,
                                                     Map<String, ScheduleAssignment> previousByTask,
                                                     List<ScheduleAssignment> imported,
                                                     List<ProductionEvent> events) {
        List<ScheduleFinding> previousFindings = findings.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId())
                .stream().filter(value -> "EMPLOYEE_REPLACED".equals(value.getCode())).toList();
        if (!previousFindings.isEmpty()) {
            findings.deleteAll(previousFindings);
            findings.flush();
        }
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        List<ScheduleFinding> replacements = new ArrayList<>();
        for (ScheduleAssignment assignment : imported) {
            ScheduleAssignment previous = previousByTask.get(assignment.getSourceTaskId());
            if (previous == null || previous.getEmployee() == null || assignment.getEmployee() == null
                    || Objects.equals(previous.getEmployee().getId(), assignment.getEmployee().getId())
                    || previous.getStartAt() == null || previous.getEndAt() == null) {
                continue;
            }
            boolean absent = events.stream()
                    .filter(event -> event.getStatus() == ProductionEventStatus.APPLIED
                            && event.getType() == ProductionEventType.EMPLOYEE_ABSENCE
                            && Objects.equals(event.getEmployeeId(), previous.getEmployee().getId())
                            && event.getStartsAt() != null && event.getEndsAt() != null)
                    .anyMatch(event -> event.getStartsAt().isBefore(
                                    LocalDateTime.ofInstant(previous.getEndAt(), zone))
                            && event.getEndsAt().isAfter(LocalDateTime.ofInstant(previous.getStartAt(), zone)));
            if (!absent) {
                continue;
            }
            String absentEmployee = employeeLabel(previous.getEmployee());
            String replacement = employeeLabel(assignment.getEmployee());
            String shift = assignment.getShiftTemplate() == null
                    ? "" : " (" + assignment.getShiftTemplate().getName() + ")";
            replacements.add(ScheduleFinding.builder()
                    .tenant(tenant)
                    .schedule(schedule)
                    .code("EMPLOYEE_REPLACED")
                    .severity(ScheduleFindingSeverity.INFO)
                    .message("Employee " + replacement + " replaced absent employee " + absentEmployee
                            + " on " + assignment.getWorkDate() + shift + ".")
                    .objectType("Employee")
                    .objectId(assignment.getEmployee().getId() + ":" + assignment.getWorkDate() + ":"
                            + Objects.toString(assignment.getSourceTaskId(), ""))
                    .build());
        }
        if (!replacements.isEmpty()) {
            findings.saveAll(replacements);
        }
    }

    private String employeeLabel(Employee employee) {
        String name = ((employee.getFirstName() == null ? "" : employee.getFirstName()) + " "
                + (employee.getLastName() == null ? "" : employee.getLastName())).trim();
        return name.isBlank() ? Objects.toString(employee.getCode(), String.valueOf(employee.getId())) : name;
    }

    /**
     * Removes the assignments an import replaces (all unlocked ones, or those inside the reoptimisation window) and
     * sends the deletions to the database at once. Hibernate runs inserts before deletes when it flushes, so without
     * this a new row for the same task and employee would collide with the unique key of the row being replaced.
     */
    void deleteReplaceableAssignments(String tenant, Schedule schedule) {
        deleteReplaceableAssignments(tenant, schedule, null);
    }

    private void deleteReplaceableAssignments(String tenant, Schedule schedule,
                                               RollingPlanningWindow rollingWindow) {
        if (rollingWindow != null) {
            List<ScheduleAssignment> replaceable = assignments.findByTenantIgnoreCaseAndScheduleId(
                    tenant, schedule.getId()).stream()
                    .filter(value -> !Boolean.TRUE.equals(value.getLocked()))
                    .filter(value -> value.getWorkDate() != null
                            && !value.getWorkDate().isBefore(rollingWindow.newWorkStart()))
                    .toList();
            assignments.deleteAll(replaceable);
        } else if (schedule.getReoptimizationStartDate() == null) {
            assignments.deleteByTenantIgnoreCaseAndScheduleIdAndLockedFalse(tenant, schedule.getId());
        } else {
            List<ScheduleAssignment> replaceable = assignments.findByTenantIgnoreCaseAndScheduleId(
                    tenant, schedule.getId()).stream()
                    .filter(value -> !Boolean.TRUE.equals(value.getLocked()))
                    .filter(value -> !fixedOutsideReoptimization(schedule, value))
                    .toList();
            assignments.deleteAll(replaceable);
        }
        assignments.flush();
    }

    /** What the last reoptimization moved, compared with the assignments before it (G9-S3). */
    public ScheduleStabilityReportDto stabilityReport(String tenant, Long id) {
        Schedule schedule = requireSchedule(tenant, id);
        return ReoptimizationStability.report(schedule.getReoptimizationBaseline(),
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, id), this::employeeLabel);
    }

    public ScheduleDto validate(String tenant, Long id) {
        Schedule schedule = requireScheduleForUpdate(tenant, id);
        if (schedule.getStatus() != ScheduleStatus.GENERATED
                && schedule.getStatus() != ScheduleStatus.VALIDATED) {
            throw new BadRequestException("Only a generated schedule can be validated.");
        }
        List<ScheduleAssignment> currentAssignments =
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        List<ScheduleVerifier.Violation> violations;
        if (currentAssignments.isEmpty()) {
            violations = List.of(new ScheduleVerifier.Violation("NO_ASSIGNMENTS", "Schedule",
                    String.valueOf(schedule.getId()), "The schedule has no assignments to validate. Import the completed Plan Core result first (Import button)."));
        } else {
            violations = verifyAssignments(tenant, schedule, currentAssignments);
        }
        List<ScheduleFinding> replacementFindings = findings.findByTenantIgnoreCaseAndScheduleId(
                        tenant, schedule.getId()).stream()
                .filter(value -> "EMPLOYEE_REPLACED".equals(value.getCode())
                        || ProductionResultDiagnostics.CODES.contains(value.getCode())).toList();
        findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        List<ScheduleFinding> validationFindings = new ArrayList<>(violations.stream()
                .map(violation -> finding(tenant, schedule, violation.code(),
                        blockingViolations(schedule, List.of(violation)).isEmpty()
                                ? ScheduleFindingSeverity.WARNING : ScheduleFindingSeverity.BLOCKING, violation.message(),
                        violation.objectType(), violation.objectId()))
                .toList());
        if (Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            ProductionOutcomeCalculator.Outcome productionOutcome = calculateProductionOutcome(tenant, schedule);
            validationFindings.addAll(productionOutcome.findings().stream()
                    .map(value -> finding(tenant, schedule, value.code(), value.severity(), value.message(),
                            value.objectType(), value.objectId()))
                    .toList());
        }
        validationFindings.addAll(replacementFindings);
        List<ScheduleFinding> saved = findings.saveAll(validationFindings);
        schedule.setStatus(saved.stream().noneMatch(value -> value.getSeverity() == ScheduleFindingSeverity.BLOCKING)
                ? ScheduleStatus.VALIDATED : ScheduleStatus.GENERATED);
        schedules.save(schedule);
        return toDto(schedule, tenant, saved);
    }

    public ScheduleDto reoptimize(String tenant, Long id, ScheduleReoptimizationRequest request) {
        return reoptimize(tenant, id, request, true);
    }

    ScheduleDto reoptimizeFromProductionEvent(String tenant, Long id, ScheduleReoptimizationRequest request) {
        return reoptimize(tenant, id, request, false);
    }

    private ScheduleDto reoptimize(String tenant, Long id, ScheduleReoptimizationRequest request,
                                   boolean requireFrozenHorizonConfirmation) {
        Schedule schedule = requireScheduleForUpdate(tenant, id);
        if (schedule.getStatus() != ScheduleStatus.GENERATED
                && schedule.getStatus() != ScheduleStatus.VALIDATED) {
            throw new BadRequestException("Only a generated schedule can be reoptimized.");
        }
        if (request == null || request.startDate() == null || request.endDate() == null
                || request.endDate().isBefore(request.startDate())
                || request.startDate().isBefore(schedule.getStartDate())
                || request.endDate().isAfter(schedule.getEndDate())) {
            throw new BadRequestException("A valid reoptimization window inside the schedule period is required.");
        }
        List<ScheduleAssignment> currentAssignments =
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        java.time.Instant reoptimizationAt = java.time.Instant.now();
        java.time.Instant frozenHorizonEnd = reoptimizationAt.plus(java.time.Duration.ofHours(planning.getFrozenHorizonHours()));
        Set<String> actualShiftKeys = new HashSet<>();
        ProductionModelDto productionModel = null;
        if (Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            productionModel = requireProductionSnapshot(schedule);
            if (productionModel.getActuals() != null) {
                productionModel.getActuals().stream()
                        .filter(actual -> actual.getWorkDate() != null && actual.getShiftTemplateId() != null)
                        .forEach(actual -> actualShiftKeys.add(actualShiftKey(
                                actual.getWorkDate(), actual.getShiftTemplateId())));
            }
        }
        List<ScheduleLineRun> currentRuns = lineRuns == null ? List.of()
                : lineRuns.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        List<ScheduleOrderAllocation> currentOrderAllocations = orderAllocations == null ? List.of()
                : orderAllocations.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        Map<String, ScheduleLineRun> runsByTask = currentRuns.stream()
                .filter(run -> run.getSourceTaskId() != null)
                .collect(Collectors.toMap(ScheduleLineRun::getSourceTaskId, run -> run, (left, right) -> left));
        List<ScheduleProductionLineSnapshot> currentLineSnapshots =
                scheduleProductionLineSnapshotRepository == null ? List.of()
                        : scheduleProductionLineSnapshotRepository.findByTenantIgnoreCaseAndScheduleId(
                        tenant, schedule.getId());
        Map<Long, Long> projectByLine = currentLineSnapshots.stream()
                .filter(line -> line.getLineId() != null && line.getProjectId() != null)
                .collect(Collectors.toMap(ScheduleProductionLineSnapshot::getLineId,
                        ScheduleProductionLineSnapshot::getProjectId, (left, right) -> left));
        currentRuns.stream().filter(run -> run.getLineId() != null && run.getProjectId() != null)
                .forEach(run -> projectByLine.putIfAbsent(run.getLineId(), run.getProjectId()));
        ScheduleOrderAllocation selectedOrder = request.orderId() == null ? null
                : currentOrderAllocations.stream()
                .filter(value -> Objects.equals(value.getOrderId(), request.orderId())).findFirst().orElse(null);
        if (request.orderId() != null && selectedOrder == null) {
            throw new BadRequestException("The selected order does not belong to this schedule.");
        }
        if (selectedOrder != null && (request.lineId() != null
                && !Objects.equals(request.lineId(), selectedOrder.getLineId())
                || request.projectId() != null
                && !Objects.equals(request.projectId(), selectedOrder.getProjectId()))) {
            throw new BadRequestException("The selected order does not match the selected project or line.");
        }
        Set<String> selectedOrderRunTasks = selectedOrder == null ? Set.of()
                : productionRunTasksForOrder(request.orderId(), schedule, productionModel,
                currentRuns, currentOrderAllocations);
        Set<Long> validLineIds = currentRuns.stream().map(ScheduleLineRun::getLineId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        validLineIds.addAll(currentOrderAllocations.stream().map(ScheduleOrderAllocation::getLineId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        validLineIds.addAll(currentLineSnapshots.stream().map(ScheduleProductionLineSnapshot::getLineId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        if (request.lineId() != null && !validLineIds.contains(request.lineId())) {
            throw new BadRequestException("The selected production line does not belong to this schedule.");
        }
        Set<Long> validProjectIds = currentRuns.stream().map(ScheduleLineRun::getProjectId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        validProjectIds.addAll(currentOrderAllocations.stream().map(ScheduleOrderAllocation::getProjectId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        validProjectIds.addAll(currentLineSnapshots.stream().map(ScheduleProductionLineSnapshot::getProjectId)
                .filter(Objects::nonNull).collect(Collectors.toSet()));
        if (request.projectId() != null && !validProjectIds.contains(request.projectId())) {
            throw new BadRequestException("The selected project does not belong to this schedule.");
        }
        Set<Long> validMachineIds = currentAssignments.stream().map(ScheduleAssignment::getMachine)
                .filter(Objects::nonNull).map(Machine::getId).filter(Objects::nonNull).collect(Collectors.toSet());
        if (request.machineId() != null && !validMachineIds.contains(request.machineId())) {
            throw new BadRequestException("The selected machine does not belong to this schedule.");
        }
        PlanningRequestBuilder.ReoptimizationScope reoptimizationScope =
                new PlanningRequestBuilder.ReoptimizationScope(request.startDate(), request.endDate(),
                        request.employeeId(), request.projectId(), request.lineId(), request.machineId(),
                        request.orderId(), currentAssignments.stream().map(ScheduleAssignment::getSourceTaskId)
                        .filter(Objects::nonNull).collect(Collectors.toSet()),
                        currentRuns.stream().map(ScheduleLineRun::getSourceTaskId)
                                .filter(Objects::nonNull).collect(Collectors.toSet()),
                        selectedOrderRunTasks);
        if (requireFrozenHorizonConfirmation && !request.confirmFrozenHorizon()
                && currentAssignments.stream().anyMatch(assignment -> {
                    boolean insideWindow = !assignment.getWorkDate().isBefore(request.startDate())
                            && !assignment.getWorkDate().isAfter(request.endDate());
                    boolean selected = selectedForReoptimization(assignment, request, runsByTask,
                            selectedOrderRunTasks, projectByLine);
                    boolean insideFrozenHorizon = assignment.getStartAt() != null
                            && assignment.getStartAt().isAfter(reoptimizationAt)
                            && !assignment.getStartAt().isAfter(frozenHorizonEnd);
                    boolean shiftHasActuals = assignment.getShiftTemplate() != null
                            && actualShiftKeys.contains(actualShiftKey(assignment.getWorkDate(),
                            assignment.getShiftTemplate().getId()));
                    return insideWindow && selected && insideFrozenHorizon && !shiftHasActuals
                            && !Boolean.TRUE.equals(assignment.getLocked());
                })) {
            throw new BadRequestException("FROZEN_HORIZON_CONFIRMATION_REQUIRED");
        }
        Map<ScheduleAssignment, Boolean> originalLocks = new IdentityHashMap<>();
        Set<ScheduleAssignment> keepLocked = Collections.newSetFromMap(new IdentityHashMap<>());
        Set<Long> outsideSelectionIds = new LinkedHashSet<>();
        Set<Long> mustStayIds = new LinkedHashSet<>();
        boolean submitted = false;
        try {
            currentAssignments.forEach(assignment -> {
                boolean originallyLocked = Boolean.TRUE.equals(assignment.getLocked());
                originalLocks.put(assignment, originallyLocked);
                boolean insideWindow = !assignment.getWorkDate().isBefore(request.startDate())
                        && !assignment.getWorkDate().isAfter(request.endDate());
                boolean selected = selectedForReoptimization(assignment, request, runsByTask,
                        selectedOrderRunTasks, projectByLine);
                boolean shiftStarted = assignment.getStartAt() != null
                        && !assignment.getStartAt().isAfter(reoptimizationAt);
                boolean insideFrozenHorizon = assignment.getStartAt() != null
                        && !assignment.getStartAt().isAfter(frozenHorizonEnd);
                boolean shiftHasActuals = assignment.getShiftTemplate() != null
                        && actualShiftKeys.contains(actualShiftKey(assignment.getWorkDate(),
                        assignment.getShiftTemplate().getId()));
                boolean keepWithinFrozenHorizon = insideFrozenHorizon && !request.confirmFrozenHorizon();
                if (shiftStarted || shiftHasActuals || keepWithinFrozenHorizon) {
                    keepLocked.add(assignment);
                }
                if (!originallyLocked && insideWindow && !selected && assignment.getId() != null) {
                    outsideSelectionIds.add(assignment.getId());
                }
                if (originallyLocked || !insideWindow || !selected || shiftStarted || shiftHasActuals
                        || keepWithinFrozenHorizon) {
                    mustStayIds.add(assignment.getId());
                }
                if (!originallyLocked && (!insideWindow || !selected || shiftStarted || shiftHasActuals
                        || keepWithinFrozenHorizon)) {
                    assignment.setLocked(true);
                }
            });
            PlanningRequestBuilder.BuildResult built = buildRequest(tenant, schedule, reoptimizationScope);
            List<String> blockingWarnings = built.warnings().stream()
                    .filter(value -> planningFindingSeverity(value.split(":", 2)[0], schedule)
                            == ScheduleFindingSeverity.BLOCKING)
                    .toList();
            if (!blockingWarnings.isEmpty()) {
                throw new BadRequestException("Reoptimization is blocked by unsupported planning inputs: "
                        + blockingWarnings);
            }
            ResponseEntity<ValidationReportDto> validation = planJobs.validate(
                    built.request(), built.request().solverOptions().engine());
            ValidationReportDto report = validation == null ? null : validation.getBody();
            if (report == null || !report.isValid()) {
                throw new BadRequestException("Plan Core rejected the reoptimization request.");
            }
            var response = withFreshReference(schedule,
                    () -> planJobs.submit(buildRequest(tenant, schedule, reoptimizationScope).request()));
            if (response == null || response.getBody() == null || response.getBody().getId() == null) {
                throw new IllegalStateException("Plan Core accepted no job identifier.");
            }
            schedule.setPlanJobId(response.getBody().getId());
            if (schedule.getScenarioJobIds() == null) {
                schedule.setScenarioJobIds(new LinkedHashSet<>());
            }
            schedule.getScenarioJobIds().add(schedule.getPlanJobId());
            recordCalculation(schedule, schedule.getPlanJobId(), "REOPTIMIZATION",
                    request.startDate() + " – " + request.endDate());
            schedule.setPlanJobStatus(response.getBody().getStatus() == null
                    ? "CREATED" : response.getBody().getStatus().name());
            markJobSubmitted(schedule);
            schedule.setStatus(ScheduleStatus.GENERATING);
            schedule.setReoptimizationStartDate(request.startDate());
            schedule.setReoptimizationEndDate(request.endDate());
            schedule.setReoptimizationEmployeeId(request.employeeId());
            if (schedule.getReoptimizationFixedAssignmentIds() == null) {
                schedule.setReoptimizationFixedAssignmentIds(new LinkedHashSet<>());
            }
            schedule.getReoptimizationFixedAssignmentIds().clear();
            schedule.getReoptimizationFixedAssignmentIds().addAll(outsideSelectionIds);
            schedule.setReoptimizationBaseline(
                    ReoptimizationStability.encode(currentAssignments, mustStayIds, this::employeeLabel));
            submitted = true;
        } finally {
            for (Map.Entry<ScheduleAssignment, Boolean> entry : originalLocks.entrySet()) {
                entry.getKey().setLocked(Boolean.TRUE.equals(entry.getValue())
                        || submitted && keepLocked.contains(entry.getKey()));
            }
        }
        if (submitted) {
            assignments.saveAll(currentAssignments);
        }
        return toDto(schedules.save(schedule), tenant);
    }

    private boolean selectedForReoptimization(ScheduleAssignment assignment, ScheduleReoptimizationRequest request,
                                              Map<String, ScheduleLineRun> runsByTask,
                                              Set<String> selectedOrderRunTasks, Map<Long, Long> projectByLine) {
        if (request.employeeId() != null
                && !Objects.equals(request.employeeId(), assignment.getEmployee().getId())) {
            return false;
        }
        if (request.machineId() != null && (assignment.getMachine() == null
                || !Objects.equals(request.machineId(), assignment.getMachine().getId()))) {
            return false;
        }
        if (request.projectId() == null && request.lineId() == null && request.orderId() == null) {
            return true;
        }
        String runTaskId = productionRunTaskId(assignment.getSourceTaskId());
        ScheduleLineRun run = runTaskId == null ? null : runsByTask.get(runTaskId);
        Long projectId = run == null ? null : run.getProjectId() == null
                ? projectByLine.get(run.getLineId()) : run.getProjectId();
        if (run == null || request.lineId() != null && !Objects.equals(request.lineId(), run.getLineId())
                || request.projectId() != null && !Objects.equals(request.projectId(), projectId)) {
            return false;
        }
        return request.orderId() == null || selectedOrderRunTasks.contains(run.getSourceTaskId());
    }

    private static String productionRunTaskId(String taskId) {
        if (ProductionTaskIds.isRun(taskId)) {
            return taskId;
        }
        ProductionTaskIds.OperatorTask operator = ProductionTaskIds.operatorTask(taskId);
        if (operator != null) {
            return operator.runId();
        }
        ProductionTaskIds.SupervisorTask supervisor = ProductionTaskIds.supervisorTask(taskId);
        return supervisor == null ? null : supervisor.runId();
    }

    private Set<String> productionRunTasksForOrder(Long orderId, Schedule schedule, ProductionModelDto model,
                                                   List<ScheduleLineRun> runs,
                                                   List<ScheduleOrderAllocation> allocations) {
        if (model == null || model.getOrders() == null) {
            throw new BadRequestException("Order-based reoptimization requires a production schedule.");
        }
        ScheduleOrderAllocation targetAllocation = allocations.stream()
                .filter(value -> Objects.equals(value.getOrderId(), orderId)).findFirst().orElse(null);
        if (targetAllocation == null) {
            return Set.of();
        }
        Map<Long, ScheduleOrderAllocation> allocationByOrder = allocations.stream()
                .collect(Collectors.toMap(ScheduleOrderAllocation::getOrderId, value -> value, (left, right) -> left));
        List<ProductionOrderDto> orderedOrders = model.getOrders().stream()
                .filter(order -> order.getId() != null && order.getLine() != null
                        && Objects.equals(order.getLine().getId(), targetAllocation.getLineId())
                        && order.getQuantity() != null && order.getQuantity() > 0
                        && order.getDueDate() != null && (!order.getDueDate().isAfter(schedule.getEndDate())
                        || model.getLines() != null && model.getLines().stream().anyMatch(line ->
                        Objects.equals(line.getId(), targetAllocation.getLineId())
                                && !ProductionRequestBuilder.hasPeriodicTarget(line))))
                .sorted(Comparator.comparing(ProductionOrderDto::getDueDate)
                        .thenComparing((left, right) -> Integer.compare(
                                planning.getRunPrize().of(right.getPriority()),
                                planning.getRunPrize().of(left.getPriority())))
                        .thenComparing(ProductionOrderDto::getId))
                .toList();
        Set<String> producedRunIds = ProductionRequestBuilder.producedRunIds(model);
        List<ScheduleLineRun> orderedRuns = runs.stream()
                .filter(run -> Objects.equals(run.getLineId(), targetAllocation.getLineId()))
                .filter(run -> !producedRunIds.contains(ProductionTaskIds.runId(run.getLineId(),
                        run.getWorkDate(), run.getShiftTemplate().getId())))
                .sorted(Comparator.comparing(ScheduleLineRun::getWorkDate)
                        .thenComparing(run -> run.getShiftTemplate().getStartTime())
                        .thenComparing(ScheduleLineRun::getSourceTaskId,
                                Comparator.nullsLast(String::compareTo)))
                .toList();
        long unallocatedActual = model.getActuals() == null ? 0 : model.getActuals().stream()
                .filter(actual -> Objects.equals(actual.getLineId(), targetAllocation.getLineId())
                        && actual.getWorkDate() != null
                        && !actual.getWorkDate().isAfter(schedule.getEndDate()))
                .map(ProductionActualDto::getProducedQuantity).filter(Objects::nonNull)
                .reduce(0L, Math::addExact);
        long consumedForecast = 0;
        long targetForecastStart = 0;
        long targetForecastEnd = 0;
        boolean foundTarget = false;
        for (ProductionOrderDto order : orderedOrders) {
            ScheduleOrderAllocation allocation = allocationByOrder.get(order.getId());
            if (allocation == null) {
                continue;
            }
            long actualAllocated = Math.min(unallocatedActual, order.getQuantity());
            unallocatedActual -= actualAllocated;
            long forecastAllocated = Math.max(0,
                    Objects.requireNonNullElse(allocation.getPlannedQuantity(), 0L) - actualAllocated);
            if (Objects.equals(order.getId(), orderId)) {
                targetForecastStart = consumedForecast;
                targetForecastEnd = Math.addExact(consumedForecast, forecastAllocated);
                foundTarget = true;
                break;
            }
            consumedForecast = Math.addExact(consumedForecast, forecastAllocated);
        }
        if (!foundTarget || targetForecastEnd <= targetForecastStart) {
            return Set.of();
        }
        Set<String> selectedRuns = new HashSet<>();
        long runStart = 0;
        for (ScheduleLineRun run : orderedRuns) {
            long runEnd = Math.addExact(runStart, Objects.requireNonNullElse(run.getPlannedQuantity(), 0L));
            if (runEnd > targetForecastStart && runStart < targetForecastEnd
                    && run.getSourceTaskId() != null) {
                selectedRuns.add(run.getSourceTaskId());
            }
            runStart = runEnd;
        }
        return selectedRuns;
    }

    public List<ScheduleAssignmentAuditDto> assignmentAudit(String tenant, Long scheduleId) {
        Schedule schedule = requireSchedule(tenant, scheduleId);
        if (schedule.getAssignmentAudit() == null) {
            return List.of();
        }
        return schedule.getAssignmentAudit().stream()
                .map(entry -> new ScheduleAssignmentAuditDto(entry.getAssignmentId(), entry.getAction(),
                        entry.getBeforeState(), entry.getAfterState(), entry.getChangedAt()))
                .toList();
    }

    public ScheduleMetricsDto metrics(String tenant, Long scheduleId) {
        Schedule schedule = requireSchedule(tenant, scheduleId);
        List<ScheduleAssignment> currentAssignments =
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        List<CoverageRequirement> requirements = coverageRequirements.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .filter(value -> value.getSite() != null
                        && Objects.equals(value.getSite().getId(), schedule.getSite().getId()))
                .toList();
        List<MachineShiftRequirement> machineRequirements = machineShiftRequirements.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> Boolean.TRUE.equals(value.getActive()))
                .filter(value -> value.getMachine() != null && Boolean.TRUE.equals(value.getMachine().getActive())
                        && value.getMachine().getSite() != null
                        && Objects.equals(value.getMachine().getSite().getId(), schedule.getSite().getId()))
                .toList();
        List<WorkforceCalendarEntry> calendar = calendarEntries.findByTenantIgnoreCase(tenant);
        int requiredSlots = 0;
        int filledSlots = 0;
        for (CoverageRequirement requirement : requirements) {
            LocalDate first = later(schedule.getStartDate(),
                    requirement.getStartDate() == null ? schedule.getStartDate() : requirement.getStartDate());
            LocalDate last = earlier(schedule.getEndDate(),
                    requirement.getEndDate() == null ? schedule.getEndDate() : requirement.getEndDate());
            for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
                if (!matchesDay(requirement.getDayType(), day.getDayOfWeek()) || isClosed(day, schedule, calendar)) {
                    continue;
                }
                requiredSlots += requirement.getMinimum();
                LocalDate coverageDate = day;
                long assigned = currentAssignments.stream().filter(value ->
                        value.getWorkDate().equals(coverageDate)
                                && value.getPosition() != null
                                && Objects.equals(value.getPosition().getId(), requirement.getPosition().getId())
                                && value.getShiftTemplate() != null
                                && Objects.equals(value.getShiftTemplate().getId(),
                                requirement.getShiftTemplate().getId())).count();
                filledSlots += (int) Math.min(assigned, requirement.getMinimum());
            }
        }
        int requiredMachineSlots = 0;
        int filledMachineSlots = 0;
        for (MachineShiftRequirement requirement : machineRequirements) {
            if (schedule.getProductionMachineIds() != null
                    && schedule.getProductionMachineIds().contains(requirement.getMachine().getId())) {
                continue; // staffed by the line runs, not by fixed posts (same rule as the verifier)
            }
            LocalDate first = later(schedule.getStartDate(),
                    requirement.getStartDate() == null ? schedule.getStartDate() : requirement.getStartDate());
            LocalDate last = earlier(schedule.getEndDate(),
                    requirement.getEndDate() == null ? schedule.getEndDate() : requirement.getEndDate());
            for (LocalDate day = first; !day.isAfter(last); day = day.plusDays(1)) {
                if (!matchesDay(requirement.getDayType(), day.getDayOfWeek()) || isClosed(day, schedule, calendar)) {
                    continue;
                }
                int operators = requirement.getOperatorCount();
                requiredMachineSlots += operators;
                for (int ordinal = 0; ordinal < operators; ordinal++) {
                    String taskId = PlanningRequestBuilder.machineTaskId(requirement.getId(), day, ordinal);
                    boolean assigned = currentAssignments.stream().anyMatch(value ->
                            Objects.equals(value.getSourceTaskId(), taskId)
                                    && value.getMachine() != null
                                    && Objects.equals(value.getMachine().getId(), requirement.getMachine().getId())
                                    && value.getShiftTemplate() != null
                                    && requirement.getShiftTemplate() != null
                                    && Objects.equals(value.getShiftTemplate().getId(),
                                    requirement.getShiftTemplate().getId()));
                    if (assigned) {
                        filledMachineSlots++;
                    }
                }
            }
        }
        Map<Long, Double> employeeHours = new HashMap<>();
        Map<String, Double> weeklyEmployeeHours = new HashMap<>();
        int paidMinutes = 0;
        int nightShifts = 0;
        int weekendShifts = 0;
        double estimatedCost = 0;
        List<EmployeeContract> tenantContracts = contracts.findByTenantIgnoreCase(tenant);
        for (ScheduleAssignment assignment : currentAssignments) {
            int minutes = Math.max(0, Math.toIntExact(ChronoUnit.MINUTES.between(
                    assignment.getStartAt(), assignment.getEndAt()))
                    - Objects.requireNonNullElse(assignment.getShiftTemplate().getPauseMinutes(), 0));
            paidMinutes += minutes;
            employeeHours.merge(assignment.getEmployee().getId(), minutes / 60.0, Double::sum);
            String weekKey = assignment.getEmployee().getId() + ":"
                    + assignment.getWorkDate().with(java.time.temporal.TemporalAdjusters
                    .previousOrSame(DayOfWeek.MONDAY));
            weeklyEmployeeHours.merge(weekKey, minutes / 60.0, Double::sum);
            if (assignment.getShiftTemplate().getCategory() == ShiftCategory.NIGHT) {
                nightShifts++;
            }
            if (assignment.getWorkDate().getDayOfWeek() == DayOfWeek.SATURDAY
                    || assignment.getWorkDate().getDayOfWeek() == DayOfWeek.SUNDAY) {
                weekendShifts++;
            }
            EmployeeContract contract = tenantContracts.stream().filter(value ->
                    value.getEmployee() != null
                            && Objects.equals(value.getEmployee().getId(), assignment.getEmployee().getId())
                            && Boolean.TRUE.equals(value.getActive())
                            && (value.getStartDate() == null || !assignment.getWorkDate().isBefore(value.getStartDate()))
                            && (value.getEndDate() == null || !assignment.getWorkDate().isAfter(value.getEndDate())))
                    .findFirst().orElse(null);
            if (contract != null && contract.getHourlyRate() != null) {
                estimatedCost += contract.getHourlyRate().doubleValue() * minutes / 60.0;
            }
        }
        double overtimeHours = 0;
        for (Map.Entry<String, Double> week : weeklyEmployeeHours.entrySet()) {
            String[] key = week.getKey().split(":", 2);
            Long employeeId = Long.valueOf(key[0]);
            LocalDate monday = LocalDate.parse(key[1]);
            if (monday.isBefore(schedule.getStartDate())
                    || monday.plusDays(6).isAfter(schedule.getEndDate())) {
                continue;
            }
            EmployeeContract contract = tenantContracts.stream().filter(value ->
                    value.getEmployee() != null && Objects.equals(value.getEmployee().getId(), employeeId)
                            && Boolean.TRUE.equals(value.getActive())
                            && (value.getStartDate() == null || !value.getStartDate().isAfter(monday))
                            && (value.getEndDate() == null || !value.getEndDate().isBefore(monday.plusDays(6))))
                    .findFirst().orElse(null);
            if (contract != null && contract.getMinimumHoursPerWeek() != null) {
                overtimeHours += Math.max(0, week.getValue()
                        - contract.getMinimumHoursPerWeek().doubleValue());
            }
        }
        double mean = employeeHours.values().stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double variance = employeeHours.values().stream().mapToDouble(value -> Math.pow(value - mean, 2))
                .average().orElse(0);
        long blockingFindings = findings.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId).stream()
                .filter(value -> value.getSeverity() == ScheduleFindingSeverity.BLOCKING).count();
        double coverage = requiredSlots == 0 ? 0 : Math.min(100, filledSlots * 100.0 / requiredSlots);
        double machineCoverage = requiredMachineSlots == 0 ? 0
                : Math.min(100, filledMachineSlots * 100.0 / requiredMachineSlots);
        ProductionOutcomeCalculator.Outcome productionOutcome = Boolean.TRUE.equals(schedule.getIncludeProduction())
                ? calculateProductionOutcome(tenant, schedule)
                : new ProductionOutcomeCalculator.Outcome(0, 0, 0, List.of(), List.of(), List.of());
        return new ScheduleMetricsDto(requiredSlots, filledSlots, coverage, currentAssignments.size(),
                employeeHours.size(), paidMinutes / 60.0, overtimeHours, estimatedCost, nightShifts,
                weekendShifts, Math.sqrt(variance), blockingFindings, requiredMachineSlots,
                filledMachineSlots, machineCoverage, productionOutcome.totalPlanned(),
                productionOutcome.totalTarget(), productionOutcome.totalOverproduction(),
                productionOutcome.lines(), productionOutcome.orders());
    }

    @Transactional(readOnly = true)
    public List<ScheduleQualificationAlertDto> qualificationAlerts(String tenant, Long scheduleId) {
        Schedule schedule = requireSchedule(tenant, scheduleId);
        Set<Long> employeeIds = assignments.findByTenantIgnoreCaseAndScheduleId(tenant, scheduleId).stream()
                .map(value -> value.getEmployee().getId()).filter(Objects::nonNull).collect(Collectors.toSet());
        if (employeeIds.isEmpty()) {
            return List.of();
        }
        LocalDate today = LocalDate.now();
        LocalDate expiringSoon = today.plusDays(planning.getQualificationExpiryAlertDays());
        return employees.findByTenantIgnoreCaseAndIdIn(tenant, employeeIds).stream()
                .flatMap(employee -> employee.getQualifications().stream()
                        .filter(value -> value.getQualification() != null && value.getExpiresOn() != null)
                        .filter(value -> value.getExpiresOn().isBefore(today)
                                || !value.getExpiresOn().isAfter(schedule.getEndDate())
                                || !value.getExpiresOn().isAfter(expiringSoon))
                        .map(value -> {
                            LocalDate expiry = value.getExpiresOn();
                            String status = expiry.isBefore(today) ? "EXPIRED"
                                    : expiry.isBefore(schedule.getStartDate()) ? "EXPIRES_BEFORE_SCHEDULE"
                                    : !expiry.isAfter(schedule.getEndDate()) ? "EXPIRES_DURING_SCHEDULE"
                                    : "EXPIRING_SOON";
                            return new ScheduleQualificationAlertDto(employee.getId(), employee.getCode(),
                                    employee.getFirstName() + " " + employee.getLastName(),
                                    value.getQualification().getName(), expiry, status,
                                    ChronoUnit.DAYS.between(today, expiry));
                        }))
                .sorted(Comparator.comparing(ScheduleQualificationAlertDto::expiresOn)
                        .thenComparing(ScheduleQualificationAlertDto::employeeName))
                .toList();
    }

    public ScheduleScenarioDto createScenario(String tenant, Long scheduleId, ScheduleScenarioRequest request) {
        if (request == null || request.name() == null || request.name().isBlank()) {
            throw new BadRequestException("A scenario name is required.");
        }
        Schedule schedule = requireScheduleForUpdate(tenant, scheduleId);
        if (schedule.getStatus() != ScheduleStatus.GENERATED
                && schedule.getStatus() != ScheduleStatus.VALIDATED
                && schedule.getStatus() != ScheduleStatus.PUBLISHED) {
            throw new BadRequestException("A generated schedule is required to create a scenario.");
        }
        Integer timeLimit = request.maxTimeSeconds() == null
                ? schedule.getMaxTimeSeconds() : request.maxTimeSeconds();
        if (timeLimit < 1 || timeLimit > 3600
                || (request.seed() != null && request.seed() != (int) request.seed().longValue())) {
            throw new BadRequestException("Scenario time limit must be between 1 and 3600 seconds.");
        }
        Integer previousTimeLimit = schedule.getMaxTimeSeconds();
        Long previousSeed = schedule.getSeed();
        try {
            schedule.setMaxTimeSeconds(timeLimit);
            if (request.seed() != null) {
                schedule.setSeed(request.seed());
            }
            schedule.setGenerationAttempt(schedule.getGenerationAttempt() + 1);
            PlanningRequestBuilder.BuildResult built = buildRequest(tenant, schedule);
            List<String> blockers = built.warnings().stream()
                    .filter(value -> planningFindingSeverity(value.split(":", 2)[0], schedule)
                            == ScheduleFindingSeverity.BLOCKING)
                    .toList();
            if (!blockers.isEmpty()) {
                throw new BadRequestException("Scenario is blocked by unsupported planning inputs: " + blockers);
            }
            PlanningRequest scenarioRequest = scenarioRequest(built.request(), request, schedule.getId(),
                    java.time.ZoneId.of(schedule.getSite().getTimezone()));
            var scenarioResponse = planJobs.createScenario(new PlanScenarioCreateRequest(
                    request.name().trim(), null, scenarioRequest));
            if (scenarioResponse == null || scenarioResponse.getBody() == null
                    || scenarioResponse.getBody().id() == null) {
                throw new IllegalStateException("Plan Core created no scenario identifier.");
            }
            var jobResponse = planJobs.submitScenario(scenarioResponse.getBody().id(), scenarioRequest);
            if (jobResponse == null || jobResponse.getBody() == null || jobResponse.getBody().getId() == null) {
                throw new IllegalStateException("Plan Core accepted no scenario job identifier.");
            }
            if (schedule.getScenarioJobIds() == null) {
                schedule.setScenarioJobIds(new LinkedHashSet<>());
            }
            schedule.getScenarioJobIds().add(jobResponse.getBody().getId());
            recordCalculation(schedule, jobResponse.getBody().getId(), "SCENARIO", request.name().trim());
            schedules.save(schedule);
            return new ScheduleScenarioDto(scenarioResponse.getBody().id(), request.name().trim(),
                    jobResponse.getBody().getId(), Objects.toString(jobResponse.getBody().getStatus(), "CREATED"));
        } finally {
            schedule.setMaxTimeSeconds(previousTimeLimit);
            schedule.setSeed(previousSeed);
        }
    }

    PlanningRequest scenarioRequest(PlanningRequest base, ScheduleScenarioRequest request) {
        return scenarioRequest(base, request, null, null);
    }

    PlanningRequest scenarioRequest(PlanningRequest base, ScheduleScenarioRequest request, Long scheduleId,
                                    java.time.ZoneId zone) {
        validateScenarioWeight(request.preferencePenaltyWeight(), "preference penalty");
        validateScenarioWeight(request.loadBalanceWeight(), "load-balance");
        validateScenarioWeight(request.planStabilityWeight(), "plan-stability");
        validateScenarioWeight(request.overtimeWeight(), "overtime");
        int relaxationWeight = request.relaxationPenaltyWeight() == null
                ? planning.getScenarioRelaxationPenaltyWeight() : request.relaxationPenaltyWeight();
        if (relaxationWeight < 1 || relaxationWeight > 100_000) {
            throw new BadRequestException("Scenario relaxation penalty must be between 1 and 100000.");
        }
        Set<String> selectedRuleIds = request.relaxedRuleTypes().stream()
                .map(type -> "workforce-" + type.name().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        Set<String> matchedRuleIds = new HashSet<>();
        List<Constraint> constraints = base.constraints().stream().map(constraint -> {
            if (request.overtimeWeight() != null && constraint.id() != null
                    && constraint.id().startsWith("contract-overtime-week-")) {
                return new Constraint(constraint.id(), constraint.type(), constraint.enforcement(),
                        constraint.scope(), constraint.params(), constraint.relaxation(),
                        request.overtimeWeight(), constraint.tier());
            }
            if (!selectedRuleIds.contains(constraint.id())) {
                return constraint;
            }
            matchedRuleIds.add(constraint.id());
            return new Constraint(constraint.id(), constraint.type(), IEnumEnforcement.Types.SOFT,
                    constraint.scope(), constraint.params(), null, relaxationWeight, constraint.tier());
        }).toList();
        if (!matchedRuleIds.containsAll(selectedRuleIds)) {
            Set<String> unsupported = new HashSet<>(selectedRuleIds);
            unsupported.removeAll(matchedRuleIds);
            throw new BadRequestException("These rules cannot be relaxed in this scenario: " + unsupported);
        }

        List<Objective> objectives = new ArrayList<>();
        boolean hasPlanStability = base.objectives().stream()
                .anyMatch(value -> "workforce-plan-stability".equals(value.id()));
        for (Objective objective : base.objectives()) {
            if ("workforce-plan-stability".equals(objective.id())
                    && request.planStabilityWeight() != null) {
                objectives.add(new Objective(objective.id(), objective.type(), request.planStabilityWeight(),
                        objective.tier(), objective.scale(), objective.scope(), objective.params()));
            } else {
                objectives.add(objective);
            }
        }
        if (request.planStabilityWeight() != null && !hasPlanStability
                && request.planStabilityWeight() > 0) {
            throw new BadRequestException("Plan stability can only be weighted when a baseline assignment exists.");
        }
        applyObjectiveWeight(objectives, "workforce-preference-penalty", "minimize_preference_penalty",
                request.preferencePenaltyWeight(), 1, Map.of());
        applyObjectiveWeight(objectives, "workforce-load-balance", "minimize_max_normalized_load",
                request.loadBalanceWeight(), 2, Map.of("metric", "TICKS"));
        PlanningRequest weighted = new PlanningRequest(base.meta(), base.domain(), base.horizon(), base.slots(),
                base.calendars(), base.setupMatrices(), base.resources(), base.tasks(), constraints, objectives,
                base.solverOptions(), base.initialSolution());
        return ScenarioWhatIfApplier.apply(weighted, request.whatIf(), scheduleId, zone, planning);
    }

    private void applyObjectiveWeight(List<Objective> objectives, String id, String type, Integer weight,
                                      int tier, Map<String, Object> params) {
        if (weight == null) {
            return;
        }
        for (int index = 0; index < objectives.size(); index++) {
            Objective existing = objectives.get(index);
            if (id.equals(existing.id())) {
                if (weight > 0) {
                    objectives.set(index, new Objective(id, existing.type(), weight, existing.tier(),
                            existing.scale(), existing.scope(), existing.params()));
                } else {
                    objectives.remove(index);
                }
                return;
            }
        }
        if (weight > 0) {
            objectives.add(new Objective(id, type, weight, tier, null, null, params));
        }
    }

    private void validateScenarioWeight(Integer weight, String label) {
        if (weight != null && (weight < 0 || weight > 100_000)) {
            throw new BadRequestException("Scenario " + label + " weight must be between 0 and 100000.");
        }
    }

    public ScenarioComparison compareScenarios(String tenant, Long scheduleId, Long leftJobId, Long rightJobId) {
        Schedule schedule = requireSchedule(tenant, scheduleId);
        Set<Long> ownedJobs = new HashSet<>();
        if (schedule.getPlanJobId() != null) {
            ownedJobs.add(schedule.getPlanJobId());
        }
        if (schedule.getScenarioJobIds() != null) {
            ownedJobs.addAll(schedule.getScenarioJobIds());
        }
        if (leftJobId == null || rightJobId == null || Objects.equals(leftJobId, rightJobId)
                || !ownedJobs.contains(leftJobId) || !ownedJobs.contains(rightJobId)) {
            throw new BadRequestException("Select two different jobs belonging to this schedule.");
        }
        ResponseEntity<ScenarioComparison> response = planJobs.compare(leftJobId, rightJobId);
        if (response == null || response.getBody() == null) {
            throw new IllegalStateException("Plan Core returned no scenario comparison.");
        }
        return response.getBody();
    }

    public ScheduleDto applyScenario(String tenant, Long scheduleId, Long scenarioJobId) {
        Schedule schedule = requireScheduleForUpdate(tenant, scheduleId);
        if (schedule.getStatus() != ScheduleStatus.GENERATED
                && schedule.getStatus() != ScheduleStatus.VALIDATED) {
            throw new BadRequestException("Reopen a published schedule before applying a scenario.");
        }
        if (scenarioJobId == null || Objects.equals(scenarioJobId, schedule.getPlanJobId())
                || schedule.getScenarioJobIds() == null
                || !schedule.getScenarioJobIds().contains(scenarioJobId)) {
            throw new BadRequestException("Select a scenario job belonging to this schedule.");
        }
        Long previousJobId = schedule.getPlanJobId();
        if (previousJobId != null) {
            schedule.getScenarioJobIds().add(previousJobId);
        }
        schedule.setPlanJobId(scenarioJobId);
        return importResult(tenant, scheduleId);
    }

    /** The calculations submitted for the schedule, most recent first. */
    @Transactional(readOnly = true)
    public List<ScheduleCalculationDto> calculations(String tenant, Long id) {
        Schedule schedule = requireSchedule(tenant, id);
        if (schedule.getCalculations() == null) {
            return List.of();
        }
        List<ScheduleCalculationDto> result = new ArrayList<>();
        for (ScheduleCalculationEntry entry : schedule.getCalculations()) {
            PlanJobStatusDto status = null;
            try {
                status = planJobs.getStatus(entry.getJobId()).getBody();
            } catch (RuntimeException exception) {
                log.warn("Plan Core returned no status for job {} of schedule {}", entry.getJobId(), id,
                        exception);
            }
            boolean current = Objects.equals(entry.getJobId(), schedule.getPlanJobId());
            boolean imported = current && schedule.getImportedJobIds() != null
                    && schedule.getImportedJobIds().contains(entry.getJobId());
            result.add(0, new ScheduleCalculationDto(entry.getJobId(), entry.getKind(), entry.getLabel(),
                    entry.getSubmittedAt(), status == null ? null : status.completedAt(),
                    status == null || status.status() == null ? null : status.status().name(),
                    status == null ? null : status.resultStatus(), current, entry.getImportedAt(),
                    !imported && isImportableFromHistory(schedule, entry) && status != null
                            && status.resultAvailable()));
        }
        return result;
    }

    /**
     * Imports an earlier calculation in place of the present result. It goes through the same independent
     * verification as a fresh one, so a result computed with data that has changed since is refused.
     */
    public ScheduleDto importCalculation(String tenant, Long id, Long jobId) {
        Schedule schedule = requireScheduleForUpdate(tenant, id);
        ScheduleCalculationEntry entry = schedule.getCalculations() == null ? null
                : schedule.getCalculations().stream().filter(value -> Objects.equals(value.getJobId(), jobId))
                .findFirst().orElse(null);
        if (entry == null) {
            throw new BadRequestException("This calculation does not belong to the schedule.");
        }
        if (!isImportableFromHistory(schedule, entry)) {
            throw new BadRequestException("This calculation cannot be imported in the present state of the schedule.");
        }
        schedule.setPlanJobId(jobId);
        // an earlier import of the same job must be applied again
        if (schedule.getImportedJobIds() != null) {
            schedule.getImportedJobIds().remove(jobId);
        }
        clearRollingProgress(schedule);
        clearReoptimizationWindow(schedule);
        return importResult(tenant, id);
    }

    /**
     * A rolling window or a reoptimization only makes sense in the sequence that submitted it: only full
     * generations and scenarios can be taken back from the history.
     */
    private static boolean isImportableFromHistory(Schedule schedule, ScheduleCalculationEntry entry) {
        boolean fullCalculation = "GENERATION".equals(entry.getKind()) || "SCENARIO".equals(entry.getKind());
        return fullCalculation && (schedule.getStatus() == ScheduleStatus.DRAFT
                || schedule.getStatus() == ScheduleStatus.GENERATED
                || schedule.getStatus() == ScheduleStatus.VALIDATED);
    }

    private void recordCalculation(Schedule schedule, Long jobId, String kind, String label) {
        if (schedule.getCalculations() == null) {
            schedule.setCalculations(new ArrayList<>());
        }
        List<ScheduleCalculationEntry> history = schedule.getCalculations();
        history.add(new ScheduleCalculationEntry(jobId, kind, label, Instant.now(), null));
        while (history.size() > Math.max(1, planning.getCalculationHistorySize())) {
            history.remove(0);
        }
    }

    private static String strategyName(Schedule schedule) {
        return schedule.getOptimizationProfile() == null ? null : schedule.getOptimizationProfile().getName();
    }

    public ScheduleScenarioComparisonDto compareScenariosDetailed(
            String tenant, Long scheduleId, Long leftJobId, Long rightJobId) {
        Schedule schedule = requireSchedule(tenant, scheduleId);
        ScenarioComparison assignmentComparison =
                compareScenarios(tenant, scheduleId, leftJobId, rightJobId);
        return new ScheduleScenarioComparisonDto(assignmentComparison,
                scenarioMetrics(tenant, schedule, leftJobId),
                scenarioMetrics(tenant, schedule, rightJobId));
    }

    private ScheduleScenarioComparisonDto.ScenarioMetrics scenarioMetrics(
            String tenant, Schedule schedule, Long jobId) {
        PlanJobStatusDto status = planJobs.getStatus(jobId).getBody();
        if (status == null || !status.resultAvailable()) {
            throw new BadRequestException("A scenario must have a completed result before it can be compared.");
        }
        SolveResult result = planJobs.getResult(jobId).getBody();
        if (result == null || result.solution() == null
                || !(result.status() == IEnumSolverStatus.Types.OPTIMAL
                || result.status() == IEnumSolverStatus.Types.FEASIBLE
                || result.status() == IEnumSolverStatus.Types.STOPPED_FEASIBLE)) {
            throw new BadRequestException("Only a feasible scenario result can be compared.");
        }
        PlanningRequest request = planJobs.getRequest(jobId).getBody();
        if (request == null) {
            throw new IllegalStateException("Plan Core returned no stored scenario request.");
        }
        ProductionOutcomeCalculator.Outcome production = scenarioProductionOutcome(
                tenant, schedule, jobId, request, result);
        long achievedObjectives = production.lines().stream()
                .filter(value -> value.targetQuantity() != null && value.targetQuantity() > 0)
                .filter(value -> value.plannedQuantity() != null
                        && value.plannedQuantity() >= value.targetQuantity())
                .count();
        long totalObjectives = production.lines().stream()
                .filter(value -> value.targetQuantity() != null && value.targetQuantity() > 0)
                .count();
        long lateOrders = production.orders().stream()
                .filter(ScheduleProductionOrderMetricDto::late).count();
        long cumulativeLateDays = production.orders().stream()
                .map(ScheduleProductionOrderMetricDto::lateDays)
                .filter(Objects::nonNull).mapToLong(Long::longValue).sum();
        int changes = scenarioAssignmentChanges(schedule, jobId);
        return new ScheduleScenarioComparisonDto.ScenarioMetrics(jobId,
                estimatedScenarioCost(tenant, schedule, request, result), lateOrders,
                cumulativeLateDays, achievedObjectives, totalObjectives, changes);
    }

    private ProductionOutcomeCalculator.Outcome scenarioProductionOutcome(
            String tenant, Schedule schedule, Long jobId, PlanningRequest request, SolveResult result) {
        if (!Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            return new ProductionOutcomeCalculator.Outcome(0, 0, 0, List.of(), List.of(), List.of());
        }
        ProductionModelDto productionModel = requireProductionSnapshot(schedule);
        if (schedule.getProductionDataVersion() == null || productionModel.getDataVersion() == null
                || !Objects.equals(schedule.getProductionDataVersion(), productionModel.getDataVersion())) {
            throw new BadRequestException(
                    "APS production data changed after the schedule was generated; refresh it before comparing.");
        }
        Map<String, Task> submittedTasks = new HashMap<>();
        request.tasks().forEach(task -> submittedTasks.put(task.id(), task));
        Map<String, Employee> submittedResources = new HashMap<>();
        employees.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> value.getId() != null && value.getSite() != null
                        && Objects.equals(value.getSite().getId(), schedule.getSite().getId()))
                .forEach(value -> submittedResources.put(
                        PlanningRequestBuilder.resourceId(schedule.getId(), value.getId()), value));
        List<MachineShiftRequirement> machineNeeds = machineShiftRequirements.findByTenantIgnoreCase(tenant);
        Map<String, Machine> submittedMachines = new HashMap<>();
        Map<Long, ShiftTemplate> shiftsById = new HashMap<>();
        machineNeeds.stream().filter(value -> value.getMachine() != null && value.getMachine().getId() != null)
                .forEach(value -> submittedMachines.put(PlanningRequestBuilder.machineResourceId(
                        schedule.getId(), value.getMachine().getId()), value.getMachine()));
        machineNeeds.stream().filter(value -> value.getShiftTemplate() != null
                        && value.getShiftTemplate().getId() != null)
                .forEach(value -> shiftsById.putIfAbsent(value.getShiftTemplate().getId(), value.getShiftTemplate()));
        if (shiftTemplates != null) {
            shiftTemplates.findByTenantIgnoreCase(tenant).stream()
                    .filter(value -> value.getId() != null)
                    .forEach(value -> shiftsById.putIfAbsent(value.getId(), value));
        }
        Set<String> fixedTaskIds = assignments.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()).stream()
                .filter(value -> Boolean.TRUE.equals(value.getLocked()) || fixedOutsideReoptimization(schedule, value))
                .map(ScheduleAssignment::getSourceTaskId).collect(Collectors.toSet());
        List<eu.isygoit.dto.response.Assignment> productionAssignments =
                result.solution().assignments().stream()
                        .filter(value -> ProductionTaskIds.isProduction(value.taskId())).toList();
        Set<String> selectedTaskIds = result.solution().assignments().stream()
                .map(eu.isygoit.dto.response.Assignment::taskId).collect(Collectors.toSet());
        if (fixedTaskIds.stream().anyMatch(value -> !selectedTaskIds.contains(value))) {
            throw new BadRequestException("The scenario omitted a locked or out-of-window assignment.");
        }
        // A what-if may change a machine capacity: check against the capacity that was actually submitted.
        Map<Long, Integer> scenarioCapacities = new HashMap<>();
        request.resources().forEach(resource -> {
            Machine machine = submittedMachines.get(resource.id());
            if (machine != null && resource.capacity() != null) {
                scenarioCapacities.put(machine.getId(), resource.capacity());
            }
        });
        ProductionResultImporter.Imported imported;
        try {
            imported = ProductionResultImporter.importAll(tenant, schedule, jobId, productionAssignments,
                    submittedTasks, submittedResources, submittedMachines, teams.findByTenantIgnoreCase(tenant),
                    shiftsById, fixedTaskIds, productionModel, scenarioCapacities);
        } catch (IllegalArgumentException exception) {
            throw importDivergence(schedule, jobId, exception.getMessage());
        }
        try {
            List<ScheduleProductionLineSnapshot> lines = snapshotProductionLines(tenant, schedule, productionModel);
            List<ScheduleProductionActualSnapshot> actuals = snapshotProductionActuals(
                    tenant, schedule, productionModel);
            List<ScheduleOrderAllocation> allocations = ProductionOrderAllocator.allocate(
                    tenant, schedule, productionModel, imported.runs(), planning.getRunPrize());
            return ProductionOutcomeCalculator.calculate(schedule, lines, imported.runs(), allocations, actuals);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw importDivergence(schedule, jobId, exception.getMessage());
        }
    }

    private double estimatedScenarioCost(String tenant, Schedule schedule, PlanningRequest request,
                                         SolveResult result) {
        Map<String, Employee> employeesByResource = new HashMap<>();
        employees.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> value.getId() != null && value.getSite() != null
                        && Objects.equals(value.getSite().getId(), schedule.getSite().getId()))
                .forEach(value -> employeesByResource.put(
                        PlanningRequestBuilder.resourceId(schedule.getId(), value.getId()), value));
        Map<String, Task> tasksById = new HashMap<>();
        request.tasks().forEach(task -> tasksById.put(task.id(), task));
        List<EmployeeContract> tenantContracts = contracts.findByTenantIgnoreCase(tenant);
        Map<Long, ShiftTemplate> shiftsById = new HashMap<>();
        if (shiftTemplates != null) {
            shiftTemplates.findByTenantIgnoreCase(tenant).stream()
                    .filter(value -> value.getId() != null)
                    .forEach(value -> shiftsById.put(value.getId(), value));
        }
        Map<Long, CoverageRequirement> coverageById = new HashMap<>();
        coverageRequirements.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> value.getId() != null)
                .forEach(value -> coverageById.put(value.getId(), value));
        Map<Long, MachineShiftRequirement> machineNeedsById = new HashMap<>();
        machineShiftRequirements.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> value.getId() != null)
                .forEach(value -> machineNeedsById.put(value.getId(), value));
        shiftsById.putAll(machineNeedsById.values().stream()
                .filter(value -> value.getShiftTemplate() != null && value.getShiftTemplate().getId() != null)
                .collect(Collectors.toMap(value -> value.getShiftTemplate().getId(),
                        MachineShiftRequirement::getShiftTemplate, (left, right) -> left)));
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        double totalCost = 0;
        for (var assignment : result.solution().assignments()) {
            String employeeResourceId = assignment.resources().stream()
                    .filter(value -> "employee".equals(value.role()))
                    .map(eu.isygoit.dto.response.ResourceAssignment::resourceId)
                    .findFirst().orElseThrow(() ->
                            new BadRequestException("A scenario assignment has no employee resource."));
            Employee employee = employeesByResource.get(employeeResourceId);
            if (employee == null) {
                throw new BadRequestException("A scenario assignment references an unknown employee resource.");
            }
            LocalDate workDate = assignment.start().atZone(zone).toLocalDate();
            EmployeeContract contract = tenantContracts.stream()
                    .filter(value -> value.getEmployee() != null
                            && Objects.equals(value.getEmployee().getId(), employee.getId())
                            && Boolean.TRUE.equals(value.getActive())
                            && (value.getStartDate() == null || !workDate.isBefore(value.getStartDate()))
                            && (value.getEndDate() == null || !workDate.isAfter(value.getEndDate())))
                    .findFirst().orElse(null);
            if (contract == null || contract.getHourlyRate() == null) {
                throw new BadRequestException(
                        "A scenario employee is missing an active contract with an hourly rate.");
            }
            long minutes = Math.max(0, ChronoUnit.MINUTES.between(assignment.start(), assignment.end())
                    - scenarioPauseMinutes(assignment.taskId(), tasksById, shiftsById,
                    coverageById, machineNeedsById));
            totalCost += contract.getHourlyRate().doubleValue() * minutes / 60.0;
        }
        return totalCost;
    }

    private int scenarioPauseMinutes(String taskId, Map<String, Task> tasksById,
                                      Map<Long, ShiftTemplate> shiftsById,
                                      Map<Long, CoverageRequirement> coverageById,
                                      Map<Long, MachineShiftRequirement> machineNeedsById) {
        Task task = tasksById.get(taskId);
        Long shiftId = task == null ? null : numericId(task.attributes().get("shiftTemplateId"));
        Matcher coverage = TASK_ID.matcher(taskId);
        Matcher machine = MACHINE_TASK_ID.matcher(taskId);
        if (shiftId == null && coverage.matches()) {
            CoverageRequirement requirement = coverageById.get(Long.valueOf(coverage.group(1)));
            shiftId = requirement == null || requirement.getShiftTemplate() == null
                    ? null : requirement.getShiftTemplate().getId();
        }
        if (shiftId == null && machine.matches()) {
            MachineShiftRequirement requirement = machineNeedsById.get(Long.valueOf(machine.group(1)));
            shiftId = requirement == null || requirement.getShiftTemplate() == null
                    ? null : requirement.getShiftTemplate().getId();
        }
        if (shiftId == null) {
            return 0;
        }
        ShiftTemplate selectedShift = shiftsById.get(shiftId);
        return selectedShift == null ? 0 : Objects.requireNonNullElse(selectedShift.getPauseMinutes(), 0);
    }

    private static Long numericId(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(String.valueOf(value));
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private int scenarioAssignmentChanges(Schedule schedule, Long jobId) {
        if (Objects.equals(schedule.getPlanJobId(), jobId)) {
            return 0;
        }
        ResponseEntity<ScenarioComparison> response = planJobs.compare(schedule.getPlanJobId(), jobId);
        ScenarioComparison comparison = response == null ? null : response.getBody();
        if (comparison == null) {
            throw new IllegalStateException("Plan Core returned no scenario assignment comparison.");
        }
        return comparison.added().size() + comparison.removed().size() + comparison.moved().size();
    }

    public ScheduleExplanationDto explainJob(String tenant, Long scheduleId) {
        Schedule schedule = requireSchedule(tenant, scheduleId);
        if (schedule.getPlanJobId() == null) {
            throw new BadRequestException("This schedule has no Plan Core job to explain.");
        }
        var response = planJobs.getWithIncludes(schedule.getPlanJobId(), "diagnostics");
        var job = response == null ? null : response.getBody();
        if (job == null) {
            throw new IllegalStateException("Plan Core returned no job diagnostics.");
        }
        List<ScheduleExplanationDto.Item> items = new ArrayList<>();
        if (job.getDiagnostics() != null && job.getDiagnostics().core() != null) {
            job.getDiagnostics().core().items().forEach(item -> items.add(new ScheduleExplanationDto.Item(
                    item.kind(), item.reasonCode(), nonBlank(item.message(),
                    "@schedule.explanation.message.conflict"),
                    suggestionFor(item.reasonCode()))));
        }
        if (items.isEmpty()) {
            String summary = job.getDiagnostics() == null ? job.getMessage() : job.getDiagnostics().message();
            items.add(new ScheduleExplanationDto.Item("UNKNOWN", "GENERIC",
                    nonBlank(summary, "@schedule.explanation.message.noFeasibleSchedule"),
                    "@schedule.explanation.action.blockingFindings"));
        }
        String summary = job.getDiagnostics() == null ? job.getMessage() : job.getDiagnostics().message();
        return new ScheduleExplanationDto(schedule.getPlanJobId(),
                nonBlank(summary, "@schedule.explanation.message.noFeasibleSchedule"), items);
    }

    public List<MyScheduleDto> myPublishedSchedules(String tenant, String username) {
        if (username == null || username.isBlank() || "anonymousUser".equalsIgnoreCase(username)) {
            throw new BadRequestException("A signed-in employee identity is required.");
        }
        Employee employee = employees.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> value.getEmail() != null
                        && value.getEmail().equalsIgnoreCase(username.trim()))
                .findFirst().orElse(null);
        if (employee == null) {
            return List.of();
        }
        List<MyScheduleDto> result = new ArrayList<>();
        for (Schedule schedule : schedules.findByTenantIgnoreCase(tenant).stream()
                .filter(value -> value.getStatus() == ScheduleStatus.PUBLISHED)
                .sorted(Comparator.comparing(Schedule::getStartDate).reversed()).toList()) {
            List<ScheduleAssignmentDto> ownAssignments = assignments
                    .findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()).stream()
                    .filter(value -> Objects.equals(value.getEmployee().getId(), employee.getId()))
                    .sorted(Comparator.comparing(ScheduleAssignment::getWorkDate)
                            .thenComparing(ScheduleAssignment::getStartAt))
                    .map(value -> new ScheduleAssignmentDto(value.getId(), value.getEmployee().getId(),
                            value.getEmployee().getCode(), value.getEmployee().getFirstName(),
                            value.getEmployee().getLastName(),
                            value.getPosition() == null ? null : value.getPosition().getId(),
                            value.getPosition() == null ? null : value.getPosition().getName(),
                            value.getShiftTemplate().getId(),
                            value.getShiftTemplate().getName(),
                            value.getMachine() == null ? null : value.getMachine().getId(),
                            value.getMachine() == null ? null : value.getMachine().getCode(),
                            value.getMachine() == null ? null : value.getMachine().getName(),
                            value.getTeam() == null ? null : value.getTeam().getId(),
                            value.getTeam() == null ? null : value.getTeam().getCode(),
                            value.getTeam() == null ? null : value.getTeam().getName(),
                            value.getWorkDate(), value.getStartAt(),
                            value.getEndAt(), Math.max(0, Math.toIntExact(ChronoUnit.MINUTES.between(
                                    value.getStartAt(), value.getEndAt()))
                                    - Objects.requireNonNullElse(value.getShiftTemplate().getPauseMinutes(), 0)),
                            Boolean.TRUE.equals(value.getLocked()),
                            value.getOrigin() == null ? ScheduleAssignmentOrigin.SOLVER : value.getOrigin()))
                    .toList();
            if (!ownAssignments.isEmpty()) {
                result.add(new MyScheduleDto(schedule.getId(), schedule.getCode(), schedule.getSite().getName(),
                        schedule.getStartDate(), schedule.getEndDate(),
                        ownAssignments.stream().mapToInt(ScheduleAssignmentDto::paidMinutes).sum(),
                        ownAssignments));
            }
        }
        return List.copyOf(result);
    }

    public String myCalendar(String tenant, String username) {
        StringBuilder calendar = new StringBuilder("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:-//Workforce//Schedule//EN\r\n");
        for (MyScheduleDto schedule : myPublishedSchedules(tenant, username)) {
            for (ScheduleAssignmentDto assignment : schedule.assignments()) {
                calendar.append("BEGIN:VEVENT\r\n")
                        .append("UID:workforce-").append(assignment.id()).append("@isygo\r\n")
                        .append("DTSTAMP:").append(icalInstant(Instant.now())).append("\r\n")
                        .append("DTSTART:").append(icalInstant(assignment.startAt())).append("\r\n")
                        .append("DTEND:").append(icalInstant(assignment.endAt())).append("\r\n")
                        .append("SUMMARY:").append(icalEscape(assignment.shiftName())).append("\r\n")
                        .append("LOCATION:").append(icalEscape(schedule.siteName())).append("\r\n")
                        .append("DESCRIPTION:").append(icalEscape(assignment.positionName())).append("\r\n")
                        .append("END:VEVENT\r\n");
            }
        }
        return calendar.append("END:VCALENDAR\r\n").toString();
    }

    private String suggestionFor(String reasonCode) {
        if (reasonCode == null) {
            return "@schedule.explanation.action.default";
        }
        return switch (reasonCode) {
            case "NO_ELIGIBLE_RESOURCE", "CAPACITY_EXCEEDED", "GROUP_CAPACITY_EXCEEDED" ->
                    "@schedule.explanation.action.resourceCapacity";
            case "WINDOW_EMPTY", "HORIZON" ->
                    "@schedule.explanation.action.shiftWindow";
            case "CRITICAL_PATH_TOO_LONG" ->
                    "@schedule.explanation.action.horizon";
            case "PIN_CONFLICT", "LOCKED_CONFLICT" ->
                    "@schedule.explanation.action.lockedAssignments";
            case "CONSTRAINT" ->
                    "@schedule.explanation.action.constraint";
            default -> "@schedule.explanation.action.default";
        };
    }

    private String nonBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    private String icalInstant(Instant value) {
        return java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'", Locale.ROOT)
                .withZone(java.time.ZoneOffset.UTC).format(value);
    }

    private String icalEscape(String value) {
        return Objects.toString(value, "").replace("\\", "\\\\")
                .replace(";", "\\;").replace(",", "\\,")
                .replace("\r\n", "\\n").replace("\n", "\\n");
    }

    public ScheduleDto updateAssignmentLock(String tenant, Long scheduleId, Long assignmentId,
                                            ScheduleAssignmentLockRequest request) {
        Schedule schedule = requireScheduleForUpdate(tenant, scheduleId);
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
        Schedule schedule = requireScheduleForUpdate(tenant, scheduleId);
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

        String assignmentBefore = assignmentSnapshot(assignment);
        String otherBefore = assignmentSnapshot(other);
        List<ScheduleVerifier.Violation> existingViolations =
                verifyAssignments(tenant, schedule, currentAssignments);
        Employee employee = assignment.getEmployee();
        Employee otherEmployee = other.getEmployee();
        assignment.setEmployee(otherEmployee);
        other.setEmployee(employee);
        List<ScheduleVerifier.Violation> introduced =
                introducedViolations(schedule, existingViolations, verifyAssignments(tenant, schedule, currentAssignments));
        if (!introduced.isEmpty()) {
            assignment.setEmployee(employee);
            other.setEmployee(otherEmployee);
            throw assignmentViolation(introduced);
        }

        assignment.setOrigin(ScheduleAssignmentOrigin.MANUAL);
        other.setOrigin(ScheduleAssignmentOrigin.MANUAL);
        recordAudit(schedule, assignment, "SWAP", assignmentBefore, assignmentSnapshot(assignment));
        recordAudit(schedule, other, "SWAP", otherBefore, assignmentSnapshot(other));
        assignments.saveAll(List.of(assignment, other));
        schedule.setStatus(ScheduleStatus.GENERATED);
        findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        schedules.save(schedule);
        log.info("Manually swapped Workforce schedule {} assignments {} and {}", scheduleId,
                assignmentId, otherAssignmentId);
        return toDto(schedule, tenant);
    }

    public ScheduleDto deleteAssignment(String tenant, Long scheduleId, Long assignmentId) {
        Schedule schedule = requireScheduleForUpdate(tenant, scheduleId);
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
        String before = assignmentSnapshot(assignment);
        List<ScheduleVerifier.Violation> existingViolations =
                verifyAssignments(tenant, schedule, currentAssignments);
        List<ScheduleAssignment> remainingAssignments = currentAssignments.stream()
                .filter(value -> !Objects.equals(value.getId(), assignmentId)).toList();
        List<ScheduleVerifier.Violation> introduced =
                introducedViolations(schedule, existingViolations, verifyAssignments(tenant, schedule, remainingAssignments));
        if (!introduced.isEmpty()) {
            throw assignmentViolation(introduced);
        }

        recordAudit(schedule, assignment, "DELETE", before, null);
        assignments.delete(assignment);
        schedule.setStatus(ScheduleStatus.GENERATED);
        findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        schedules.save(schedule);
        log.info("Manually deleted Workforce schedule {} assignment {}", scheduleId, assignmentId);
        return toDto(schedule, tenant);
    }

    public ScheduleDto updateAssignment(String tenant, Long scheduleId, Long assignmentId,
                                        ScheduleAssignmentUpdateRequest request) {
        Schedule schedule = requireScheduleForUpdate(tenant, scheduleId);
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

        CoverageRequirement movedCoverageRequirement = null;
        MachineShiftRequirement movedMachineRequirement = null;
        String movedSlotIndex = null;
        String movedTaskPrefix = null;
        if (!Objects.equals(replacementDate, assignment.getWorkDate())) {
            String sourceTaskId = assignment.getSourceTaskId();
            Matcher coverageTaskId = sourceTaskId == null ? null : TASK_ID.matcher(sourceTaskId);
            Matcher machineTaskId = sourceTaskId == null ? null : MACHINE_TASK_ID.matcher(sourceTaskId);
            if (coverageTaskId != null && coverageTaskId.matches()) {
                Long requirementId = Long.valueOf(coverageTaskId.group(1));
                movedSlotIndex = coverageTaskId.group(3);
                movedTaskPrefix = "coverage";
                movedCoverageRequirement = coverageRequirements.findByTenantIgnoreCase(tenant).stream()
                        .filter(requirement -> Boolean.TRUE.equals(requirement.getActive())
                                && requirement.getSite() != null
                                && Objects.equals(requirement.getSite().getId(), schedule.getSite().getId())
                                && Objects.equals(requirement.getId(), requirementId)
                                && requirement.getPosition() != null
                                && assignment.getPosition() != null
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
            } else if (machineTaskId != null && machineTaskId.matches()) {
                Long requirementId = Long.valueOf(machineTaskId.group(1));
                movedSlotIndex = machineTaskId.group(3);
                movedTaskPrefix = "machine";
                movedMachineRequirement = machineShiftRequirements
                        .findByTenantIgnoreCaseAndId(tenant, requirementId)
                        .filter(requirement -> Boolean.TRUE.equals(requirement.getActive())
                                && isMachineRequirementForSchedule(requirement, schedule, replacementDate)
                                && requirement.getMachine() != null && assignment.getMachine() != null
                                && Objects.equals(requirement.getMachine().getId(), assignment.getMachine().getId())
                                && requirement.getShiftTemplate() != null && assignment.getShiftTemplate() != null
                                && Objects.equals(requirement.getShiftTemplate().getId(),
                                        assignment.getShiftTemplate().getId()))
                        .orElseThrow(() -> new BadRequestException(
                                "The assignment date has no active machine requirement for this shift."));
            } else {
                throw new BadRequestException("The assignment cannot be moved because its coverage slot is unknown.");
            }
        }

        List<ScheduleVerifier.Violation> existingViolations = verifyAssignments(tenant, schedule, currentAssignments);
        Employee previous = assignment.getEmployee();
        LocalDate previousDate = assignment.getWorkDate();
        Instant previousStart = assignment.getStartAt();
        Instant previousEnd = assignment.getEndAt();
        String previousTaskId = assignment.getSourceTaskId();
        String before = assignmentSnapshot(assignment);
        assignment.setEmployee(replacement);
        assignment.setWorkDate(replacementDate);
        if (movedCoverageRequirement != null || movedMachineRequirement != null) {
            Long requirementId = movedCoverageRequirement != null
                    ? movedCoverageRequirement.getId() : movedMachineRequirement.getId();
            assignment.setSourceTaskId(movedTaskPrefix + "-" + requirementId + "-" + replacementDate + "-"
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
        List<ScheduleVerifier.Violation> introduced = introducedViolations(schedule, existingViolations, updatedViolations);
        if (!introduced.isEmpty()) {
            assignment.setEmployee(previous);
            assignment.setWorkDate(previousDate);
            assignment.setStartAt(previousStart);
            assignment.setEndAt(previousEnd);
            assignment.setSourceTaskId(previousTaskId);
            throw assignmentViolation(introduced);
        }

        assignment.setOrigin(ScheduleAssignmentOrigin.MANUAL);
        recordAudit(schedule, assignment, "UPDATE", before, assignmentSnapshot(assignment));
        assignments.save(assignment);
        schedule.setStatus(ScheduleStatus.GENERATED);
        findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, scheduleId);
        schedules.save(schedule);
        log.info("Manually reassigned Workforce schedule {} assignment {}", scheduleId, assignmentId);
        return toDto(schedule, tenant);
    }

    private List<ScheduleVerifier.Violation> introducedViolations(Schedule schedule,
                                                                   List<ScheduleVerifier.Violation> existing,
                                                                   List<ScheduleVerifier.Violation> updated) {
        Set<ScheduleVerifier.Violation> baseline = new HashSet<>(existing);
        return withoutBreakGaps(blockingViolations(schedule,
                updated.stream().filter(value -> !baseline.contains(value)).toList()));
    }

    private BadRequestException assignmentViolation(List<ScheduleVerifier.Violation> violations) {
        return new BadRequestException("Assignment change violates Workforce rules: "
                + violations.stream().map(ScheduleVerifier.Violation::code).distinct().sorted()
                .collect(java.util.stream.Collectors.joining(", ")));
    }

    private void recordAudit(Schedule schedule, ScheduleAssignment assignment, String action,
                             String before, String after) {
        if (schedule.getAssignmentAudit() == null) {
            schedule.setAssignmentAudit(new ArrayList<>());
        }
        schedule.getAssignmentAudit().add(new ScheduleAssignmentAuditEntry(assignment.getId(),
                action, before, after, Instant.now()));
    }

    String assignmentSnapshot(ScheduleAssignment assignment) {
        return String.join("|", Objects.toString(assignment.getEmployee() == null
                        ? null : assignment.getEmployee().getId(), ""),
                Objects.toString(assignment.getMachine() == null ? null : assignment.getMachine().getId(), ""),
                Objects.toString(assignment.getTeam() == null ? null : assignment.getTeam().getId(), ""),
                Objects.toString(assignment.getSourceTaskId(), ""),
                Objects.toString(assignment.getWorkDate(), ""),
                Objects.toString(assignment.getStartAt(), ""),
                Objects.toString(assignment.getEndAt(), ""),
                Objects.toString(assignment.getOrigin(), ""));
    }

    private List<ScheduleVerifier.Violation> verifyAssignments(String tenant, Schedule schedule,
                                                                List<ScheduleAssignment> currentAssignments) {
        List<ScheduleLineRun> productionRuns = lineRuns == null ? List.of()
                : lineRuns.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        return verifyAssignments(tenant, schedule, currentAssignments, productionRuns);
    }

    private List<ScheduleVerifier.Violation> verifyAssignments(String tenant, Schedule schedule,
                                                                List<ScheduleAssignment> currentAssignments,
                                                                List<ScheduleLineRun> productionRuns) {
        ProductionModelDto productionModel = null;
        if (Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            if (lineRuns == null) {
                throw new IllegalStateException(
                        "Production run storage is not configured for production schedule verification.");
            }
            if (productionClient == null) {
                throw new ApsUnavailableException(
                        "The APS service is not configured for production schedule verification.", null);
            }
            productionModel = productionClient.snapshot(schedule.getSite().getId());
        }
        return verifier.verify(schedule, currentAssignments,
                coverageRequirements.findByTenantIgnoreCase(tenant),
                availabilities.findByTenantIgnoreCase(tenant),
                availabilityBlocks.findByTenantIgnoreCase(tenant),
                leaveRequests.findByTenantIgnoreCase(tenant),
                contracts.findByTenantIgnoreCase(tenant),
                calendarEntries.findByTenantIgnoreCase(tenant),
                machineShiftRequirements.findByTenantIgnoreCase(tenant),
                teams.findByTenantIgnoreCase(tenant), productionModel, productionRuns);
    }

    private boolean hasActiveContract(Employee employee, LocalDate date, List<EmployeeContract> employeeContracts) {
        return employeeContracts.stream().anyMatch(contract ->
                contract.getEmployee() != null && Objects.equals(contract.getEmployee().getId(), employee.getId())
                        && Boolean.TRUE.equals(contract.getActive())
                        && (contract.getStartDate() == null || !date.isBefore(contract.getStartDate()))
                        && (contract.getEndDate() == null || !date.isAfter(contract.getEndDate())));
    }

    private boolean isMachineRequirementForSchedule(MachineShiftRequirement requirement,
                                                    Schedule schedule, LocalDate date) {
        return !date.isBefore(schedule.getStartDate()) && !date.isAfter(schedule.getEndDate())
                && (requirement.getStartDate() == null || !date.isBefore(requirement.getStartDate()))
                && (requirement.getEndDate() == null || !date.isAfter(requirement.getEndDate()))
                && matchesDay(requirement.getDayType(), date.getDayOfWeek())
                && requirement.getShiftTemplate() != null
                && Boolean.TRUE.equals(requirement.getShiftTemplate().getActive())
                && requirement.getMachine() != null && Boolean.TRUE.equals(requirement.getMachine().getActive())
                && requirement.getMachine().getSite() != null
                && Objects.equals(requirement.getMachine().getSite().getId(), schedule.getSite().getId());
    }

    private boolean teamHasEmployeeForShift(Team team, Employee employee, Instant start, Instant end,
                                            Schedule schedule) {
        ZoneId zone = ZoneId.of(schedule.getSite().getTimezone());
        LocalDate shiftStart = start.atZone(zone).toLocalDate();
        LocalDate shiftEnd = end.minusNanos(1).atZone(zone).toLocalDate();
        return team.getMembers() != null && team.getMembers().stream().anyMatch(membership ->
                membership.getEmployee() != null
                        && Objects.equals(membership.getEmployee().getId(), employee.getId())
                        && membership.getStartDate() != null && !membership.getStartDate().isAfter(shiftStart)
                        && (membership.getEndDate() == null || !membership.getEndDate().isBefore(shiftEnd)));
    }

    private boolean matchesDay(CoverageDayType type, DayOfWeek day) {
        return type == null || type == CoverageDayType.EVERY_DAY
                || (type == CoverageDayType.WEEKDAY && day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY)
                || (type == CoverageDayType.WEEKEND && (day == DayOfWeek.SATURDAY || day == DayOfWeek.SUNDAY));
    }

    private boolean fixedOutsideReoptimization(Schedule schedule, ScheduleAssignment assignment) {
        if (schedule.getReoptimizationStartDate() == null || schedule.getReoptimizationEndDate() == null) {
            return false;
        }
        boolean outsideDateWindow = assignment.getWorkDate().isBefore(schedule.getReoptimizationStartDate())
                || assignment.getWorkDate().isAfter(schedule.getReoptimizationEndDate());
        boolean outsideEmployeeScope = schedule.getReoptimizationEmployeeId() != null
                && !Objects.equals(schedule.getReoptimizationEmployeeId(), assignment.getEmployee().getId());
        boolean outsideSelection = assignment.getId() != null && schedule.getReoptimizationFixedAssignmentIds() != null
                && schedule.getReoptimizationFixedAssignmentIds().contains(assignment.getId());
        return outsideDateWindow || outsideEmployeeScope || outsideSelection;
    }

    private void clearReoptimizationWindow(Schedule schedule) {
        schedule.setReoptimizationStartDate(null);
        schedule.setReoptimizationEndDate(null);
        schedule.setReoptimizationEmployeeId(null);
        if (schedule.getReoptimizationFixedAssignmentIds() != null) {
            schedule.getReoptimizationFixedAssignmentIds().clear();
        }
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
        List<MachineShiftRequirement> activeMachineRequirements =
                machineShiftRequirements.findByTenantIgnoreCase(tenant).stream()
                        .filter(value -> Boolean.TRUE.equals(value.getActive()) && value.getMachine() != null
                                && value.getMachine().getSite() != null
                                && Objects.equals(value.getMachine().getSite().getId(), schedule.getSite().getId()))
                        .filter(value -> value.getStartDate() == null
                                || !value.getStartDate().isAfter(schedule.getEndDate()))
                        .filter(value -> value.getEndDate() == null
                                || !value.getEndDate().isBefore(schedule.getStartDate()))
                        .toList();
        if (requirements.isEmpty() && activeMachineRequirements.isEmpty()) {
            result.add(finding(tenant, schedule, "NO_COVERAGE_REQUIREMENTS", ScheduleFindingSeverity.BLOCKING,
                    "No active coverage or machine requirements overlap this schedule period.",
                    "Schedule", schedule.getId()));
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
        ProductionModelDto productionModel = null;
        if (Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            try {
                productionModel = requireProductionSnapshot(schedule);
            } catch (BadRequestException exception) {
                result.add(finding(tenant, schedule, "APS_UNAVAILABLE", ScheduleFindingSeverity.BLOCKING,
                        exception.getMessage(), "Schedule", schedule.getId()));
            }
            if (!SolverOptions.ENGINE_CP_SAT.equals(SolverOptions.normalizeEngine(schedule.getEngine()))) {
                result.add(finding(tenant, schedule, "ENGINE_NOT_SUPPORTED",
                        ScheduleFindingSeverity.BLOCKING,
                        warningMessage("ENGINE_NOT_SUPPORTED"),
                        "Schedule", schedule.getId()));
            }
        }
        PlanningRequestBuilder.BuildResult built = requestBuilder.build(schedule, siteEmployees, activeRequirements,
                activeMachineRequirements, teams.findByTenantIgnoreCase(tenant),
                tenantAvailabilities, tenantBlocks, tenantLeaves, tenantContracts, tenantCalendar,
                tenantPreferences, existingAssignments, productionModel, eventsForSchedule(tenant, schedule),
                materialReservationsForSchedule(tenant, schedule),
                machineUnavailabilitiesForSchedule(tenant, schedule));
        boolean hasMachineRequirements = !activeMachineRequirements.isEmpty();
        if (hasMachineRequirements && SolverOptions.ENGINE_TIMEFOLD.equals(
                SolverOptions.normalizeEngine(schedule.getEngine()))) {
            result.add(finding(tenant, schedule, "MACHINE_ENGINE_UNSUPPORTED",
                    ScheduleFindingSeverity.BLOCKING,
                    warningMessage("MACHINE_ENGINE_UNSUPPORTED"),
                    "Schedule", schedule.getId()));
        }
        if (!built.request().objectives().isEmpty() && SolverOptions.ENGINE_TIMEFOLD.equals(
                SolverOptions.normalizeEngine(schedule.getEngine()))) {
            result.add(finding(tenant, schedule, "WORKFORCE_OBJECTIVES_REQUIRE_CP_SAT",
                    ScheduleFindingSeverity.BLOCKING,
                    warningMessage("WORKFORCE_OBJECTIVES_REQUIRE_CP_SAT"),
                    "Schedule", schedule.getId()));
        }
        if (built.request().tasks().isEmpty()) {
            result.add(finding(tenant, schedule, "NO_GENERATABLE_TASKS", ScheduleFindingSeverity.BLOCKING,
                    warningMessage("NO_GENERATABLE_TASKS"),
                    "Schedule", schedule.getId()));
        }
        addCapacityFinding(tenant, schedule, built.request().tasks(), result);
        if (Boolean.TRUE.equals(schedule.getIncludeProduction()) && productionModel != null
                && SolverOptions.ENGINE_CP_SAT.equals(
                SolverOptions.normalizeEngine(built.request().solverOptions().engine()))) {
            addPlanCoreCapabilityFinding(tenant, schedule, built.request(), result);
        }
        if (Boolean.TRUE.equals(schedule.getIncludeProduction()) && productionModel != null) {
            List<Machine> productionMachines = machines == null
                    ? activeMachineRequirements.stream().map(MachineShiftRequirement::getMachine)
                    .filter(Objects::nonNull).distinct().toList()
                    : machines.findByTenantIgnoreCase(tenant);
            List<ShiftTemplate> productionShifts = shiftTemplates == null
                    ? activeMachineRequirements.stream().map(MachineShiftRequirement::getShiftTemplate)
                    .filter(Objects::nonNull).distinct().toList()
                    : shiftTemplates.findByTenantIgnoreCase(tenant);
            List<Skill> productionSkills = skills == null
                    ? activeMachineRequirements.stream().filter(Objects::nonNull)
                    .flatMap(value -> value.getSkillNeeds() == null
                            ? java.util.stream.Stream.empty() : value.getSkillNeeds().stream())
                    .map(CoverageSkillNeed::getSkill).filter(Objects::nonNull).distinct().toList()
                    : skills.findByTenantIgnoreCase(tenant);
            productionPreflight.inspect(schedule, productionModel, productionMachines, productionShifts,
                            productionSkills, activeMachineRequirements, built.warnings(), built.request().tasks())
                    .forEach(value -> result.add(finding(tenant, schedule, value.code(), value.severity(),
                            value.message(), value.objectType(), value.objectId())));
        }
        for (String warning : built.warnings()) {
            if (ProductionPreflight.isProductionWarning(warning)) {
                continue;
            }
            String[] parts = warning.split(":", 2);
            boolean noQualifiedEmployee = "NO_QUALIFIED_EMPLOYEE".equals(parts[0]);
            boolean noAvailableEmployee = "NO_AVAILABLE_EMPLOYEE".equals(parts[0]);
            boolean noTeamAvailable = "NO_TEAM_AVAILABLE".equals(parts[0]);
            boolean noMachineOperator = "NO_QUALIFIED_MACHINE_OPERATOR".equals(parts[0]);
            result.add(finding(tenant, schedule, parts[0], planningFindingSeverity(parts[0], schedule),
                    warningMessage(parts[0]),
                    noQualifiedEmployee || noAvailableEmployee ? "CoverageRequirement"
                            : noTeamAvailable || noMachineOperator ? "MachineShiftRequirement" : "PlanningInput",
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

    private static String shortReason(RuntimeException exception) {
        String text = String.valueOf(exception.getMessage()).replaceAll("\\s+", " ");
        return text.length() <= 160 ? text : text.substring(0, 160);
    }

    private void addPlanCoreCapabilityFinding(String tenant, Schedule schedule, PlanningRequest request,
                                              List<ScheduleFinding> result) {
        String engine = request.solverOptions().engine();
        try {
            ResponseEntity<CapabilitiesDto> response = planJobs.getCapabilities();
            CapabilitiesDto capabilities = response == null ? null : response.getBody();
            List<String> unsupported = unsupportedCapabilities(capabilities, request, engine);
            if (!unsupported.isEmpty()) {
                result.add(finding(tenant, schedule, "PLAN_CORE_TOO_OLD", ScheduleFindingSeverity.BLOCKING,
                        "Plan Core does not advertise the capabilities required by this production request: "
                                + String.join(", ", unsupported) + ".",
                        "PlanCore", null));
            }
        } catch (RuntimeException exception) {
            log.warn("Plan Core capabilities unavailable for production schedule {}", schedule.getId(), exception);
            result.add(finding(tenant, schedule, "PLAN_CORE_TOO_OLD", ScheduleFindingSeverity.BLOCKING,
                    "Plan Core capabilities could not be verified; production generation is blocked ("
                            + exception.getClass().getSimpleName() + ": " + shortReason(exception)
                            + "). Check that plan-service is running and registered in Eureka.",
                    "PlanCore", null));
        }
    }

    private List<String> unsupportedCapabilities(CapabilitiesDto capabilities, PlanningRequest request, String engine) {
        if (capabilities == null) {
            return List.of("capabilities endpoint response");
        }
        Set<String> unsupported = new TreeSet<>();
        boolean solverAvailable = capabilities.getSolvers() != null
                && capabilities.getSolvers().stream().filter(Objects::nonNull)
                .anyMatch(solver -> engine.equals(solver.getId()) && solver.isAvailable());
        if (!solverAvailable) {
            unsupported.add("available solver " + engine);
        }

        Map<String, CapabilitiesDto.ConstraintCapability> constraintCapabilities = new HashMap<>();
        if (capabilities.getConstraints() != null) {
            capabilities.getConstraints().stream().filter(Objects::nonNull)
                    .filter(value -> value.getType() != null)
                    .forEach(value -> constraintCapabilities.putIfAbsent(value.getType(), value));
        }
        for (Constraint constraint : request.constraints()) {
            CapabilitiesDto.ConstraintCapability capability = constraintCapabilities.get(constraint.type());
            CapabilitiesDto.EngineSupport support = capability == null || capability.getEngines() == null
                    ? null : capability.getEngines().get(engine);
            boolean supported = support != null && switch (constraint.enforcement()) {
                case STRICTLY_REQUIRED, CONFIGURABLE_HARD -> support.isHardCapable();
                case SOFT -> support.isSoftCapable();
                case RELAXABLE_WITH_AUTHORIZATION -> support.isRelaxable();
            };
            if (!supported) {
                unsupported.add("constraint " + constraint.type() + " (" + constraint.enforcement() + ")");
            }
        }

        Map<String, CapabilitiesDto.ObjectiveCapability> objectiveCapabilities = new HashMap<>();
        if (capabilities.getObjectives() != null) {
            capabilities.getObjectives().stream().filter(Objects::nonNull)
                    .filter(value -> value.getType() != null)
                    .forEach(value -> objectiveCapabilities.putIfAbsent(value.getType(), value));
        }
        for (Objective objective : request.objectives()) {
            if (objective.weight() == 0) {
                continue;
            }
            CapabilitiesDto.ObjectiveCapability capability = objectiveCapabilities.get(objective.type());
            if (capability == null || capability.getEngines() == null
                    || !capability.getEngines().contains(engine)) {
                unsupported.add("objective " + objective.type());
            }
        }
        return new ArrayList<>(unsupported);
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

    /**
     * Reads the production snapshot of the schedule site from APS.
     *
     * @throws BadRequestException when APS cannot answer: a schedule that includes production is never generated
     *                             from partial data
     */
    private ProductionModelDto requireProductionSnapshot(Schedule schedule) {
        if (productionClient == null) {
            throw new BadRequestException("The production data service (APS) is not configured.");
        }
        try {
            return productionClient.snapshot(schedule.getSite().getId());
        } catch (eu.isygoit.remote.aps.ApsUnavailableException exception) {
            log.warn("APS production snapshot unavailable for schedule {}", schedule.getId());
            throw new BadRequestException("The production data service (APS) is unavailable: "
                    + "production lines cannot be planned.");
        }
    }

    private PlanningRequestBuilder.BuildResult buildRequest(String tenant, Schedule schedule) {
        return buildRequest(tenant, schedule, null);
    }

    private PlanningRequestBuilder.BuildResult buildRequest(String tenant, Schedule schedule,
                                                            PlanningRequestBuilder.ReoptimizationScope scope) {
        ProductionModelDto productionModel = null;
        if (Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            productionModel = requireProductionSnapshot(schedule);
            schedule.setProductionDataVersion(productionModel.getDataVersion());
            schedule.setProductionGeneratedAt(java.time.Instant.now());
        }
        return buildRequest(tenant, schedule,
                assignments.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()), productionModel,
                eventsForSchedule(tenant, schedule), materialReservationsForSchedule(tenant, schedule), scope);
    }

    private PlanningRequestBuilder.BuildResult buildRequest(String tenant, Schedule schedule,
                                                              List<ScheduleAssignment> initialAssignments,
                                                              ProductionModelDto productionModel,
                                                              List<ProductionEvent> events,
                                                              List<ScheduleMaterialReservation> reservations) {
        return buildRequest(tenant, schedule, initialAssignments, productionModel, events, reservations, null);
    }

    private PlanningRequestBuilder.BuildResult buildRequest(String tenant, Schedule schedule,
                                                            List<ScheduleAssignment> initialAssignments,
                                                            ProductionModelDto productionModel,
                                                            List<ProductionEvent> events,
                                                            List<ScheduleMaterialReservation> reservations,
                                                            PlanningRequestBuilder.ReoptimizationScope scope) {
        List<Employee> tenantEmployees = employees.findByTenantIgnoreCase(tenant);
        List<CoverageRequirement> requirements = coverageRequirements.findByTenantIgnoreCase(tenant);
        if (productionModel != null) {
            schedule.setProductionMachineIds(new LinkedHashSet<>(
                    ProductionRequestBuilder.chainMachineIds(productionModel, schedule.getSite().getId())));
        }
        return requestBuilder.build(schedule, tenantEmployees, requirements,
                machineShiftRequirements.findByTenantIgnoreCase(tenant), teams.findByTenantIgnoreCase(tenant),
                availabilities.findByTenantIgnoreCase(tenant), availabilityBlocks.findByTenantIgnoreCase(tenant),
                leaveRequests.findByTenantIgnoreCase(tenant), contracts.findByTenantIgnoreCase(tenant),
                calendarEntries.findByTenantIgnoreCase(tenant), preferences.findByTenantIgnoreCase(tenant),
                initialAssignments, productionModel, events, reservations,
                machineUnavailabilitiesForSchedule(tenant, schedule), scope);
    }

    private ScheduleDto submitRollingWindow(String tenant, Schedule schedule, RollingPlanningWindow window) {
        var response = withFreshReference(schedule,
                () -> planJobs.submit(buildRollingRequest(tenant, schedule, window).request()));
        if (response == null || response.getBody() == null || response.getBody().getId() == null) {
            throw new IllegalStateException("Plan Core accepted no job identifier.");
        }
        schedule.setPlanJobId(response.getBody().getId());
        schedule.setRollingWindowIndex(window.number());
        schedule.setRollingWindowCount(window.total());
        recordCalculation(schedule, schedule.getPlanJobId(), "ROLLING_WINDOW",
                window.number() + " / " + window.total());
        schedule.setPlanJobStatus(response.getBody().getStatus() == null
                ? "CREATED" : response.getBody().getStatus().name());
        markJobSubmitted(schedule);
        schedule.setStatus(ScheduleStatus.GENERATING);
        return toDto(schedules.save(schedule), tenant);
    }

    private PlanningRequestBuilder.BuildResult buildRollingRequest(String tenant, Schedule schedule,
                                                                     RollingPlanningWindow window) {
        Schedule windowSchedule = new Schedule();
        BeanUtils.copyProperties(schedule, windowSchedule);
        windowSchedule.setStartDate(window.start());
        windowSchedule.setEndDate(window.end());

        List<ScheduleAssignment> windowAssignments = assignments
                .findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()).stream()
                .filter(value -> value.getWorkDate() != null && !value.getWorkDate().isBefore(window.start())
                        && !value.getWorkDate().isAfter(window.end()))
                .map(value -> {
                    ScheduleAssignment copy = new ScheduleAssignment();
                    BeanUtils.copyProperties(value, copy);
                    if (isRollingOverlapAssignment(window, value)) {
                        copy.setLocked(true);
                    }
                    return copy;
                }).toList();
        ProductionModelDto productionModel = null;
        if (Boolean.TRUE.equals(schedule.getIncludeProduction())) {
            ProductionModelDto snapshot = requireProductionSnapshot(schedule);
            if (schedule.getProductionDataVersion() != null
                    && !Objects.equals(schedule.getProductionDataVersion(), snapshot.getDataVersion())) {
                throw new BadRequestException("APS production data changed while rolling windows were being planned.");
            }
            schedule.setProductionDataVersion(snapshot.getDataVersion());
            schedule.setProductionGeneratedAt(Instant.now());
            productionModel = rollingProductionSnapshot(tenant, schedule, window, snapshot);
        }
        List<ScheduleMaterialReservation> reservations = materialReservationsForSchedule(tenant, windowSchedule)
                .stream().filter(value -> value.getReservationDate() == null
                        || !value.getReservationDate().isBefore(window.start())).toList();
        return buildRequest(tenant, windowSchedule, windowAssignments, productionModel,
                eventsForSchedule(tenant, windowSchedule), reservations);
    }

    private ProductionModelDto rollingProductionSnapshot(String tenant, Schedule schedule,
                                                          RollingPlanningWindow window,
                                                          ProductionModelDto snapshot) {
        ProductionModelDto rolling = new ProductionModelDto();
        BeanUtils.copyProperties(snapshot, rolling);
        rolling.setMaterials(snapshot.getMaterials() == null ? new ArrayList<>()
                : snapshot.getMaterials().stream().map(material -> {
                    MaterialDto copy = new MaterialDto();
                    BeanUtils.copyProperties(material, copy);
                    return copy;
                }).collect(Collectors.toCollection(ArrayList::new)));
        List<MachineShiftRequirement> shiftRequirements = machineShiftRequirements.findByTenantIgnoreCase(tenant);
        Map<Long, ShiftTemplate> shiftsById = shiftRequirements.stream()
                .filter(value -> value.getShiftTemplate() != null && value.getShiftTemplate().getId() != null)
                .collect(Collectors.toMap(value -> value.getShiftTemplate().getId(),
                        MachineShiftRequirement::getShiftTemplate, (left, right) -> left));
        ZoneId zone = schedule.getSite().getTimezone() == null ? ZoneId.of("UTC")
                : ZoneId.of(schedule.getSite().getTimezone());
        Map<Long, MaterialDto> materialsById = rolling.getMaterials().stream()
                .filter(Objects::nonNull).filter(value -> value.getId() != null)
                .collect(Collectors.toMap(MaterialDto::getId, value -> value,
                        (left, right) -> left));
        Map<Long, ProductionLineDto> linesById = rolling.getLines() == null ? Map.of()
                : rolling.getLines().stream().filter(Objects::nonNull).filter(value -> value.getId() != null)
                .collect(Collectors.toMap(ProductionLineDto::getId, value -> value,
                        (left, right) -> left));
        Map<Long, Long> openingStockUnits = new HashMap<>();
        for (MaterialDto material : rolling.getMaterials()) {
            long opening = ProductionRequestBuilder.stockUnits(material.getInitialStock() == null
                    ? BigDecimal.ZERO : material.getInitialStock());
            for (var delivery : snapshot.getDeliveries() == null ? List.<MaterialDeliveryDto>of()
                    : snapshot.getDeliveries()) {
                if (delivery == null || !Objects.equals(delivery.getMaterialId(), material.getId())
                        || delivery.getDeliveryDate() == null || delivery.getQuantity() == null
                        || delivery.getStatus() == null) {
                    continue;
                }
                Instant at = delivery.getDeliveryDate().atTime(
                                shiftsById.get(delivery.getShiftTemplateId()) == null
                                        ? java.time.LocalTime.MIDNIGHT
                                        : shiftsById.get(delivery.getShiftTemplateId()).getStartTime())
                        .atZone(zone).toInstant();
                if (delivery.getStatus() == MaterialDeliveryStatus.DELAYED) {
                    at = at.plusSeconds(Math.max(0, delivery.getDelayHours() == null
                            ? 0 : delivery.getDelayHours()) * 3600L);
                }
                // Before the schedule only received goods count; inside it, earlier windows expected them.
                if (at.isBefore(window.start().atStartOfDay(zone).toInstant())
                        && (delivery.getStatus() == MaterialDeliveryStatus.RECEIVED
                        || !at.isBefore(schedule.getStartDate().atStartOfDay(zone).toInstant()))) {
                    opening = Math.addExact(opening, ProductionRequestBuilder.stockUnits(delivery.getQuantity()));
                }
            }
            openingStockUnits.put(material.getId(), opening);
        }
        List<ScheduleLineRun> priorRuns = lineRuns == null ? List.of()
                : lineRuns.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()).stream()
                .filter(run -> run.getWorkDate() != null && run.getWorkDate().isBefore(window.start())).toList();
        for (ScheduleLineRun run : priorRuns) {
            ProductionLineDto line = linesById.get(run.getLineId());
            if (line == null) {
                continue;
            }
            for (var flow : line.getMaterialFlows() == null
                    ? List.<LineMaterialFlowDto>of() : line.getMaterialFlows()) {
                if (flow == null || flow.getMaterialId() == null || flow.getQuantityPerRun() == null
                        || flow.getDirection() == null) {
                    continue;
                }
                MaterialDto material = materialsById.get(flow.getMaterialId());
                long quantity = flow.getDirection() == LineMaterialDirection.INPUT
                        ? ProductionRequestBuilder.stockUnits(flow.getQuantityPerRun())
                        : ProductionRequestBuilder.netOutputUnits(flow.getQuantityPerRun(), line, material);
                if (flow.getDirection() != LineMaterialDirection.INPUT) {
                    long nominal = ProductionRequestBuilder.guaranteedQuantity(line);
                    long guaranteed = run.getGuaranteedQuantity() == null ? nominal
                            : Math.min(nominal, run.getGuaranteedQuantity());
                    quantity = ProductionRequestBuilder.outputUnits(quantity, line, guaranteed,
                            Math.max(1, nominal));
                }
                if (quantity <= 0) {
                    continue;
                }
                openingStockUnits.merge(flow.getMaterialId(),
                        flow.getDirection() == LineMaterialDirection.INPUT
                                ? -quantity : quantity, Math::addExact);
            }
        }
        rolling.getMaterials().forEach(material -> material.setInitialStock(
                BigDecimal.valueOf(openingStockUnits.getOrDefault(material.getId(), 0L), 4)));
        rolling.setDeliveries(snapshot.getDeliveries() == null ? new ArrayList<>()
                : snapshot.getDeliveries().stream().filter(Objects::nonNull)
                .filter(delivery -> delivery.getDeliveryDate() != null)
                .filter(delivery -> {
                    Instant at = delivery.getDeliveryDate().atTime(
                                    shiftsById.get(delivery.getShiftTemplateId()) == null
                                            ? java.time.LocalTime.MIDNIGHT
                                            : shiftsById.get(delivery.getShiftTemplateId()).getStartTime())
                            .atZone(zone).toInstant();
                    if (delivery.getStatus() == MaterialDeliveryStatus.DELAYED) {
                        at = at.plusSeconds(Math.max(0, delivery.getDelayHours() == null
                                ? 0 : delivery.getDelayHours()) * 3600L);
                    }
                    return !at.isBefore(window.start().atStartOfDay(zone).toInstant());
                }).collect(Collectors.toCollection(ArrayList::new)));
        rolling.setActuals(snapshot.getActuals() == null ? new ArrayList<>()
                : snapshot.getActuals().stream().filter(Objects::nonNull)
                .filter(actual -> actual.getWorkDate() != null && !actual.getWorkDate().isAfter(window.end()))
                .collect(Collectors.toCollection(ArrayList::new)));
        long syntheticId = Long.MIN_VALUE;
        Set<String> producedRunIds = ProductionRequestBuilder.producedRunIds(snapshot);
        for (ScheduleLineRun run : priorRuns) {
            if (run.getShiftTemplate() != null && producedRunIds.contains(ProductionTaskIds.runId(run.getLineId(),
                    run.getWorkDate(), run.getShiftTemplate().getId()))) {
                continue;
            }
            rolling.getActuals().add(ProductionActualDto.builder().id(syntheticId++)
                    .lineId(run.getLineId()).workDate(run.getWorkDate())
                    .shiftTemplateId(run.getShiftTemplate() == null ? null : run.getShiftTemplate().getId())
                    .shiftName(run.getShiftTemplate() == null ? null : run.getShiftTemplate().getName())
                    .producedQuantity(run.getPlannedQuantity()).scrapQuantity(0L).build());
        }
        return rolling;
    }

    private List<RollingPlanningWindow> rollingWindows(Schedule schedule) {
        return RollingPlanningWindow.split(schedule.getStartDate(), schedule.getEndDate(),
                planning.getRollingWindowDays(), planning.getRollingOverlapDays());
    }

    private static boolean isRollingGeneration(Schedule schedule) {
        return schedule.getRollingWindowCount() != null && schedule.getRollingWindowCount() > 1
                && schedule.getImportedJobIds() != null
                && schedule.getImportedJobIds().size() < schedule.getRollingWindowCount();
    }

    private RollingPlanningWindow currentRollingImportWindow(Schedule schedule) {
        if (!isRollingGeneration(schedule)) {
            return null;
        }
        List<RollingPlanningWindow> windows = rollingWindows(schedule);
        Integer index = schedule.getRollingWindowIndex();
        int expectedIndex = schedule.getImportedJobIds().size() + 1;
        if (index == null || index != expectedIndex || index < 1 || index > windows.size()) {
            throw new IllegalStateException("Rolling-window progress does not match the imported results.");
        }
        return windows.get(index - 1);
    }

    private static boolean isRollingOverlapAssignment(RollingPlanningWindow window,
                                                       ScheduleAssignment assignment) {
        return window != null && window.number() > 1 && assignment.getWorkDate() != null
                && !assignment.getWorkDate().isBefore(window.start())
                && !assignment.getWorkDate().isAfter(window.overlapEnd());
    }

    private record LineRunKey(Long lineId, LocalDate workDate, Long shiftTemplateId) {
        private static LineRunKey of(ScheduleLineRun run) {
            return new LineRunKey(run.getLineId(), run.getWorkDate(),
                    run.getShiftTemplate() == null ? null : run.getShiftTemplate().getId());
        }
    }

    private List<ScheduleLineRun> mergeRollingRuns(Schedule schedule, Long jobId,
                                                    RollingPlanningWindow window,
                                                    List<ScheduleLineRun> previousRuns,
                                                    List<ScheduleLineRun> windowRuns) {
        Map<LineRunKey, ScheduleLineRun> previousByKey = previousRuns.stream()
                .collect(Collectors.toMap(LineRunKey::of, value -> value, (first, ignored) -> first));
        Map<LineRunKey, ScheduleLineRun> currentByKey = windowRuns.stream()
                .collect(Collectors.toMap(LineRunKey::of, value -> value, (first, ignored) -> first));
        for (ScheduleLineRun previous : previousRuns) {
            if (previous.getWorkDate() != null && !previous.getWorkDate().isBefore(window.start())
                    && !previous.getWorkDate().isAfter(window.overlapEnd())) {
                ScheduleLineRun current = currentByKey.get(LineRunKey.of(previous));
                if (current == null || !Objects.equals(previous.getPlannedQuantity(), current.getPlannedQuantity())
                        || !Objects.equals(previous.getGuaranteedQuantity(), current.getGuaranteedQuantity())) {
                    throw importDivergence(schedule, jobId,
                            "Plan Core changed or omitted a production run in the rolling-window overlap.");
                }
            }
        }
        List<ScheduleLineRun> merged = new ArrayList<>(previousRuns);
        for (ScheduleLineRun current : windowRuns) {
            ScheduleLineRun previous = previousByKey.get(LineRunKey.of(current));
            if (previous == null) {
                merged.add(current);
            } else if (!Objects.equals(previous.getPlannedQuantity(), current.getPlannedQuantity())
                    || !Objects.equals(previous.getGuaranteedQuantity(), current.getGuaranteedQuantity())) {
                throw importDivergence(schedule, jobId,
                        "Plan Core changed a production run that was already imported.");
            }
        }
        return merged;
    }

    private void clearPartialRollingResults(String tenant, Schedule schedule) {
        assignments.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        if (lineRuns != null) {
            lineRuns.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        }
        if (orderAllocations != null) {
            orderAllocations.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        }
        if (scheduleProductionLineSnapshotRepository != null) {
            scheduleProductionLineSnapshotRepository.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        }
        if (scheduleProductionActualSnapshotRepository != null) {
            scheduleProductionActualSnapshotRepository.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        }
        schedule.setProductionDataVersion(null);
        schedule.setProductionGeneratedAt(null);
        findings.deleteByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId());
        if (schedule.getImportedJobIds() != null) {
            schedule.getImportedJobIds().clear();
        }
        if (schedule.getScenarioJobIds() != null) {
            schedule.getScenarioJobIds().clear();
        }
    }

    private static void clearRollingProgress(Schedule schedule) {
        schedule.setRollingWindowIndex(null);
        schedule.setRollingWindowCount(null);
    }

    private List<MachineUnavailability> machineUnavailabilitiesForSchedule(String tenant, Schedule schedule) {
       if (machineUnavailabilities == null || schedule.getSite() == null) {
           return List.of();
       }
       Long siteId = schedule.getSite().getId();
       return machineUnavailabilities.findByTenantIgnoreCaseOrderByStartsAtAsc(tenant).stream()
               .filter(value -> value.getMachine() != null && value.getMachine().getSite() != null
                       && Objects.equals(value.getMachine().getSite().getId(), siteId))
               .toList();
    }

    private List<ScheduleMaterialReservation> materialReservationsForSchedule(String tenant, Schedule schedule) {
        return scheduleMaterialReservations == null ? List.of()
                : scheduleMaterialReservations.findByTenantIgnoreCaseAndScheduleIdOrderByReservationDateAsc(
                tenant, schedule.getId());
    }

    private List<ProductionEvent> eventsForSchedule(String tenant, Schedule schedule) {
        return productionEvents == null ? List.of()
                : productionEvents.findByTenantIgnoreCaseAndScheduleIdOrderByOccurredAtDesc(
                tenant, schedule.getId());
    }

    private String safeCoreMessage(ValidationReportDto.Issue issue) {
        if (issue.getMessage() != null && !issue.getMessage().isBlank()) {
            return issue.getMessage();
        }
        return warningMessage(Objects.toString(issue.getCode(), ""));
    }

    private String warningMessage(String code) {
        return switch (code) {
            case "ENGINE_NOT_SUPPORTED" ->
                    "@schedule.finding.planCore.engineNotSupported.message";
            case "SHIFT_PAUSE_NOT_MODELED" ->
                    "@schedule.finding.planCore.shiftPauseNotModeled.message";
            case "NO_AVAILABLE_EMPLOYEE" ->
                    "@schedule.finding.planCore.noAvailableEmployee.message";
            case "NO_QUALIFIED_EMPLOYEE" ->
                    "@schedule.finding.planCore.noQualifiedEmployee.message";
            case "NO_TEAM_AVAILABLE" ->
                    "@schedule.finding.planCore.noTeamAvailable.message";
            case "NO_QUALIFIED_MACHINE_OPERATOR" ->
                    "@schedule.finding.planCore.noQualifiedMachineOperator.message";
            case "LOCKED_MACHINE_ASSIGNMENT_REFERENCE_MISSING" ->
                    "@schedule.finding.planCore.lockedMachineAssignmentReferenceMissing.message";
            case "MACHINE_ENGINE_UNSUPPORTED" ->
                    "@schedule.finding.planCore.machineEngineUnsupported.message";
            case "WORKFORCE_OBJECTIVES_REQUIRE_CP_SAT" ->
                    "@schedule.finding.planCore.workforceObjectivesRequireCpSat.message";
            case "MACHINE_SHIFT_UNAVAILABLE" ->
                    "@schedule.finding.planCore.machineShiftUnavailable.message";
            case "MACHINE_UNAVAILABLE_DURING_SHIFT" ->
                    "@schedule.finding.planCore.machineUnavailableDuringShift.message";
            case "SHIFT_TIME_NOT_REPRESENTABLE" ->
                    "@schedule.finding.planCore.shiftTimeNotRepresentable.message";
            case "UNSUPPORTED_WORKFORCE_RULE" ->
                    "@schedule.finding.planCore.unsupportedWorkforceRule.message";
            case "CONTRACT_MINIMUM_NOT_MODELED" ->
                    "@schedule.finding.planCore.contractMinimumNotModeled.message";
            case "CONTRACT_MAX_PERIOD_VARIATION_UNSUPPORTED" ->
                    "@schedule.finding.planCore.contractMaxPeriodVariationUnsupported.message";
            case "CONTRACT_LIMIT_PERIOD_UNSUPPORTED" ->
                    "@schedule.finding.planCore.contractLimitPeriodUnsupported.message";
            case "NO_GENERATABLE_TASKS" ->
                    "@schedule.finding.planCore.noGeneratableTasks.message";
            case "LINE_WITHOUT_DEMAND" ->
                    "@schedule.production.finding.lineWithoutDemand.message";
            case "LINE_ZERO_OUTPUT" -> "@schedule.production.finding.lineZeroOutput.message";
            case "LINE_WITHOUT_MACHINE_NEED" ->
                    "@schedule.production.finding.lineWithoutMachineNeed.message";
            case "LINE_SHIFT_NOT_OPERABLE" -> "@schedule.production.finding.lineShiftNotOperable.message";
            case "LINE_NO_QUALIFIED_OPERATOR" ->
                    "@schedule.production.explanation.noQualifiedStaff.message";
            case "LINE_NO_QUALIFIED_SUPERVISOR" ->
                    "@schedule.production.finding.lineNoQualifiedSupervisor.message";
            case "MACHINE_WITHOUT_OPERATOR_PROFILE" ->
                    "@schedule.production.finding.machineWithoutOperatorProfile.message";
            case "ALTERNATIVE_MACHINES_PROFILE_MISMATCH" ->
                    "@schedule.production.finding.alternativeMachinesProfileMismatch.message";
            case "PRODUCTION_REFERENCE_BROKEN" ->
                    "@schedule.production.finding.referenceBroken.message";
            case "HORIZON_TOO_LONG" -> "@schedule.production.finding.horizonTooLong.message";
            case "QUANTITY_DEPENDENCY_MATERIAL_MISSING" ->
                    "@schedule.production.finding.quantityDependencyMaterialMissing.message";
            case "DEPENDENCY_ON_INACTIVE_LINE" ->
                    "@schedule.production.finding.dependencyOnInactiveLine.message";
            case "TARGET_UNREACHABLE" -> "@schedule.production.finding.targetUnreachable.message";
            case "SHARED_MATERIAL_WITHOUT_RESERVATION" ->
                    "@schedule.production.finding.sharedMaterialWithoutReservation.message";
            case "CONTRACT_MAX_NOT_REPRESENTABLE" ->
                    "@schedule.finding.planCore.contractMaxNotRepresentable.message";
            default -> "@schedule.finding.planCore.planningInputRequiresReview.message";
        };
    }

    /** Codes describing a need that cannot be covered; tolerated when the schedule allows uncovered needs. */
    private static final Set<String> UNCOVERED_PLANNING_CODES = Set.of("NO_QUALIFIED_EMPLOYEE",
            "NO_AVAILABLE_EMPLOYEE", "NO_TEAM_AVAILABLE", "NO_QUALIFIED_MACHINE_OPERATOR");
    private static final Set<String> UNCOVERED_VERIFIER_CODES = Set.of("MACHINE_COVERAGE_NOT_MET",
            "MINIMUM_COVERAGE_NOT_MET");

    private boolean allowsUncoveredNeeds(Schedule schedule) {
        return schedule != null && Boolean.TRUE.equals(schedule.getAllowUncoveredNeeds());
    }

    /** Violations that must still block when uncovered needs are allowed. */
    private List<ScheduleVerifier.Violation> blockingViolations(Schedule schedule,
                                                                 List<ScheduleVerifier.Violation> violations) {
        boolean gapsBlock = schedule != null && schedule.getBreakCoveragePolicy() == BreakCoveragePolicy.REPORT_BLOCKING;
        return violations.stream()
                .filter(value -> gapsBlock || !ScheduleVerifier.BREAK_COVERAGE_GAP.equals(value.code()))
                .filter(value -> planning.isContractMinimumHoursStrict()
                        || !"CONTRACT_MIN_HOURS_NOT_MET".equals(value.code()))
                .filter(value -> !allowsUncoveredNeeds(schedule) || !UNCOVERED_VERIFIER_CODES.contains(value.code()))
                .toList();
    }

    /** Break coverage gaps never stop an import or a manual edit; at most they stop the validation (REPORT_BLOCKING). */
    private List<ScheduleVerifier.Violation> withoutBreakGaps(List<ScheduleVerifier.Violation> violations) {
        return violations.stream().filter(value -> !ScheduleVerifier.BREAK_COVERAGE_GAP.equals(value.code())).toList();
    }

    private ScheduleFindingSeverity planningFindingSeverity(String code, Schedule schedule) {
        if (UNCOVERED_PLANNING_CODES.contains(code) && allowsUncoveredNeeds(schedule)) {
            return ScheduleFindingSeverity.WARNING;
        }
        if (code.equals("NO_QUALIFIED_EMPLOYEE") || code.equals("NO_AVAILABLE_EMPLOYEE")
                || code.equals("NO_TEAM_AVAILABLE") || code.equals("NO_QUALIFIED_MACHINE_OPERATOR")
                || code.equals("MACHINE_ENGINE_UNSUPPORTED")
                || code.equals("WORKFORCE_OBJECTIVES_REQUIRE_CP_SAT")
                || code.equals("LOCKED_MACHINE_ASSIGNMENT_REFERENCE_MISSING")
                || code.equals("MACHINE_SHIFT_UNAVAILABLE") || code.equals("MACHINE_REQUIREMENT_REFERENCE_MISSING")
                || code.equals("UNSUPPORTED_WORKFORCE_RULE")
                || code.equals("ALTERNATIVE_MACHINES_PROFILE_MISMATCH")
                || code.equals("QUANTITY_DEPENDENCY_MATERIAL_MISSING")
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

    private Schedule requireScheduleForUpdate(String tenant, Long id) {
        return schedules.findForUpdate(tenant, id)
                .orElseThrow(() -> new ObjectNotFoundException("Schedule not found."));
    }

    private LocalDate later(LocalDate left, LocalDate right) {
        return left.isAfter(right) ? left : right;
    }

    private LocalDate earlier(LocalDate left, LocalDate right) {
        return left.isBefore(right) ? left : right;
    }

    private boolean isClosed(LocalDate date, Schedule schedule, List<WorkforceCalendarEntry> entries) {
        return entries.stream().anyMatch(value -> Boolean.TRUE.equals(value.getExcludeFromPlanning())
                && (value.getSite() == null || Objects.equals(value.getSite().getId(), schedule.getSite().getId()))
                && value.getType() == CalendarEntryType.CLOSURE
                && value.getStartDate() != null && value.getEndDate() != null
                && !date.isBefore(value.getStartDate()) && !date.isAfter(value.getEndDate()));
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
                                value.getEmployee().getLastName(),
                                value.getPosition() == null ? null : value.getPosition().getId(),
                                value.getPosition() == null ? null : value.getPosition().getName(),
                                value.getShiftTemplate().getId(), value.getShiftTemplate().getName(),
                                value.getMachine() == null ? null : value.getMachine().getId(),
                                value.getMachine() == null ? null : value.getMachine().getCode(),
                                value.getMachine() == null ? null : value.getMachine().getName(),
                                value.getTeam() == null ? null : value.getTeam().getId(),
                                value.getTeam() == null ? null : value.getTeam().getCode(),
                                value.getTeam() == null ? null : value.getTeam().getName(),
                                value.getWorkDate(), value.getStartAt(),
                                value.getEndAt(), Math.max(0, Math.toIntExact(ChronoUnit.MINUTES.between(
                                        value.getStartAt(), value.getEndAt()))
                                        - Objects.requireNonNullElse(value.getShiftTemplate().getPauseMinutes(), 0)),
                                Boolean.TRUE.equals(value.getLocked()),
                                value.getOrigin() == null ? ScheduleAssignmentOrigin.SOLVER : value.getOrigin(),
                                assignmentBreaks(value, schedule)))
                        .toList();
        FindingObjectLabeler.Catalog labelCatalog = findingCatalog(tenant, schedule, scheduleFindings);
        List<ScheduleFindingDto> findingDtos = scheduleFindings.stream()
                .map(value -> new ScheduleFindingDto(value.getCode(), value.getSeverity(), value.getMessage(),
                        value.getObjectType(), value.getObjectId(),
                        FindingObjectLabeler.label(value.getObjectType(), value.getObjectId(), labelCatalog)))
                .toList();
        List<ScheduleLineRunDto> productionRunDtos = lineRuns == null ? List.of()
                : lineRuns.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()).stream()
                .sorted(Comparator.comparing(ScheduleLineRun::getWorkDate)
                        .thenComparing(ScheduleLineRun::getLineName, Comparator.nullsLast(String::compareTo))
                        .thenComparing(value -> value.getShiftTemplate().getName(),
                                Comparator.nullsLast(String::compareTo)))
                .map(value -> new ScheduleLineRunDto(value.getLineId(), value.getLineCode(), value.getLineName(),
                        value.getWorkDate(), value.getShiftTemplate().getId(), value.getShiftTemplate().getName(),
                        value.getGuaranteedQuantity(), value.getPlannedQuantity()))
                .toList();
        List<ScheduleOrderAllocationDto> productionOrderAllocationDtos = orderAllocations == null ? List.of()
                : orderAllocations.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()).stream()
                .sorted(Comparator.comparing(ScheduleOrderAllocation::getDueDate)
                        .thenComparingInt(value -> productionPriorityRank(value.getPriority()))
                        .thenComparing(ScheduleOrderAllocation::getOrderId))
                .map(value -> new ScheduleOrderAllocationDto(value.getOrderId(), value.getOrderCode(),
                        value.getOrderReference(), value.getProjectId(), value.getProjectName(), value.getLineId(),
                        value.getLineCode(), value.getLineName(), value.getPriority(), value.getSplitAllowed(),
                        value.getMinLotSize(), value.getRequestedQuantity(), value.getPlannedQuantity(),
                        value.getDueDate(), value.getPlannedFinishDate(), value.getLateDays()))
                .toList();
        Map<Long, String> productionLineNames = scheduleProductionLineSnapshotRepository == null ? Map.of()
                : scheduleProductionLineSnapshotRepository
                .findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()).stream()
                .collect(Collectors.toMap(ScheduleProductionLineSnapshot::getLineId,
                        ScheduleProductionLineSnapshot::getLineName, (left, right) -> left));
        List<ScheduleProductionActualDto> productionActualDtos =
                scheduleProductionActualSnapshotRepository == null ? List.of()
                        : scheduleProductionActualSnapshotRepository
                        .findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()).stream()
                        .sorted(Comparator.comparing(ScheduleProductionActualSnapshot::getWorkDate)
                                .thenComparing(ScheduleProductionActualSnapshot::getShiftTemplateId))
                        .map(value -> new ScheduleProductionActualDto(value.getActualId(), value.getLineId(),
                                productionLineNames.get(value.getLineId()), value.getWorkDate(),
                                value.getShiftTemplateId(), value.getShiftName(), value.getProducedQuantity(),
                                value.getScrapQuantity()))
                        .toList();
        return new ScheduleDto(schedule.getId(), schedule.getCode(), schedule.getSite().getId(),
                schedule.getSite().getName(), schedule.getRuleSet().getId(), schedule.getRuleSet().getName(),
                schedule.getStartDate(), schedule.getEndDate(), schedule.getStatus(), schedule.getEngine(),
                schedule.getMaxTimeSeconds(), schedule.getSeed(), schedule.getPlanJobId(),
                schedule.getPlanJobStatus(), findingDtos, assignmentDtos,
                schedule.getScenarioJobIds() == null ? List.of()
                        : schedule.getScenarioJobIds().stream().sorted().toList(),
                Boolean.TRUE.equals(schedule.getAllowUncoveredNeeds()), schedule.getSite().getTimezone(),
                schedule.getBreakLoadMode(), schedule.getBreakCoveragePolicy(),
                schedule.getBreakStaggerWindowMinutes(), schedule.getBreakMinPresentPercent(),
                Boolean.TRUE.equals(schedule.getIncludeProduction()), productionRunDtos,
                productionOrderAllocationDtos, productionActualDtos,
                schedule.getOptimizationProfile() == null ? null : schedule.getOptimizationProfile().getId(),
                schedule.getOptimizationProfile() == null ? null : schedule.getOptimizationProfile().getName(),
                rollingWindowsEnabled(schedule), schedule.getRollingWindowIndex(), schedule.getRollingWindowCount(),
                schedule.getPlanJobSubmittedAt(), schedule.getPlanJobCompletedAt());
    }

    private boolean rollingWindowsEnabled(Schedule schedule) {
        return Boolean.TRUE.equals(schedule.getRollingWindowsEnabled())
                || scheduleDays(schedule.getStartDate(), schedule.getEndDate()) > planning.getMaxHorizonDaysWithoutWindows();
    }

    private static long scheduleDays(LocalDate start, LocalDate end) {
        return start == null || end == null || end.isBefore(start) ? 0
                : ChronoUnit.DAYS.between(start, end) + 1;
    }

    private List<ScheduleProductionLineSnapshot> snapshotProductionLines(
            String tenant, Schedule schedule, ProductionModelDto model) {
        return (List<ScheduleProductionLineSnapshot>) model.getLines().stream().filter(line -> line.getId() != null)
                .map(line -> ScheduleProductionLineSnapshot.builder()
                        .tenant(tenant).schedule(schedule).lineId(line.getId()).lineCode(line.getCode())
                        .lineName(line.getName()).outputLabel(line.getOutputLabel()).unit(line.getUnit())
                        .projectId(line.getProject() == null ? null : line.getProject().getId())
                        .projectName(line.getProject() == null ? null : line.getProject().getName())
                        .targetQuantity(line.getTargetQuantity())
                        .targetPeriod(line.getTargetPeriod() == null ? null : line.getTargetPeriod().name())
                        .build())
                .toList();
    }

    private List<ScheduleProductionActualSnapshot> snapshotProductionActuals(
            String tenant, Schedule schedule, ProductionModelDto model) {
        if (model.getActuals() == null) {
            return List.of();
        }
        return (List<ScheduleProductionActualSnapshot>) model.getActuals().stream()
                .filter(actual -> actual.getId() != null && actual.getLineId() != null
                        && actual.getWorkDate() != null && actual.getShiftTemplateId() != null)
                .map(actual -> ScheduleProductionActualSnapshot.builder()
                        .tenant(tenant).schedule(schedule).actualId(actual.getId()).lineId(actual.getLineId())
                        .workDate(actual.getWorkDate()).shiftTemplateId(actual.getShiftTemplateId())
                        .shiftName(actual.getShiftName())
                        .producedQuantity(Objects.requireNonNullElse(actual.getProducedQuantity(), 0L))
                        .scrapQuantity(Objects.requireNonNullElse(actual.getScrapQuantity(), 0L))
                        .build())
                .toList();
    }

    private ProductionOutcomeCalculator.Outcome calculateProductionOutcome(String tenant, Schedule schedule) {
        if (scheduleProductionLineSnapshotRepository == null || lineRuns == null || orderAllocations == null) {
            throw new IllegalStateException("Production outcome persistence is not configured.");
        }
        return ProductionOutcomeCalculator.calculate(schedule,
                scheduleProductionLineSnapshotRepository.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()),
                lineRuns.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()),
                orderAllocations.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId()),
                scheduleProductionActualSnapshotRepository == null ? List.of()
                        : scheduleProductionActualSnapshotRepository.findByTenantIgnoreCaseAndScheduleId(
                        tenant, schedule.getId()));
    }

    private static String actualShiftKey(LocalDate workDate, Long shiftTemplateId) {
        return workDate + ":" + shiftTemplateId;
    }

    private void replaceProductionOutcomeFindings(String tenant, Schedule schedule,
                                                   List<ProductionOutcomeCalculator.FindingDraft> drafts) {
        List<ScheduleFinding> previous = findings.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId())
                .stream().filter(value -> PRODUCTION_OUTCOME_FINDING_CODES.contains(value.getCode())).toList();
        if (!previous.isEmpty()) {
            findings.deleteAll(previous);
            findings.flush();
        }
        findings.saveAll(drafts.stream()
                .map(value -> finding(tenant, schedule, value.code(), value.severity(), value.message(),
                        value.objectType(), value.objectId()))
                .toList());
    }

    /** Adds what is missing to the findings of a schedule whose production calculation gave no result. */
    private void explainFailedProduction(String tenant, Schedule schedule, String status) {
        if (!Boolean.TRUE.equals(schedule.getIncludeProduction()) || productionClient == null) {
            return;
        }
        ProductionModelDto model;
        try {
            model = productionClient.snapshot(schedule.getSite().getId());
        } catch (RuntimeException exception) {
            log.warn("Failure of schedule {} not explained: {}", schedule.getId(), exception.getMessage());
            return;
        }
        List<Employee> siteEmployees = employees.findByTenantIgnoreCase(tenant).stream()
                .filter(employee -> employee.getSite() != null
                        && Objects.equals(employee.getSite().getId(), schedule.getSite().getId()))
                .toList();
        replaceProductionDiagnosticFindings(tenant, schedule, ProductionResultDiagnostics.failure(schedule, status,
                model, machineShiftRequirements.findByTenantIgnoreCase(tenant), siteEmployees));
    }

    private void replaceProductionDiagnosticFindings(String tenant, Schedule schedule,
                                                     List<ProductionOutcomeCalculator.FindingDraft> drafts) {
        List<ScheduleFinding> previous = findings.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId())
                .stream().filter(value -> ProductionResultDiagnostics.CODES.contains(value.getCode())).toList();
        if (!previous.isEmpty()) {
            findings.deleteAll(previous);
            findings.flush();
        }
        findings.saveAll(drafts.stream()
                .map(value -> finding(tenant, schedule, value.code(), value.severity(), value.message(),
                        value.objectType(), value.objectId()))
                .toList());
    }

    private int productionPriorityRank(String priority) {
        if (priority == null) {
            return Integer.MAX_VALUE;
        }
        return switch (priority) {
            case "CRITICAL" -> 0;
            case "HIGH" -> 1;
            case "NORMAL" -> 2;
            case "LOW" -> 3;
            default -> Integer.MAX_VALUE;
        };
    }

    /** The shift's breaks resolved on the assignment's start (for display, e.g. hatching on the Gantt bars). */
    private List<ScheduleAssignmentBreakDto> assignmentBreaks(ScheduleAssignment assignment, Schedule schedule) {
        if (assignment.getShiftTemplate() == null || assignment.getStartAt() == null) {
            return List.of();
        }
        // A legacy pause duration has no position: it is only drawn when breaks are modelled.
        boolean modelled = schedule.getBreakLoadMode() != BreakLoadMode.IGNORE
                || schedule.getBreakCoveragePolicy() != BreakCoveragePolicy.MACHINE_STOPS;
        int offset = assignment.getBreakOffsetMinutes() == null ? 0 : assignment.getBreakOffsetMinutes();
        return (modelled ? ShiftBreakRules.effectiveSpans(assignment.getShiftTemplate())
                : ShiftBreakRules.spans(assignment.getShiftTemplate())).stream()
                .map(span -> new ScheduleAssignmentBreakDto(
                        assignment.getStartAt().plus(span.offsetMinutes() + offset, ChronoUnit.MINUTES),
                        assignment.getStartAt().plus(span.offsetMinutes() + offset + span.durationMinutes(),
                                ChronoUnit.MINUTES)))
                .toList();
    }

    /**
     * Level 3 STAGGER: moves the breaks of the operators of each machine shift so that enough operators stay at the
     * machine. Deterministic (operators ordered by employee id); only the break offset changes, never the shift.
     */
    private void staggerBreaks(Schedule schedule, List<ScheduleAssignment> candidates) {
        Map<String, List<ScheduleAssignment>> groups = new TreeMap<>();
        for (ScheduleAssignment assignment : candidates) {
            if (assignment.getSourceTaskId() == null || assignment.getShiftTemplate() == null
                    || assignment.getStartAt() == null || assignment.getEndAt() == null
                    || assignment.getEmployee() == null) {
                continue;
            }
            Matcher parsed = MACHINE_TASK_ID.matcher(assignment.getSourceTaskId());
            if (parsed.matches()) {
                groups.computeIfAbsent(parsed.group(1) + ":" + parsed.group(2), key -> new ArrayList<>())
                        .add(assignment);
            }
        }
        int window = schedule.getBreakStaggerWindowMinutes() == null
                ? planning.getDefaultBreakStaggerWindowMinutes() : schedule.getBreakStaggerWindowMinutes();
        int percent = schedule.getBreakMinPresentPercent() == null
                ? planning.getDefaultBreakMinPresentPercent() : schedule.getBreakMinPresentPercent();
        groups.values().forEach(group -> {
            group.sort(Comparator.comparing(value -> value.getEmployee().getId(),
                    Comparator.nullsLast(Comparator.naturalOrder())));
            ScheduleAssignment first = group.get(0);
            int gross = Math.toIntExact(ChronoUnit.MINUTES.between(first.getStartAt(), first.getEndAt()));
            List<Integer> offsets = BreakCoverage.staggerOffsets(
                    ShiftBreakRules.effectiveSpans(first.getShiftTemplate()), gross, group.size(), window, percent);
            for (int i = 0; i < group.size(); i++) {
                group.get(i).setBreakOffsetMinutes(offsets.get(i));
            }
        });
    }

    /** Loads only the names needed to label the objects the findings refer to. */
    private FindingObjectLabeler.Catalog findingCatalog(String tenant, Schedule schedule,
                                                        List<ScheduleFinding> scheduleFindings) {
        Set<String> types = scheduleFindings.stream().map(ScheduleFinding::getObjectType).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, String> machineRequirementNames = new HashMap<>();
        Map<Long, String> machineNames = new HashMap<>();
        if (types.contains("MachineShiftRequirement") || types.contains("Machine")) {
            for (MachineShiftRequirement requirement : machineShiftRequirements.findByTenantIgnoreCase(tenant)) {
                String machine = requirement.getMachine() == null ? null : requirement.getMachine().getName();
                String shift = requirement.getShiftTemplate() == null ? null : requirement.getShiftTemplate().getName();
                if (requirement.getId() != null) {
                    machineRequirementNames.put(requirement.getId(), joinLabel(machine, shift));
                }
                if (requirement.getMachine() != null && requirement.getMachine().getId() != null) {
                    machineNames.put(requirement.getMachine().getId(), machine);
                }
            }
        }
        Map<Long, String> coverageNames = new HashMap<>();
        if (types.contains("CoverageRequirement")) {
            for (CoverageRequirement requirement : coverageRequirements.findByTenantIgnoreCase(tenant)) {
                if (requirement.getId() != null) {
                    coverageNames.put(requirement.getId(), joinLabel(
                            requirement.getPosition() == null ? null : requirement.getPosition().getName(),
                            requirement.getShiftTemplate() == null ? null : requirement.getShiftTemplate().getName()));
                }
            }
        }
        Map<Long, String> employeeNames = new HashMap<>();
        if (types.contains("Employee") || types.contains("ScheduleAssignment")) {
            for (Employee employee : employees.findByTenantIgnoreCase(tenant)) {
                if (employee.getId() != null) {
                    employeeNames.put(employee.getId(), employeeLabel(employee));
                }
            }
        }
        Map<Long, String> contractNames = new HashMap<>();
        if (types.contains("EmployeeContract")) {
            for (EmployeeContract contract : contracts.findByTenantIgnoreCase(tenant)) {
                if (contract.getId() != null) {
                    contractNames.put(contract.getId(), joinLabel(contract.getCode(),
                            contract.getEmployee() == null ? null : employeeLabel(contract.getEmployee())));
                }
            }
        }
        Map<Long, String> assignmentNames = new HashMap<>();
        if (types.contains("ScheduleAssignment")) {
            for (ScheduleAssignment assignment : assignments.findByTenantIgnoreCaseAndScheduleId(
                    tenant, schedule.getId())) {
                if (assignment.getId() != null) {
                    assignmentNames.put(assignment.getId(), joinLabel(
                            assignment.getEmployee() == null ? null : employeeLabel(assignment.getEmployee()),
                            Objects.toString(assignment.getWorkDate(), null),
                            assignment.getShiftTemplate() == null ? null : assignment.getShiftTemplate().getName()));
                }
            }
        }
        Map<Long, String> productionLineNames = new HashMap<>();
        if (types.contains("ProductionLine") && scheduleProductionLineSnapshotRepository != null) {
            scheduleProductionLineSnapshotRepository.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId())
                    .forEach(line -> productionLineNames.put(line.getLineId(),
                            joinLabel(line.getLineCode(), line.getLineName(), line.getOutputLabel())));
        }
        Map<Long, String> productionOrderNames = new HashMap<>();
        if (types.contains("ProductionOrder") && orderAllocations != null) {
            orderAllocations.findByTenantIgnoreCaseAndScheduleId(tenant, schedule.getId())
                    .forEach(order -> productionOrderNames.put(order.getOrderId(),
                            joinLabel(order.getOrderReference(), order.getOrderCode(), order.getLineName())));
        }
        return new FindingObjectLabeler.Catalog(machineRequirementNames, coverageNames, employeeNames,
                machineNames, contractNames, assignmentNames,
                schedule.getId() == null ? Map.of() : Map.of(schedule.getId(), Objects.toString(schedule.getCode(), "")),
                productionLineNames, productionOrderNames);
    }


    private String joinLabel(String... parts) {
        return Arrays.stream(parts).filter(value -> value != null && !value.isBlank())
                .collect(Collectors.joining(" · "));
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
