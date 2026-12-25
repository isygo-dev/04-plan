package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.MaterialKind;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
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

import java.math.BigDecimal;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(
        name = SchemaTableConstantName.T_MATERIAL,
        uniqueConstraints = {
                @UniqueConstraint(name = SchemaUcConstantName.UC_MATERIAL_TENANT_CODE,
                        columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_CODE}),
                @UniqueConstraint(name = SchemaUcConstantName.UC_MATERIAL_TENANT_SITE_NAME,
                        columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_SITE_ID,
                                SchemaColumnConstantName.C_NAME})
        },
        indexes = @Index(name = SchemaIndexConstantName.IDX_MATERIAL_TENANT_SITE,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SITE_ID)
)
public class Material extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_MATERIAL, sequenceName = SchemaSequenceConstantName.SEQ_MATERIAL, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_MATERIAL)
    @Column(name = SchemaColumnConstantName.C_ID, updatable = false, nullable = false)
    @Setter(AccessLevel.NONE)
    private Long id;

    @Override
    public void setId(Long id) {
        this.id = id;
    }

    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    @Column(name = SchemaColumnConstantName.C_TENANT, length = SchemaConstantSize.TENANT,
            updatable = false, nullable = false)
    private String tenant;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_CODE, length = SchemaConstantSize.CODE,
            updatable = false, nullable = false)
    private String code;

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

    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_KIND, length = 20, nullable = false)
    private MaterialKind kind;

    @Column(name = SchemaColumnConstantName.C_UNIT, length = 30, nullable = false)
    private String unit;

    @Column(name = SchemaColumnConstantName.C_UNIT_PRICE, precision = 19, scale = 4)
    private BigDecimal unitPrice;

    @Column(name = SchemaColumnConstantName.C_INITIAL_STOCK, precision = 19, scale = 4, nullable = false)
    private BigDecimal initialStock;

    @Column(name = SchemaColumnConstantName.C_MIN_STOCK, precision = 19, scale = 4)
    private BigDecimal minStock;

    @Column(name = SchemaColumnConstantName.C_MAX_STOCK, precision = 19, scale = 4)
    private BigDecimal maxStock;

    @Column(name = SchemaColumnConstantName.C_LOSS_PERCENT, nullable = false)
    private Integer lossPercent;

    @Builder.Default
    @ColumnDefault("true")
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ACTIVE, nullable = false)
    private Boolean active = true;
}
