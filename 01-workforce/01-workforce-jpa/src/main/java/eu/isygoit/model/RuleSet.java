package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.BreakCoveragePolicy;
import eu.isygoit.enums.BreakLoadMode;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;

import java.util.ArrayList;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(name = SchemaTableConstantName.T_WORKFORCE_RULE_SET,
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_RULE_SET_TENANT_CODE,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_CODE}),
        indexes = @Index(name = SchemaIndexConstantName.IDX_RULE_SET_TENANT,
                columnList = SchemaColumnConstantName.C_TENANT))
public class RuleSet extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_WORKFORCE_RULE_SET,
            sequenceName = SchemaSequenceConstantName.SEQ_WORKFORCE_RULE_SET, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_WORKFORCE_RULE_SET)
    @Column(name = SchemaColumnConstantName.C_ID, updatable = false, nullable = false)
    private Long id;

    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    @Column(name = SchemaColumnConstantName.C_TENANT,
            length = SchemaConstantSize.TENANT, updatable = false, nullable = false)
    private String tenant;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_CODE,
            length = SchemaConstantSize.CODE, updatable = false, nullable = false)
    private String code;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_NAME, length = SchemaConstantSize.S_NAME, nullable = false)
    private String name;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_RULE_SET_VERSION, nullable = false)
    private Integer version;

    @Builder.Default
    @ColumnDefault("false")
    @Criteria
    @Column(name = SchemaColumnConstantName.C_INDICATIVE, nullable = false)
    private Boolean indicative = false;

    @Builder.Default
    @ColumnDefault("false")
    @Criteria
    @Column(name = SchemaColumnConstantName.C_LOCKED, nullable = false)
    private Boolean locked = false;

    @Builder.Default
    @ColumnDefault("true")
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ACTIVE, nullable = false)
    private Boolean active = true;

    /** Default break handling in the hour limits (levels 1 and 2) of the schedules built with this rule set. */
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_BREAK_LOAD_MODE, length = 30)
    @ColumnDefault("'IGNORE'")
    @Builder.Default
    private BreakLoadMode breakLoadMode = BreakLoadMode.IGNORE;

    /** Default machine coverage policy during breaks (level 3) of the schedules built with this rule set. */
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_BREAK_COVERAGE_POLICY, length = 30)
    @ColumnDefault("'MACHINE_STOPS'")
    @Builder.Default
    private BreakCoveragePolicy breakCoveragePolicy = BreakCoveragePolicy.MACHINE_STOPS;

    /** Default half-width in minutes of the window in which breaks can be moved (STAGGER). */
    @Column(name = SchemaColumnConstantName.C_BREAK_STAGGER_WINDOW_MINUTES)
    @ColumnDefault("30")
    @Builder.Default
    private Integer breakStaggerWindowMinutes = 30;

    /** Default share (percent) of a machine's operators that must stay present during breaks. */
    @Column(name = SchemaColumnConstantName.C_BREAK_MIN_PRESENT_PERCENT)
    @ColumnDefault("50")
    @Builder.Default
    private Integer breakMinPresentPercent = 50;

    @Builder.Default
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = SchemaTableConstantName.T_WORKFORCE_RULE,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_RULE_SET_ID))
    @OrderColumn(name = SchemaColumnConstantName.C_ORDER_INDEX)
    private List<WorkforceRule> rules = new ArrayList<>();
}
