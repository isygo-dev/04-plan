package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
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

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_EMPLOYEE_PREFERENCE,
        indexes = @Index(name = SchemaIndexConstantName.IDX_PREFERENCE_TENANT_EMPLOYEE, columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_EMPLOYEE_ID))
public class EmployeePreference extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_EMPLOYEE_PREFERENCE, sequenceName = SchemaSequenceConstantName.SEQ_EMPLOYEE_PREFERENCE, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_EMPLOYEE_PREFERENCE)
    private Long id;
    @Column(name = SchemaColumnConstantName.C_TENANT, length = 100, updatable = false, nullable = false)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_EMPLOYEE_ID, nullable = false, foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_PREFERENCE_EMPLOYEE))
    private Employee employee;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_DAY_OF_WEEK, nullable = false)
    private Integer dayOfWeek;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_SHIFT_CODE, length = 50)
    private String shiftCode;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_AVOID, nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean avoid = false;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ASSESSMENT_WEIGHT, nullable = false)
    private Integer weight;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ACTIVE, nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    private Boolean active = true;
}
