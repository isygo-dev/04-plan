package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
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
@Table(name = SchemaTableConstantName.T_LEAVE_TYPE, uniqueConstraints = @UniqueConstraint(
        name = SchemaTableConstantName.T_UK_LEAVE_TYPE_TENANT_CODE, columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_ANNEX_CODE}),
        indexes = @Index(name = SchemaIndexConstantName.IDX_LEAVE_TYPE_TENANT, columnList = SchemaColumnConstantName.C_TENANT))
public class LeaveType extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {
    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_LEAVE_TYPE, sequenceName = SchemaSequenceConstantName.SEQ_LEAVE_TYPE, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_LEAVE_TYPE)
    private Long id;
    @Column(name = SchemaColumnConstantName.C_TENANT, length = 100, updatable = false, nullable = false)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ANNEX_CODE, length = 50, updatable = false, nullable = false)
    private String code;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_NAME, length = 120, nullable = false)
    private String name;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_PAID, nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    private Boolean paid = false;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ACTIVE, nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    private Boolean active = true;
}
