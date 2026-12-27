package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.BreakCoveragePolicy;
import eu.isygoit.enums.BreakLoadMode;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.*;

import lombok.*;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE,
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_SCHEDULE_TENANT_CODE,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_CODE}),
        indexes = @Index(name = SchemaIndexConstantName.IDX_SCHEDULE_TENANT_SITE_PERIOD,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SITE_ID + "," + SchemaColumnConstantName.C_START_DATE + "," + SchemaColumnConstantName.C_END_DATE))
public class Schedule extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {
    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_WORKFORCE_SCHEDULE, sequenceName = SchemaSequenceConstantName.SEQ_WORKFORCE_SCHEDULE,
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_WORKFORCE_SCHEDULE)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @Column(name = SchemaColumnConstantName.C_CODE, nullable = false, updatable = false,
            length = SchemaConstantSize.CODE)
    @Criteria
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SITE_ID, nullable = false)
    private Site site;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_RULE_SET_ID, nullable = false)
    private RuleSet ruleSet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = SchemaColumnConstantName.C_OPTIMIZATION_PROFILE_ID)
    private OptimizationProfile optimizationProfile;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_START_DATE, nullable = false)
    private LocalDate startDate;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_END_DATE, nullable = false)
    private LocalDate endDate;

    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_STATUS, nullable = false, length = 20)
    @ColumnDefault("'DRAFT'")
    @Builder.Default
    private ScheduleStatus status = ScheduleStatus.DRAFT;

    /**
     * When true, machine/position needs that cannot be covered are reported as warnings instead of
     * blocking generation, import and validation.
     */
    @Column(name = SchemaColumnConstantName.C_ALLOW_UNCOVERED_NEEDS, nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean allowUncoveredNeeds = false;

    /**
     * When true, the production lines of the site (APS service) are planned together with the staff; when false the
     * schedule is built exactly as before.
     */
    @Criteria
    @Column(name = SchemaColumnConstantName.C_INCLUDE_PRODUCTION, nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean includeProduction = false;

    /** Enables sequential 7-day planning windows with a 2-day overlap. */
    @Column(name = SchemaColumnConstantName.C_ROLLING_WINDOWS_ENABLED, nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean rollingWindowsEnabled = false;

    @Column(name = SchemaColumnConstantName.C_ROLLING_WINDOW_INDEX)
    private Integer rollingWindowIndex;

    @Column(name = SchemaColumnConstantName.C_ROLLING_WINDOW_COUNT)
    private Integer rollingWindowCount;

    /** How shift breaks count in the solver hour limits and fairness (levels 1 and 2). */
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_BREAK_LOAD_MODE, nullable = false, length = 30)
    @ColumnDefault("'IGNORE'")
    @Builder.Default
    private BreakLoadMode breakLoadMode = BreakLoadMode.IGNORE;

    /** What happens to machine coverage during breaks (level 3). */
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_BREAK_COVERAGE_POLICY, nullable = false, length = 30)
    @ColumnDefault("'MACHINE_STOPS'")
    @Builder.Default
    private BreakCoveragePolicy breakCoveragePolicy = BreakCoveragePolicy.MACHINE_STOPS;

    /** Half-width in minutes of the window in which a break can be moved when staggering (STAGGER policy). */
    @Column(name = SchemaColumnConstantName.C_BREAK_STAGGER_WINDOW_MINUTES, nullable = false)
    @ColumnDefault("30")
    @Builder.Default
    private Integer breakStaggerWindowMinutes = 30;

    /** Minimum share (percent) of a machine's operators that must stay present during breaks (REPORT_* and STAGGER). */
    @Column(name = SchemaColumnConstantName.C_BREAK_MIN_PRESENT_PERCENT, nullable = false)
    @ColumnDefault("50")
    @Builder.Default
    private Integer breakMinPresentPercent = 50;

    @Column(name = SchemaColumnConstantName.C_ENGINE, length = 30, nullable = false)
    @ColumnDefault("'cp_sat'")
    @Builder.Default
    private String engine = "cp_sat";

    @Column(name = SchemaColumnConstantName.C_MAX_TIME_SECONDS, nullable = false)
    @ColumnDefault("30")
    @Builder.Default
    private Integer maxTimeSeconds = 30;

    @Column(name = SchemaColumnConstantName.C_SEED, nullable = false)
    @ColumnDefault("0")
    @Builder.Default
    private Long seed = 0L;

    /** Plan Core worker threads (1..32); plan-service still caps them (cpsat.worker-cap, limits.max-workers). */
    @Column(name = SchemaColumnConstantName.C_SOLVER_NUM_WORKERS, nullable = false)
    @ColumnDefault("8")
    @Builder.Default
    private Integer solverNumWorkers = 8;

    /** Reproducible run: bounded by deterministic time instead of wall-clock time, so large models can stop early. */
    @Column(name = SchemaColumnConstantName.C_SOLVER_DETERMINISTIC, nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean solverDeterministic = false;

    /** FAST_FEASIBLE, BALANCED or OPTIMAL_QUALITY. */
    @Column(name = SchemaColumnConstantName.C_SOLVER_PROFILE, length = 24, nullable = false)
    @ColumnDefault("'BALANCED'")
    @Builder.Default
    private String solverProfile = "BALANCED";

    /** AUTO, FORCE_FEASIBLE or FORCE_OPTIMIZE. */
    @Column(name = SchemaColumnConstantName.C_SOLVER_FEASIBILITY_MODE, length = 24, nullable = false)
    @ColumnDefault("'AUTO'")
    @Builder.Default
    private String solverFeasibilityMode = "AUTO";

    /** Relative gap (0..1) at which the search stops; 0 keeps the Plan Core default. */
    @Column(name = SchemaColumnConstantName.C_SOLVER_GAP_TOLERANCE, nullable = false)
    @ColumnDefault("0.01")
    @Builder.Default
    private Double solverGapTolerance = 0.01d;

    /** Conflict cap for this solve; 0 means no cap. */
    @Column(name = SchemaColumnConstantName.C_SOLVER_MAX_CONFLICTS, nullable = false)
    @ColumnDefault("0")
    @Builder.Default
    private Integer solverMaxConflicts = 0;

    @Column(name = SchemaColumnConstantName.C_SOLVER_LOG_SEARCH, nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean solverLogSearch = false;

    @Column(name = SchemaColumnConstantName.C_SOLVER_KEEP_INCUMBENT, nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    private Boolean solverKeepIncumbentOnStop = true;

    @Column(name = SchemaColumnConstantName.C_SOLVER_EXPLAIN_INFEASIBILITY, nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    private Boolean solverExplainInfeasibility = true;

    @Column(name = SchemaColumnConstantName.C_SOLVER_EXPLAIN_SECONDS, nullable = false)
    @ColumnDefault("30")
    @Builder.Default
    private Integer solverExplainSeconds = 30;

    @Column(name = SchemaColumnConstantName.C_SOLVER_FALLBACK_TIMEFOLD, nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean solverFallbackToTimefold = false;

    @Column(name = SchemaColumnConstantName.C_SOLVER_OBJECTIVE_SCALE, nullable = false)
    @ColumnDefault("100")
    @Builder.Default
    private Integer solverObjectiveScale = 100;

    /** AUTO, WEIGHTED or SEQUENTIAL. */
    @Column(name = SchemaColumnConstantName.C_SOLVER_LEXICOGRAPHIC_MODE, length = 24, nullable = false)
    @ColumnDefault("'AUTO'")
    @Builder.Default
    private String solverLexicographicMode = "AUTO";

    @Column(name = SchemaColumnConstantName.C_GENERATION_ATTEMPT, nullable = false)
    @ColumnDefault("0")
    @Builder.Default
    private Integer generationAttempt = 0;

    @Column(name = SchemaColumnConstantName.C_PLAN_JOB_ID)
    private Long planJobId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_PLAN_JOB_STATUS, length = 24)
    private String planJobStatus;

    /** When the current Plan Core job was submitted (start of the calculation counter). */
    @Column(name = SchemaColumnConstantName.C_PLAN_JOB_SUBMITTED_AT)
    private Instant planJobSubmittedAt;

    /** When the current Plan Core job reached a terminal state (end of the calculation). */
    @Column(name = SchemaColumnConstantName.C_PLAN_JOB_COMPLETED_AT)
    private Instant planJobCompletedAt;

    @Column(name = SchemaColumnConstantName.C_REOPTIMIZATION_START_DATE)
    private LocalDate reoptimizationStartDate;

    @Column(name = SchemaColumnConstantName.C_REOPTIMIZATION_END_DATE)
    private LocalDate reoptimizationEndDate;

    @Column(name = SchemaColumnConstantName.C_REOPTIMIZATION_EMPLOYEE_ID)
    private Long reoptimizationEmployeeId;

    /**
     * Assignments kept as they are by the running reoptimization because they are outside the project, line,
     * machine or order selection (the date window and the employee are tracked by the fields above). Cleared when the
     * reoptimization result is imported or abandoned.
     */
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE_REOPT_FIXED,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID))
    @Column(name = SchemaColumnConstantName.C_REOPTIMIZATION_FIXED_ASSIGNMENT_ID, nullable = false)
    @Builder.Default
    private Set<Long> reoptimizationFixedAssignmentIds = new LinkedHashSet<>();

    /**
     * Snapshot of the assignments taken when the last reoptimization was submitted, kept after the import to report
     * what moved (see ReoptimizationStability).
     */
    @Column(name = SchemaColumnConstantName.C_REOPTIMIZATION_BASELINE, length = 1_000_000)
    private String reoptimizationBaseline;

    /**
     * Workforce machines that belong to an active production line when production is included: they are planned by
     * the production runs and no longer by the classic machine needs. Set when the generation is submitted.
     */
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE_PRODUCTION_MACHINE,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID))
    @Column(name = SchemaColumnConstantName.C_MACHINE_ID, nullable = false)
    @Builder.Default
    private Set<Long> productionMachineIds = new LinkedHashSet<>();

    /** Version and read instant of the APS production snapshot the schedule was generated from. */
    @Column(name = SchemaColumnConstantName.C_PRODUCTION_DATA_VERSION, length = 100)
    private String productionDataVersion;

    @Column(name = SchemaColumnConstantName.C_PRODUCTION_GENERATED_AT)
    private java.time.Instant productionGeneratedAt;

    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_SCHEDULE_IMPORTED_JOB,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID))
    @Column(name = SchemaColumnConstantName.C_PLAN_JOB_ID, nullable = false)
    @Builder.Default
    private Set<Long> importedJobIds = new LinkedHashSet<>();

    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE_SCENARIO_JOB,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID))
    @Column(name = SchemaColumnConstantName.C_PLAN_JOB_ID, nullable = false)
    @Builder.Default
    private Set<Long> scenarioJobIds = new LinkedHashSet<>();

    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE_ASSIGNMENT_AUDIT,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID))
    @OrderColumn(name = SchemaColumnConstantName.C_ORDER_INDEX)
    @Builder.Default
    private List<ScheduleAssignmentAuditEntry> assignmentAudit = new ArrayList<>();

    /** Calculations submitted for this schedule, oldest first; never cleared by a new generation or a reset. */
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE_CALCULATION,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID))
    @OrderColumn(name = SchemaColumnConstantName.C_ORDER_INDEX)
    @Builder.Default
    private List<ScheduleCalculationEntry> calculations = new ArrayList<>();
}
