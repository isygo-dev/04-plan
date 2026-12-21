package eu.isygoit.model;

import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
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
import lombok.AllArgsConstructor;
import lombok.*;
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
@Table(name = "T_WORKFORCE_SCHEDULE_ORDER_ALLOCATION",
        indexes = @Index(name = "IDX_SCHEDULE_ORDER_ALLOCATION_SCHEDULE",
                columnList = "tenant,schedule_id,due_date"),
        uniqueConstraints = @UniqueConstraint(name = "UK_SCHEDULE_ORDER_ALLOCATION_ORDER",
                columnNames = {"tenant", "schedule_id", "order_id"}))
public class ScheduleOrderAllocation extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = "schedule_order_allocation_seq",
            sequenceName = "schedule_order_allocation_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "schedule_order_allocation_seq")
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID, nullable = false)
    private Schedule schedule;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "order_code", length = 100)
    private String orderCode;

    @Column(name = "order_reference", length = 150)
    private String orderReference;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "project_name", length = 150)
    private String projectName;

    @Column(name = "line_id", nullable = false)
    private Long lineId;

    @Column(name = "line_code", length = 20)
    private String lineCode;

    @Column(name = "line_name", length = 100)
    private String lineName;

    @Column(name = "priority", length = 20)
    private String priority;

    @Column(name = "split_allowed")
    private Boolean splitAllowed;

    @Column(name = "min_lot_size")
    private Long minLotSize;

    @Column(name = "requested_quantity", nullable = false)
    private Long requestedQuantity;

    @Builder.Default
    @ColumnDefault("0")
    @Column(name = "planned_quantity", nullable = false)
    private Long plannedQuantity = 0L;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "planned_finish_date")
    private LocalDate plannedFinishDate;

    @Builder.Default
    @ColumnDefault("0")
    @Column(name = "late_days", nullable = false)
    private Long lateDays = 0L;
}
