package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;

import jakarta.persistence.*;

import lombok.*;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_COVERAGE_REQUIREMENT,
        indexes = @Index(name = SchemaIndexConstantName.IDX_COVERAGE_TENANT_SITE, columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SITE_ID))
public class CoverageRequirement extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_COVERAGE_REQUIREMENT, sequenceName = SchemaSequenceConstantName.SEQ_COVERAGE_REQUIREMENT, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_COVERAGE_REQUIREMENT)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SITE_ID, nullable = false)
    private Site site;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_POSITION_ID, nullable = false)
    private Position position;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SHIFT_TEMPLATE_ID, nullable = false)
    private ShiftTemplate shiftTemplate;

    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_DAY_TYPE, length = 20)
    private CoverageDayType dayType;

    @Column(name = SchemaColumnConstantName.C_START_DATE)
    @Criteria(1)
    private LocalDate startDate;

    @Column(name = SchemaColumnConstantName.C_END_DATE)
    @Criteria(2)
    private LocalDate endDate;

    @Column(name = SchemaColumnConstantName.C_MINIMUM_COUNT, nullable = false)
    @Criteria(3)
    private Integer minimum;

    @Column(name = SchemaColumnConstantName.C_TARGET_COUNT, nullable = false)
    @Criteria(4)
    private Integer target;

    @Column(name = SchemaColumnConstantName.C_MAXIMUM_COUNT, nullable = false)
    @Criteria(5)
    private Integer maximum;

    @Builder.Default
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_COVERAGE_SKILL_NEED, joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_COVERAGE_REQUIREMENT_ID))
    private List<CoverageSkillNeed> skillNeeds = new ArrayList<>();

    @Column(name = SchemaColumnConstantName.C_ACTIVE, nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    @Criteria(6)
    private Boolean active = true;
}

