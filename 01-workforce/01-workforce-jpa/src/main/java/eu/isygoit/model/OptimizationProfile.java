package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(name = SchemaTableConstantName.T_WORKFORCE_OPTIMIZATION_PROFILE,
        uniqueConstraints = {
                @UniqueConstraint(name = SchemaUcConstantName.UC_OPTIMIZATION_PROFILE_TENANT_CODE,
                        columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_CODE}),
                @UniqueConstraint(name = SchemaUcConstantName.UC_OPTIMIZATION_PROFILE_TENANT_PRESET,
                        columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_PRESET_KEY}),
                @UniqueConstraint(name = SchemaUcConstantName.UC_OPTIMIZATION_PROFILE_DEFAULT_TENANT,
                        columnNames = SchemaColumnConstantName.C_DEFAULT_TENANT)
        })
public class OptimizationProfile extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_WORKFORCE_OPTIMIZATION_PROFILE,
            sequenceName = SchemaSequenceConstantName.SEQ_WORKFORCE_OPTIMIZATION_PROFILE, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_WORKFORCE_OPTIMIZATION_PROFILE)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false,
            length = SchemaConstantSize.TENANT)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_CODE, nullable = false, updatable = false,
            length = SchemaConstantSize.CODE)
    private String code;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_NAME, nullable = false, length = SchemaConstantSize.S_NAME)
    private String name;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_PRESET_KEY, length = 32)
    private String presetKey;

    @Column(name = SchemaColumnConstantName.C_DEFAULT_TENANT)
    private String defaultTenant;

    @Column(name = SchemaColumnConstantName.C_IS_DEFAULT, nullable = false)
    @ColumnDefault("false")
    @lombok.Builder.Default
    @Criteria
    private Boolean defaultProfile = false;

    @Column(name = SchemaColumnConstantName.C_WEIGHT_DEADLINES, nullable = false)
    @ColumnDefault("5")
    private Integer deadlines = 5;

    @Column(name = SchemaColumnConstantName.C_WEIGHT_TARGETS, nullable = false)
    @ColumnDefault("5")
    private Integer targets = 5;

    @Column(name = SchemaColumnConstantName.C_WEIGHT_MACHINE_USE, nullable = false)
    @ColumnDefault("5")
    private Integer machineUse = 5;

    @Column(name = SchemaColumnConstantName.C_WEIGHT_SKILL_USE, nullable = false)
    @ColumnDefault("5")
    private Integer skillUse = 5;

    @Column(name = SchemaColumnConstantName.C_WEIGHT_WORKLOAD_BALANCE, nullable = false)
    @ColumnDefault("5")
    private Integer workloadBalance = 5;

    @Column(name = SchemaColumnConstantName.C_WEIGHT_OVERTIME, nullable = false)
    @ColumnDefault("5")
    private Integer overtime = 5;

    @Column(name = SchemaColumnConstantName.C_WEIGHT_SETUPS, nullable = false)
    @ColumnDefault("5")
    private Integer setups = 5;

    @Column(name = SchemaColumnConstantName.C_WEIGHT_PREFERENCES, nullable = false)
    @ColumnDefault("5")
    private Integer preferences = 5;

    @Column(name = SchemaColumnConstantName.C_WEIGHT_COST, nullable = false)
    @ColumnDefault("5")
    private Integer cost = 5;
}
