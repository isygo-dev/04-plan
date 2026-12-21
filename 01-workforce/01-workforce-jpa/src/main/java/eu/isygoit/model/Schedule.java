package eu.isygoit.model;

import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.BreakCoveragePolicy;
import eu.isygoit.enums.BreakLoadMode;
import eu.isygoit.enums.ScheduleStatus;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;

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
                columnList = "tenant,site_id,start_date,end_date"))
public class Schedule extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {
    @Id
    @SequenceGenerator(name = "workforce_schedule_seq", sequenceName = "workforce_schedule_sequence",
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "workforce_schedule_seq")
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @Column(name = SchemaColumnConstantName.C_CODE, nullable = false, updatable = false,
            length = SchemaConstantSize.CODE)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SITE_ID, nullable = false)
    private Site site;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_RULE_SET_ID, nullable = false)
    private RuleSet ruleSet;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "optimization_profile_id")
    private OptimizationProfile optimizationProfile;

    @Column(name = SchemaColumnConstantName.C_START_DATE, nullable = false)
    private LocalDate startDate;

    @Column(name = SchemaColumnConstantName.C_END_DATE, nullable = false)
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_STATUS, nullable = false, length = 20)
    @ColumnDefault("'DRAFT'")
    @Builder.Default
    private ScheduleStatus status = ScheduleStatus.DRAFT;

    /**
     * When true, machine/position needs that cannot be covered are reported as warnings instead of
     * blocking generation, import and validation.
     */
    @Column(name = "allow_uncovered_needs", nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean allowUncoveredNeeds = false;

    /**
     * When true, the production lines of the site (APS service) are planned together with the staff; when false the
     * schedule is built exactly as before.
     */
    @Column(name = "include_production", nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean includeProduction = false;

    /** How shift breaks count in the solver hour limits and fairness (levels 1 and 2). */
    @Enumerated(EnumType.STRING)
    @Column(name = "break_load_mode", nullable = false, length = 30)
    @ColumnDefault("'IGNORE'")
    @Builder.Default
    private BreakLoadMode breakLoadMode = BreakLoadMode.IGNORE;

    /** What happens to machine coverage during breaks (level 3). */
    @Enumerated(EnumType.STRING)
    @Column(name = "break_coverage_policy", nullable = false, length = 30)
    @ColumnDefault("'MACHINE_STOPS'")
    @Builder.Default
    private BreakCoveragePolicy breakCoveragePolicy = BreakCoveragePolicy.MACHINE_STOPS;

    /** Half-width in minutes of the window in which a break can be moved when staggering (STAGGER policy). */
    @Column(name = "break_stagger_window_minutes", nullable = false)
    @ColumnDefault("30")
    @Builder.Default
    private Integer breakStaggerWindowMinutes = 30;

    /** Minimum share (percent) of a machine's operators that must stay present during breaks (REPORT_* and STAGGER). */
    @Column(name = "break_min_present_percent", nullable = false)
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

    @Column(name = SchemaColumnConstantName.C_GENERATION_ATTEMPT, nullable = false)
    @ColumnDefault("0")
    @Builder.Default
    private Integer generationAttempt = 0;

    @Column(name = SchemaColumnConstantName.C_PLAN_JOB_ID)
    private Long planJobId;

    @Column(name = SchemaColumnConstantName.C_PLAN_JOB_STATUS, length = 24)
    private String planJobStatus;

    @Column(name = "reoptimization_start_date")
    private LocalDate reoptimizationStartDate;

    @Column(name = "reoptimization_end_date")
    private LocalDate reoptimizationEndDate;

    @Column(name = "reoptimization_employee_id")
    private Long reoptimizationEmployeeId;

    /**
     * Workforce machines that belong to an active production line when production is included: they are planned by
     * the production runs and no longer by the classic machine needs. Set when the generation is submitted.
     */
    @ElementCollection
    @CollectionTable(name = "T_WORKFORCE_SCHEDULE_PRODUCTION_MACHINE",
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID))
    @Column(name = "machine_id", nullable = false)
    @Builder.Default
    private Set<Long> productionMachineIds = new LinkedHashSet<>();

    /** Version and read instant of the APS production snapshot the schedule was generated from. */
    @Column(name = "production_data_version", length = 100)
    private String productionDataVersion;

    @Column(name = "production_generated_at")
    private java.time.Instant productionGeneratedAt;

    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_SCHEDULE_IMPORTED_JOB,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID))
    @Column(name = SchemaColumnConstantName.C_PLAN_JOB_ID, nullable = false)
    @Builder.Default
    private Set<Long> importedJobIds = new LinkedHashSet<>();

    @ElementCollection
    @CollectionTable(name = "T_WORKFORCE_SCHEDULE_SCENARIO_JOB",
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID))
    @Column(name = SchemaColumnConstantName.C_PLAN_JOB_ID, nullable = false)
    @Builder.Default
    private Set<Long> scenarioJobIds = new LinkedHashSet<>();

    @ElementCollection
    @CollectionTable(name = "T_WORKFORCE_SCHEDULE_ASSIGNMENT_AUDIT",
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID))
    @OrderColumn(name = SchemaColumnConstantName.C_ORDER_INDEX)
    @Builder.Default
    private List<ScheduleAssignmentAuditEntry> assignmentAudit = new ArrayList<>();
}
