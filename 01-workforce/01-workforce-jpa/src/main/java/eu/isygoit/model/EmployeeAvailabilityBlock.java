package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.AvailabilityKind;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaFkConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;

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
        indexes = @Index(name = SchemaIndexConstantName.IDX_BLOCK_TENANT_EMPLOYEE, columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_EMPLOYEE_ID))
public class EmployeeAvailabilityBlock extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_AVAILABILITY_BLOCK, sequenceName = SchemaSequenceConstantName.SEQ_AVAILABILITY_BLOCK, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_AVAILABILITY_BLOCK)
    private Long id;
    @Column(name = SchemaColumnConstantName.C_TENANT, length = 100, updatable = false, nullable = false)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_EMPLOYEE_ID, nullable = false, foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_AVAILABILITY_BLOCK_EMPLOYEE))
    private Employee employee;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_STARTS_AT, nullable = false)
    private LocalDateTime startsAt;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ENDS_AT, nullable = false)
    private LocalDateTime endsAt;
    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_KIND, length = 20, nullable = false)
    private AvailabilityKind kind;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_MANDATORY, nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean mandatory = false;
    @Column(name = SchemaColumnConstantName.C_NOTE, length = 500)
    private String note;

    public boolean isHardConstraint() {
        return kind == AvailabilityKind.UNAVAILABLE && Boolean.TRUE.equals(mandatory);
    }

    public boolean isPreferredAvailability() {
        return kind == AvailabilityKind.AVAILABLE && !Boolean.TRUE.equals(mandatory);
    }
}
