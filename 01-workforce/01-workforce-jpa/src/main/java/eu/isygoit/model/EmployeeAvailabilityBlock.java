package eu.isygoit.model;

import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.AvailabilityKind;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaFkConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDateTime;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_EMPLOYEE_AVAILABILITY_BLOCK,
        indexes = @Index(name = SchemaIndexConstantName.IDX_BLOCK_TENANT_EMPLOYEE, columnList = "tenant,employee_id"))
public class EmployeeAvailabilityBlock extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = "availability_block_seq", sequenceName = "availability_block_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "availability_block_seq")
    private Long id;
    @Column(name = "tenant", length = 100, updatable = false, nullable = false)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_AVAILABILITY_BLOCK_EMPLOYEE))
    private Employee employee;
    @Column(name = "starts_at", nullable = false)
    private LocalDateTime startsAt;
    @Column(name = "ends_at", nullable = false)
    private LocalDateTime endsAt;
    @Enumerated(EnumType.STRING)
    @Column(name = "kind", length = 20, nullable = false)
    private AvailabilityKind kind;
    @Column(name = "mandatory", nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean mandatory = false;
    @Column(name = "note", length = 500)
    private String note;

    public boolean isHardConstraint() {
        return kind == AvailabilityKind.UNAVAILABLE && Boolean.TRUE.equals(mandatory);
    }

    public boolean isPreferredAvailability() {
        return kind == AvailabilityKind.AVAILABLE && !Boolean.TRUE.equals(mandatory);
    }
}
