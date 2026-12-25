package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.MaterialDeliveryStatus;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;
import eu.isygoit.model.schema.SchemaFkConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.Column;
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
import java.time.LocalDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(
        name = SchemaTableConstantName.T_MATERIAL_DELIVERY,
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_MATERIAL_DELIVERY_TENANT_REFERENCE,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_DELIVERY_REFERENCE}),
        indexes = @Index(name = SchemaIndexConstantName.IDX_MATERIAL_DELIVERY_MATERIAL_DATE,
                columnList = SchemaColumnConstantName.C_MATERIAL_ID + "," + SchemaColumnConstantName.C_DELIVERY_DATE)
)
public class MaterialDelivery extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_MATERIAL_DELIVERY, sequenceName = SchemaSequenceConstantName.SEQ_MATERIAL_DELIVERY,
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_MATERIAL_DELIVERY)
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
    @Column(name = SchemaColumnConstantName.C_DELIVERY_REFERENCE, length = 100, nullable = false)
    private String reference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_MATERIAL_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_MATERIAL_DELIVERY_REF_MATERIAL))
    private Material material;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_DELIVERY_DATE, nullable = false)
    private LocalDate deliveryDate;

    @Column(name = SchemaColumnConstantName.C_SHIFT_TEMPLATE_ID)
    private Long shiftTemplateId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_SHIFT_NAME, length = SchemaConstantSize.S_NAME)
    private String shiftName;

    @Column(name = SchemaColumnConstantName.C_QUANTITY, precision = 19, scale = 4, nullable = false)
    private BigDecimal quantity;

    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_DELIVERY_STATUS, length = 20, nullable = false)
    private MaterialDeliveryStatus status;

    @Builder.Default
    @ColumnDefault("0")
    @Column(name = SchemaColumnConstantName.C_DELAY_HOURS, nullable = false)
    private Integer delayHours = 0;
}
