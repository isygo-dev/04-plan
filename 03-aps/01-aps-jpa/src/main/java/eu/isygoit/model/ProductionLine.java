package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.TargetPeriod;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;
import eu.isygoit.model.schema.SchemaFkConstantName;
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
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;

import java.util.ArrayList;
import java.util.List;

/**
 * A production line (chain) of a project: a nominal output per shift, an optional production target, the machines it
 * needs and the shifts it may run on. The site, machines, skill and shifts belong to the Workforce service and are
 * referenced by identifier with captured labels (no foreign key).
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(
        name = SchemaTableConstantName.T_PRODUCTION_LINE,
        uniqueConstraints = {
                @UniqueConstraint(
                        name = SchemaUcConstantName.UC_PRODUCTION_LINE_TENANT_CODE,
                        columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_CODE}),
                @UniqueConstraint(
                        name = SchemaUcConstantName.UC_PRODUCTION_LINE_TENANT_SITE_NAME,
                        columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_SITE_ID,
                                SchemaColumnConstantName.C_NAME})
        },
        indexes = {
                @Index(name = SchemaIndexConstantName.IDX_PRODUCTION_LINE_TENANT_SITE,
                        columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SITE_ID),
                @Index(name = SchemaIndexConstantName.IDX_PRODUCTION_LINE_PROJECT,
                        columnList = SchemaColumnConstantName.C_PROJECT_ID)
        }
)
public class ProductionLine extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_PRODUCTION_LINE, sequenceName = SchemaSequenceConstantName.SEQ_PRODUCTION_LINE,
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_PRODUCTION_LINE)
    @Column(name = SchemaColumnConstantName.C_ID, updatable = false, nullable = false)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Override
    public void setId(Long id) {
        this.id = id;
    }

    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    @Column(name = SchemaColumnConstantName.C_TENANT,
            length = SchemaConstantSize.TENANT, updatable = false, nullable = false)
    private String tenant;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_CODE,
            length = SchemaConstantSize.CODE, updatable = false, nullable = false)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_PROJECT_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_PRODUCTION_LINE_REF_PROJECT))
    private Project project;

    @Column(name = SchemaColumnConstantName.C_SITE_ID, nullable = false)
    private Long siteId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_SITE_CODE, length = SchemaConstantSize.CODE)
    private String siteCode;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_SITE_NAME, length = SchemaConstantSize.S_NAME)
    private String siteName;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_NAME, length = SchemaConstantSize.S_NAME, nullable = false)
    private String name;

    @Column(name = SchemaColumnConstantName.C_OUTPUT_LABEL, length = SchemaConstantSize.S_NAME)
    private String outputLabel;

    @Column(name = SchemaColumnConstantName.C_UNIT, length = 30)
    private String unit;

    @Column(name = SchemaColumnConstantName.C_RATE_PER_SHIFT, nullable = false)
    private Integer ratePerShift;

    @Column(name = SchemaColumnConstantName.C_TARGET_QUANTITY)
    private Long targetQuantity;

    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_TARGET_PERIOD, length = 10)
    private TargetPeriod targetPeriod;

    @Builder.Default
    @ColumnDefault("100")
    @Column(name = SchemaColumnConstantName.C_YIELD_PERCENT, nullable = false)
    private Integer yieldPercent = 100;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_SETUP_CLASS, length = 50)
    private String setupClass;

    @Column(name = SchemaColumnConstantName.C_SUPERVISOR_SKILL_ID)
    private Long supervisorSkillId;

    @Column(name = SchemaColumnConstantName.C_SUPERVISOR_SKILL_NAME, length = SchemaConstantSize.S_NAME)
    private String supervisorSkillName;

    @Column(name = SchemaColumnConstantName.C_SUPERVISOR_MIN_LEVEL)
    private Integer supervisorMinLevel;

    @Builder.Default
    @ColumnDefault("false")
    @Column(name = SchemaColumnConstantName.C_QUALITY_CONTROL, nullable = false)
    private Boolean qualityControl = false;

    @Builder.Default
    @ElementCollection
    @CollectionTable(
            name = SchemaTableConstantName.T_PRODUCTION_LINE_SHIFT,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_LINE_ID,
                    foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_LINE_SHIFT_REF_LINE)),
            uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_LINE_SHIFT,
                    columnNames = {SchemaColumnConstantName.C_LINE_ID, SchemaColumnConstantName.C_SHIFT_TEMPLATE_ID}))
    @OrderColumn(name = SchemaColumnConstantName.C_ORDER_INDEX)
    private List<LineShift> allowedShifts = new ArrayList<>();

    @Builder.Default
    @ElementCollection
    @CollectionTable(
            name = SchemaTableConstantName.T_PRODUCTION_LINE_MACHINE_NEED,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_LINE_ID,
                    foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_LINE_NEED_REF_LINE)),
            uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_LINE_NEED_LABEL,
                    columnNames = {SchemaColumnConstantName.C_LINE_ID, SchemaColumnConstantName.C_LABEL}))
    @OrderColumn(name = SchemaColumnConstantName.C_ORDER_INDEX)
    private List<LineMachineNeed> machineNeeds = new ArrayList<>();

    @Builder.Default
    @ElementCollection
    @CollectionTable(
            name = SchemaTableConstantName.T_PRODUCTION_LINE_NEED_MACHINE,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_LINE_ID,
                    foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_LINE_NEED_MACHINE_REF_LINE)),
            uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_LINE_NEED_MACHINE,
                    columnNames = {SchemaColumnConstantName.C_LINE_ID, SchemaColumnConstantName.C_NEED_LABEL,
                            SchemaColumnConstantName.C_MACHINE_ID}))
    @OrderColumn(name = SchemaColumnConstantName.C_ORDER_INDEX)
    private List<LineNeedMachine> needMachines = new ArrayList<>();

    @Builder.Default
    @ElementCollection
    @CollectionTable(
            name = SchemaTableConstantName.T_PRODUCTION_LINE_DEPENDENCY,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_LINE_ID,
                    foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_LINE_DEPENDENCY_REF_LINE)),
            uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_LINE_DEPENDENCY,
                    columnNames = {SchemaColumnConstantName.C_LINE_ID, SchemaColumnConstantName.C_UPSTREAM_LINE_ID,
                            SchemaColumnConstantName.C_DEPENDENCY_TYPE}))
    @OrderColumn(name = SchemaColumnConstantName.C_ORDER_INDEX)
    private List<LineDependency> dependencies = new ArrayList<>();

    @Builder.Default
    @ElementCollection
    @CollectionTable(
            name = SchemaTableConstantName.T_PRODUCTION_LINE_MATERIAL_FLOW,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_LINE_ID,
                    foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_LINE_MATERIAL_FLOW_REF_LINE)),
            uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_LINE_MATERIAL_FLOW,
                    columnNames = {SchemaColumnConstantName.C_LINE_ID, SchemaColumnConstantName.C_MATERIAL_ID,
                            SchemaColumnConstantName.C_MATERIAL_DIRECTION}))
    @OrderColumn(name = SchemaColumnConstantName.C_ORDER_INDEX)
    private List<LineMaterialFlow> materialFlows = new ArrayList<>();

    @Builder.Default
    @ColumnDefault("true")
    @Column(name = SchemaColumnConstantName.C_ACTIVE, nullable = false)
    @Criteria
    private Boolean active = true;
}
