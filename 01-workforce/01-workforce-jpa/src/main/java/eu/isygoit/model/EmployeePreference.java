package eu.isygoit.model;

import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaFkConstantName;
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
@Table(name = SchemaTableConstantName.T_EMPLOYEE_PREFERENCE,
        indexes = @Index(name = SchemaIndexConstantName.IDX_PREFERENCE_TENANT_EMPLOYEE, columnList = "tenant,employee_id"))
public class EmployeePreference extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = "employee_preference_seq", sequenceName = "employee_preference_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "employee_preference_seq")
    private Long id;
    @Column(name = "tenant", length = 100, updatable = false, nullable = false)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false, foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_PREFERENCE_EMPLOYEE))
    private Employee employee;
    @Column(name = "day_of_week", nullable = false)
    private Integer dayOfWeek;
    @Column(name = "shift_code", length = 50)
    private String shiftCode;
    @Column(name = "avoid", nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean avoid = false;
    @Column(name = "weight", nullable = false)
    private Integer weight;
    @Column(name = "active", nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    private Boolean active = true;
}
