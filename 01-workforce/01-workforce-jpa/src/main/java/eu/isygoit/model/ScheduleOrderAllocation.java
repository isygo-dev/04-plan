package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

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
import jakarta.persistence.UniqueConstraint;

import lombok.*;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;

/**
 * Snapshot of the quantity allocated to an APS order by a generated schedule.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE_ORDER_ALLOCATION,
        indexes = @Index(name = SchemaIndexConstantName.IDX_SCHEDULE_ORDER_ALLOCATION_SCHEDULE,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SCHEDULE_ID + "," + SchemaColumnConstantName.C_DUE_DATE),
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_SCHEDULE_ORDER_ALLOCATION_ORDER,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_SCHEDULE_ID, SchemaColumnConstantName.C_ORDER_ID}))
public class ScheduleOrderAllocation extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_SCHEDULE_ORDER_ALLOCATION,
            sequenceName = SchemaSequenceConstantName.SEQ_SCHEDULE_ORDER_ALLOCATION, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_SCHEDULE_ORDER_ALLOCATION)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID, nullable = false)
    private Schedule schedule;

    @Column(name = SchemaColumnConstantName.C_ORDER_ID, nullable = false)
    private Long orderId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_ORDER_CODE, length = 100)
    private String orderCode;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_ORDER_REFERENCE, length = 150)
    private String orderReference;

    @Column(name = SchemaColumnConstantName.C_PROJECT_ID)
    private Long projectId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_PROJECT_NAME, length = 150)
    private String projectName;

    @Column(name = SchemaColumnConstantName.C_LINE_ID, nullable = false)
    private Long lineId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_LINE_CODE, length = 20)
    private String lineCode;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_LINE_NAME, length = 100)
    private String lineName;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_PRIORITY, length = 20)
    private String priority;

    @Column(name = SchemaColumnConstantName.C_SPLIT_ALLOWED)
    private Boolean splitAllowed;

    @Column(name = SchemaColumnConstantName.C_MIN_LOT_SIZE)
    private Long minLotSize;

    @Column(name = SchemaColumnConstantName.C_REQUESTED_QUANTITY, nullable = false)
    private Long requestedQuantity;

    @Builder.Default
    @ColumnDefault("0")
    @Column(name = SchemaColumnConstantName.C_PLANNED_QUANTITY, nullable = false)
    private Long plannedQuantity = 0L;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_DUE_DATE, nullable = false)
    private LocalDate dueDate;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_PLANNED_FINISH_DATE)
    private LocalDate plannedFinishDate;

    @Builder.Default
    @ColumnDefault("0")
    @Column(name = SchemaColumnConstantName.C_LATE_DAYS, nullable = false)
    private Long lateDays = 0L;
}
