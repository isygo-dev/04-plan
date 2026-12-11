package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_LEAVE_TYPE, uniqueConstraints = @UniqueConstraint(
        name = "UK_LEAVE_TYPE_TENANT_CODE", columnNames = {"tenant", "code"}),
        indexes = @Index(name = SchemaIndexConstantName.IDX_LEAVE_TYPE_TENANT, columnList = "tenant"))
public class LeaveType extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {
    @Id
    @SequenceGenerator(name = "leave_type_seq", sequenceName = "leave_type_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "leave_type_seq")
    private Long id;
    @Column(name = "tenant", length = 100, updatable = false, nullable = false)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;
    @Criteria
    @Column(name = "code", length = 50, updatable = false, nullable = false)
    private String code;
    @Criteria
    @Column(name = "name", length = 120, nullable = false)
    private String name;
    @Column(name = "paid", nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean paid = false;
    @Column(name = "active", nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    private Boolean active = true;
}
