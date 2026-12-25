package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.ProductionEventStatus;
import eu.isygoit.enums.ProductionEventType;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;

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
@Table(name = SchemaTableConstantName.T_WORKFORCE_PRODUCTION_EVENT,
        indexes = @Index(name = SchemaIndexConstantName.IDX_PRODUCTION_EVENT_SCHEDULE, columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SCHEDULE_ID + "," + SchemaColumnConstantName.C_OCCURRED_AT))
public class ProductionEvent extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_PRODUCTION_EVENT, sequenceName = SchemaSequenceConstantName.SEQ_PRODUCTION_EVENT, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_PRODUCTION_EVENT)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID, nullable = false)
    private Schedule schedule;

    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_EVENT_TYPE, length = 40, nullable = false)
    private ProductionEventType type;

    @Builder.Default
    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_EVENT_STATUS, length = 20, nullable = false)
    @ColumnDefault("'REPORTED'")
    private ProductionEventStatus status = ProductionEventStatus.REPORTED;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_OCCURRED_AT, nullable = false)
    private LocalDateTime occurredAt;

    @Column(name = SchemaColumnConstantName.C_STARTS_AT)
    @Criteria
    private LocalDateTime startsAt;

    @Column(name = SchemaColumnConstantName.C_ENDS_AT)
    @Criteria
    private LocalDateTime endsAt;

    @Column(name = SchemaColumnConstantName.C_DUE_AT)
    @Criteria
    private LocalDateTime dueAt;

    @Column(name = SchemaColumnConstantName.C_EMPLOYEE_ID)
    private Long employeeId;

    @Column(name = SchemaColumnConstantName.C_MACHINE_ID)
    private Long machineId;

    @Column(name = SchemaColumnConstantName.C_TEAM_ID)
    private Long teamId;

    @Column(name = SchemaColumnConstantName.C_LINE_ID)
    private Long lineId;

    @Column(name = SchemaColumnConstantName.C_ORDER_ID)
    private Long orderId;

    @Column(name = SchemaColumnConstantName.C_QUANTITY)
    private Long quantity;

    @Column(name = SchemaColumnConstantName.C_APPLIED_AT)
    @Criteria
    private LocalDateTime appliedAt;

    @Column(name = SchemaColumnConstantName.C_COMMENT, length = 1000)
    private String comment;
}
