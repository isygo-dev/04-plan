package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaFkConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_LEAVE_REQUEST,
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_LEAVE_REQUEST_TENANT_CODE,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_CODE}),
        indexes = @Index(name = SchemaIndexConstantName.IDX_LEAVE_REQ_TENANT_EMPLOYEE, columnList = "tenant,employee_id,status"))
public class LeaveRequest extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {
    @Id
    @SequenceGenerator(name = "leave_request_seq", sequenceName = "leave_request_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "leave_request_seq")
    private Long id;
    @Column(name = "tenant", length = 100, updatable = false, nullable = false)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;
    @Criteria
    @Column(name = "code", length = 50, updatable = false, nullable = false)
    private String code;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_LEAVE_REQUEST_EMPLOYEE))
    private Employee employee;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "leave_type_id", nullable = false, foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_LEAVE_REQUEST_TYPE))
    private LeaveType leaveType;
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;
    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;
    @Column(name = "reason", length = 1000)
    private String reason;
    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    @ColumnDefault("'REQUESTED'")
    @Builder.Default
    private LeaveRequestStatus status = LeaveRequestStatus.REQUESTED;
    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_LEAVE_REQUEST_HISTORY, joinColumns = @JoinColumn(name = "leave_request_id"))
    @OrderColumn(name = "transition_order")
    @Builder.Default
    private List<LeaveTransition> history = new ArrayList<>();

    public boolean blocksPlanning(LocalDate date) {
        return status == LeaveRequestStatus.APPROVED && date != null && startDate != null && endDate != null
                && !date.isBefore(startDate) && !date.isAfter(endDate);
    }
}
