package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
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
@Table(name = "T_COVERAGE_REQUIREMENT",
        indexes = @Index(name = "IDX_COVERAGE_TENANT_SITE", columnList = "tenant,site_id"))
public class CoverageRequirement extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = "coverage_requirement_seq", sequenceName = "coverage_requirement_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "coverage_requirement_seq")
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "position_id", nullable = false)
    private Position position;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shift_template_id", nullable = false)
    private ShiftTemplate shiftTemplate;

    @Enumerated(EnumType.STRING)
    @Column(name = "day_type", length = 20)
    private CoverageDayType dayType;

    @Column(name = "start_date")
    @Criteria(1)
    private LocalDate startDate;

    @Column(name = "end_date")
    @Criteria(2)
    private LocalDate endDate;

    @Column(name = "minimum_count", nullable = false)
    @Criteria(3)
    private Integer minimum;

    @Column(name = "target_count", nullable = false)
    @Criteria(4)
    private Integer target;

    @Column(name = "maximum_count", nullable = false)
    @Criteria(5)
    private Integer maximum;

    @Builder.Default
    @ElementCollection
    @CollectionTable(name = "T_COVERAGE_SKILL_NEED", joinColumns = @JoinColumn(name = "coverage_requirement_id"))
    private List<CoverageSkillNeed> skillNeeds = new ArrayList<>();

    @Column(name = "active", nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    @Criteria(6)
    private Boolean active = true;
}
