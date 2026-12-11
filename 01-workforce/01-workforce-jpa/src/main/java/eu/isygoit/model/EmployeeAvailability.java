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

import java.time.LocalDate;
import java.time.LocalTime;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_EMPLOYEE_AVAILABILITY,
        indexes = @Index(name = SchemaIndexConstantName.IDX_AVAIL_TENANT_EMPLOYEE, columnList = "tenant,employee_id"))
public class EmployeeAvailability extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = "employee_availability_seq", sequenceName = "employee_availability_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "employee_availability_seq")
    private Long id;
    @Column(name = "tenant", length = 100, updatable = false, nullable = false)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_AVAILABILITY_EMPLOYEE))
    private Employee employee;
    @Column(name = "day_of_week", nullable = false)
    private Integer dayOfWeek;
    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;
    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;
    @Enumerated(EnumType.STRING)
    @Column(name = "kind", length = 20, nullable = false)
    private AvailabilityKind kind;
    @Column(name = "mandatory", nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean mandatory = false;
    @Column(name = "valid_from")
    private LocalDate validFrom;
    @Column(name = "valid_to")
    private LocalDate validTo;

    public boolean isHardConstraint() {
        return kind == AvailabilityKind.UNAVAILABLE && Boolean.TRUE.equals(mandatory);
    }

    public boolean isPreferredAvailability() {
        return kind == AvailabilityKind.AVAILABLE && !Boolean.TRUE.equals(mandatory);
    }
}
