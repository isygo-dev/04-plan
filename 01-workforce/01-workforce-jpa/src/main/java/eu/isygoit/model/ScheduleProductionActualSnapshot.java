package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;

/**
 * APS production actually completed when the Workforce schedule was imported.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE_PRODUCTION_ACTUAL,
        indexes = @Index(name = SchemaIndexConstantName.IDX_SCHEDULE_PRODUCTION_ACTUAL_SCHEDULE,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SCHEDULE_ID + "," + SchemaColumnConstantName.C_WORK_DATE))
public class ScheduleProductionActualSnapshot extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_SCHEDULE_PRODUCTION_ACTUAL,
            sequenceName = SchemaSequenceConstantName.SEQ_SCHEDULE_PRODUCTION_ACTUAL, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_SCHEDULE_PRODUCTION_ACTUAL)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID, nullable = false)
    private Schedule schedule;

    @Column(name = SchemaColumnConstantName.C_ACTUAL_ID, nullable = false)
    private Long actualId;

    @Column(name = SchemaColumnConstantName.C_LINE_ID, nullable = false)
    private Long lineId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_WORK_DATE, nullable = false)
    private LocalDate workDate;

    @Column(name = SchemaColumnConstantName.C_SHIFT_TEMPLATE_ID, nullable = false)
    private Long shiftTemplateId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_SHIFT_NAME, length = 100)
    private String shiftName;

    @Column(name = SchemaColumnConstantName.C_PRODUCED_QUANTITY, nullable = false)
    private Long producedQuantity;

    @Column(name = SchemaColumnConstantName.C_SCRAP_QUANTITY, nullable = false)
    private Long scrapQuantity;
}
