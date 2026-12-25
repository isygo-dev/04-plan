package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;
import eu.isygoit.model.schema.SchemaFkConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(name = SchemaTableConstantName.T_EMPLOYEE_CONTRACT,
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_EMPLOYEE_CONTRACT_TENANT_CODE,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_CODE}),
        indexes = @Index(name = SchemaIndexConstantName.IDX_CONTRACT_TENANT_EMPLOYEE,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_EMPLOYEE_ID))
public class EmployeeContract extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_EMPLOYEE_CONTRACT,
            sequenceName = SchemaSequenceConstantName.SEQ_EMPLOYEE_CONTRACT, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_EMPLOYEE_CONTRACT)
    @Column(name = SchemaColumnConstantName.C_ID, updatable = false, nullable = false)
    private Long id;

    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    @Column(name = SchemaColumnConstantName.C_TENANT,
            length = SchemaConstantSize.TENANT, updatable = false, nullable = false)
    private String tenant;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_CODE,
            length = SchemaConstantSize.CODE, updatable = false, nullable = false)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_EMPLOYEE_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_CONTRACT_REF_EMPLOYEE))
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_RULE_SET_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_CONTRACT_REF_RULE_SET))
    private RuleSet ruleSet;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_CONTRACT_TYPE,
            length = 30, nullable = false)
    private String contractType;

    @Column(name = SchemaColumnConstantName.C_FTE, precision = 4, scale = 3, nullable = false)
    private BigDecimal fte;

    @Column(name = SchemaColumnConstantName.C_MIN_HOURS, precision = 6, scale = 2)
    private BigDecimal minimumHoursPerWeek;

    @Column(name = SchemaColumnConstantName.C_MAX_HOURS, precision = 6, scale = 2)
    private BigDecimal maximumHoursPerWeek;

    @Column(name = SchemaColumnConstantName.C_HOURLY_RATE, precision = 10, scale = 2)
    private BigDecimal hourlyRate;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_CONTRACT_START_DATE, nullable = false)
    private LocalDate startDate;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_CONTRACT_END_DATE)
    private LocalDate endDate;

    @lombok.Builder.Default
    @ColumnDefault("true")
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ACTIVE, nullable = false)
    private Boolean active = true;
}
