package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.CoverageDayType;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaFkConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(name = SchemaTableConstantName.T_MACHINE_SHIFT_REQUIREMENT,
        indexes = @Index(name = SchemaIndexConstantName.IDX_MACHINE_SHIFT_REQ_TENANT_MACHINE,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_MACHINE_ID))
public class MachineShiftRequirement extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_MACHINE_SHIFT_REQUIREMENT, sequenceName = SchemaSequenceConstantName.SEQ_MACHINE_SHIFT_REQUIREMENT,
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_MACHINE_SHIFT_REQUIREMENT)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_MACHINE_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_MACHINE_SHIFT_REQ_REF_MACHINE))
    private Machine machine;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SHIFT_TEMPLATE_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_MACHINE_SHIFT_REQ_REF_SHIFT))
    private ShiftTemplate shiftTemplate;

    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_DAY_TYPE, length = 20)
    private CoverageDayType dayType;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_START_DATE)
    private LocalDate startDate;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_END_DATE)
    private LocalDate endDate;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_OPERATOR_COUNT, nullable = false)
    private Integer operatorCount;

    @Builder.Default
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_MACHINE_SHIFT_SKILL_NEED,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_MACHINE_SHIFT_REQUIREMENT_ID))
    private List<CoverageSkillNeed> skillNeeds = new ArrayList<>();

    @Builder.Default
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_MACHINE_SHIFT_QUALIFICATION_NEED,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_MACHINE_SHIFT_REQUIREMENT_ID,
                    foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_MACHINE_SHIFT_QUAL_REF_REQUIREMENT)))
    private List<MachineQualificationNeed> qualificationNeeds = new ArrayList<>();

    @Builder.Default
    @ColumnDefault("true")
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ACTIVE, nullable = false)
    private Boolean active = true;
}
