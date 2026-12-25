package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.LeaveRequestStatus;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaFkConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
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
        indexes = @Index(name = SchemaIndexConstantName.IDX_LEAVE_REQ_TENANT_EMPLOYEE, columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_EMPLOYEE_ID + "," + SchemaColumnConstantName.C_STATUS))
public class LeaveRequest extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {
    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_LEAVE_REQUEST, sequenceName = SchemaSequenceConstantName.SEQ_LEAVE_REQUEST, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_LEAVE_REQUEST)
    private Long id;
    @Column(name = SchemaColumnConstantName.C_TENANT, length = 100, updatable = false, nullable = false)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ANNEX_CODE, length = 50, updatable = false, nullable = false)
    private String code;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_EMPLOYEE_ID, nullable = false, foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_LEAVE_REQUEST_EMPLOYEE))
    private Employee employee;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_LEAVE_TYPE_ID, nullable = false, foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_LEAVE_REQUEST_TYPE))
    private LeaveType leaveType;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_START_DATE, nullable = false)
    private LocalDate startDate;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_END_DATE, nullable = false)
    private LocalDate endDate;
    @Column(name = SchemaColumnConstantName.C_REASON, length = 1000)
    private String reason;
    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_STATUS, length = 20, nullable = false)
    @ColumnDefault("'REQUESTED'")
    @Builder.Default
    private LeaveRequestStatus status = LeaveRequestStatus.REQUESTED;
    @Column(name = SchemaColumnConstantName.C_GRADING_POLICY_SUBMITTED_AT, nullable = false)
    private Instant submittedAt;
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_LEAVE_REQUEST_HISTORY, joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_LEAVE_REQUEST_ID))
    @OrderColumn(name = SchemaColumnConstantName.C_TRANSITION_ORDER)
    @Builder.Default
    private List<LeaveTransition> history = new ArrayList<>();

    public boolean blocksPlanning(LocalDate date) {
        return status == LeaveRequestStatus.APPROVED && date != null && startDate != null && endDate != null
                && !date.isBefore(startDate) && !date.isAfter(endDate);
    }
}
