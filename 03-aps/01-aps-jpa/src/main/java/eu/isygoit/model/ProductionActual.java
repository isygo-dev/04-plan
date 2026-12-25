package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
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
 * Recorded good output and scrap for one production line shift.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(name = SchemaTableConstantName.T_PRODUCTION_ACTUAL,
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_PRODUCTION_ACTUAL_LINE_SHIFT,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_LINE_ID,
                        SchemaColumnConstantName.C_WORK_DATE, SchemaColumnConstantName.C_SHIFT_TEMPLATE_ID}),
        indexes = @Index(name = SchemaIndexConstantName.IDX_PRODUCTION_ACTUAL_LINE_DATE,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_LINE_ID + ","
                        + SchemaColumnConstantName.C_WORK_DATE))
public class ProductionActual extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_PRODUCTION_ACTUAL, sequenceName = SchemaSequenceConstantName.SEQ_PRODUCTION_ACTUAL,
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_PRODUCTION_ACTUAL)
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

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_LINE_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_PRODUCTION_ACTUAL_REF_LINE))
    private ProductionLine line;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_WORK_DATE, nullable = false)
    private LocalDate workDate;

    @Column(name = SchemaColumnConstantName.C_SHIFT_TEMPLATE_ID, nullable = false)
    private Long shiftTemplateId;

    @Column(name = SchemaColumnConstantName.C_PRODUCED_QUANTITY, nullable = false)
    @ColumnDefault("0")
    @Builder.Default
    private Long producedQuantity = 0L;

    @Column(name = SchemaColumnConstantName.C_SCRAP_QUANTITY, nullable = false)
    @ColumnDefault("0")
    @Builder.Default
    private Long scrapQuantity = 0L;

    @Column(name = SchemaColumnConstantName.C_COMMENT, length = 1000)
    private String comment;
}
