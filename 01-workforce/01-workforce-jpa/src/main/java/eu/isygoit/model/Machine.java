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
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.DynamicUpdate;

import java.math.BigDecimal;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@DynamicUpdate
@Entity
@Table(
        name = SchemaTableConstantName.T_MACHINE,
        uniqueConstraints = @UniqueConstraint(
                name = SchemaUcConstantName.UC_MACHINE_TENANT_CODE,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_CODE}
        ),
        indexes = @Index(name = SchemaIndexConstantName.IDX_MACHINE_TENANT_SITE,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SITE_ID)
)
public class Machine extends AuditableEntity<Long> implements ITenantAssignable, ICodeAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_MACHINE, sequenceName = SchemaSequenceConstantName.SEQ_MACHINE, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_MACHINE)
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

    @Criteria
    @Column(name = SchemaColumnConstantName.C_NAME, length = SchemaConstantSize.S_NAME, nullable = false)
    private String name;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_CATEGORY, length = SchemaConstantSize.SKILL)
    private String category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SITE_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_MACHINE_REF_SITE))
    private Site site;

    /**
     * Number of productions that can run on the machine at the same time (production lines): 1 for an ordinary
     * machine, more for a shared auxiliary resource such as a test laboratory.
     */
    @Builder.Default
    @ColumnDefault("1")
    @Column(name = SchemaColumnConstantName.C_CAPACITY, nullable = false)
    private Integer capacity = 1;

    @Column(name = SchemaColumnConstantName.C_HOURLY_RATE, precision = 10, scale = 2)
    private BigDecimal hourlyRate;

    @Builder.Default
    @ColumnDefault("true")
    @Criteria
    @Column(name = SchemaColumnConstantName.C_ACTIVE, nullable = false)
    private Boolean active = true;
}
