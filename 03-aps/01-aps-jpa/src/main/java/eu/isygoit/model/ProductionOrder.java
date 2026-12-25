package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.ProductionOrderStatus;
import eu.isygoit.enums.ProductionPriority;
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

import java.time.LocalDate;

/**
 * A customer order: a quantity of the product of a production line, to deliver by a due date. The scheduler protects
 * the due dates of the open orders (planned or in progress), the most critical first. An order is never deleted:
 * cancelling it closes it ({@code CANCELLED}, inactive).
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(
        name = SchemaTableConstantName.T_PRODUCTION_ORDER,
        uniqueConstraints = {
                @UniqueConstraint(
                        name = SchemaUcConstantName.UC_PRODUCTION_ORDER_TENANT_CODE,
                        columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_CODE}),
                @UniqueConstraint(
                        name = SchemaUcConstantName.UC_PRODUCTION_ORDER_TENANT_SITE_REFERENCE,
                        columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_SITE_ID,
                                SchemaColumnConstantName.C_REFERENCE})
        },
        indexes = {
                @Index(name = SchemaIndexConstantName.IDX_PRODUCTION_ORDER_TENANT_SITE,
                        columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SITE_ID),
                @Index(name = SchemaIndexConstantName.IDX_PRODUCTION_ORDER_LINE,
                        columnList = SchemaColumnConstantName.C_LINE_ID),
                @Index(name = SchemaIndexConstantName.IDX_PRODUCTION_ORDER_PROJECT,
                        columnList = SchemaColumnConstantName.C_PROJECT_ID)
        }
)
public class ProductionOrder extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_PRODUCTION_ORDER, sequenceName = SchemaSequenceConstantName.SEQ_PRODUCTION_ORDER,
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_PRODUCTION_ORDER)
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

    /**
     * Customer reference of the order, for example CMD-001; unique per site.
     */
    @Criteria
    @Column(name = SchemaColumnConstantName.C_REFERENCE, length = 50, nullable = false)
    private String reference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_PROJECT_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_PRODUCTION_ORDER_REF_PROJECT))
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_LINE_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_PRODUCTION_ORDER_REF_LINE))
    private ProductionLine line;

    /**
     * Site of the project (Workforce site identifier), copied so that the orders of a site can be read at once.
     */
    @Column(name = SchemaColumnConstantName.C_SITE_ID, nullable = false)
    private Long siteId;

    @Column(name = SchemaColumnConstantName.C_QUANTITY, nullable = false)
    private Long quantity;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_DUE_DATE, nullable = false)
    private LocalDate dueDate;

    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_PRIORITY, length = 20, nullable = false)
    private ProductionPriority priority;

    @Builder.Default
    @ColumnDefault("true")
    @Column(name = SchemaColumnConstantName.C_SPLIT_ALLOWED, nullable = false)
    private Boolean splitAllowed = true;

    @Column(name = SchemaColumnConstantName.C_MIN_LOT_SIZE)
    private Long minLotSize;

    @Criteria
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_STATUS, length = 20, nullable = false)
    private ProductionOrderStatus status = ProductionOrderStatus.PLANNED;

    @Builder.Default
    @ColumnDefault("true")
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ACTIVE, nullable = false)
    private Boolean active = true;
}
