package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_APS_SETUP_MATRIX_ENTRY,
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_APS_SETUP_MATRIX_ENTRY,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_SITE_ID, SchemaColumnConstantName.C_FROM_CLASS, SchemaColumnConstantName.C_TO_CLASS}))
public class SetupMatrixEntry extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_SETUP_MATRIX_ENTRY, sequenceName = SchemaSequenceConstantName.SEQ_SETUP_MATRIX_ENTRY,
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_SETUP_MATRIX_ENTRY)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @Column(name = SchemaColumnConstantName.C_SITE_ID, nullable = false)
    private Long siteId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_FROM_CLASS, nullable = false, length = 50)
    private String fromClass;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_TO_CLASS, nullable = false, length = 50)
    private String toClass;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_SETUP_MINUTES, nullable = false)
    private Integer setupMinutes;
}
