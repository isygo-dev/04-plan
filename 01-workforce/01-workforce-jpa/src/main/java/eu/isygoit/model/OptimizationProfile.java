package eu.isygoit.model;

import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;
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
                        columnNames = {SchemaColumnConstantName.C_TENANT, "preset_key"}),
                @UniqueConstraint(name = "UC_OPTIMIZATION_PROFILE_DEFAULT_TENANT",
                        columnNames = "default_tenant")
        })
public class OptimizationProfile extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {

    @Id
    @SequenceGenerator(name = "workforce_optimization_profile_seq",
            sequenceName = "workforce_optimization_profile_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "workforce_optimization_profile_seq")
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false,
            length = SchemaConstantSize.TENANT)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @Column(name = SchemaColumnConstantName.C_CODE, nullable = false, updatable = false,
            length = SchemaConstantSize.CODE)
    private String code;

    @Column(name = SchemaColumnConstantName.C_NAME, nullable = false, length = SchemaConstantSize.S_NAME)
    private String name;

    @Column(name = "preset_key", length = 32)
    private String presetKey;

    @Column(name = "default_tenant")
    private String defaultTenant;

    @Column(name = "is_default", nullable = false)
    @ColumnDefault("false")
    @lombok.Builder.Default
    private Boolean defaultProfile = false;

    @Column(name = "weight_deadlines", nullable = false)
    @ColumnDefault("5")
    private Integer deadlines = 5;

    @Column(name = "weight_targets", nullable = false)
    @ColumnDefault("5")
    private Integer targets = 5;

    @Column(name = "weight_machine_use", nullable = false)
    @ColumnDefault("5")
    private Integer machineUse = 5;

    @Column(name = "weight_skill_use", nullable = false)
    @ColumnDefault("5")
    private Integer skillUse = 5;

    @Column(name = "weight_workload_balance", nullable = false)
    @ColumnDefault("5")
    private Integer workloadBalance = 5;

    @Column(name = "weight_overtime", nullable = false)
    @ColumnDefault("5")
    private Integer overtime = 5;

    @Column(name = "weight_setups", nullable = false)
    @ColumnDefault("5")
    private Integer setups = 5;

    @Column(name = "weight_preferences", nullable = false)
    @ColumnDefault("5")
    private Integer preferences = 5;

    @Column(name = "weight_cost", nullable = false)
    @ColumnDefault("5")
    private Integer cost = 5;
}
