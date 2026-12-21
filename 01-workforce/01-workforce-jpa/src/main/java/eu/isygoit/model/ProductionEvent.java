package eu.isygoit.model;

import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.ProductionEventStatus;
import eu.isygoit.enums.ProductionEventType;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDateTime;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "T_WORKFORCE_PRODUCTION_EVENT",
        indexes = @Index(name = "IDX_PRODUCTION_EVENT_SCHEDULE", columnList = "tenant,schedule_id,occurred_at"))
public class ProductionEvent extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = "production_event_seq", sequenceName = "production_event_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "production_event_seq")
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID, nullable = false)
    private Schedule schedule;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", length = 40, nullable = false)
    private ProductionEventType type;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "event_status", length = 20, nullable = false)
    @ColumnDefault("'REPORTED'")
    private ProductionEventStatus status = ProductionEventStatus.REPORTED;

    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;

    @Column(name = "starts_at")
    private LocalDateTime startsAt;

    @Column(name = "ends_at")
    private LocalDateTime endsAt;

    @Column(name = "due_at")
    private LocalDateTime dueAt;

    @Column(name = "employee_id")
    private Long employeeId;

    @Column(name = "machine_id")
    private Long machineId;

    @Column(name = "team_id")
    private Long teamId;

    @Column(name = "line_id")
    private Long lineId;

    @Column(name = "order_id")
    private Long orderId;

    @Column(name = "quantity")
    private Long quantity;

    @Column(name = "applied_at")
    private LocalDateTime appliedAt;

    @Column(name = "comment", length = 1000)
    private String comment;
}
