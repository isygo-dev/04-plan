package eu.isygoit.model;

import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;

/**
 * Per-user UI display preference (for example the schedule Gantt settings), stored as an opaque string.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_WORKFORCE_USER_PREFERENCE,
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_WORKFORCE_USER_PREFERENCE,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_USERNAME, SchemaColumnConstantName.C_PREFERENCE_KEY}),
        indexes = @Index(name = SchemaIndexConstantName.IDX_WORKFORCE_USER_PREFERENCE_USER, columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_USERNAME))
public class UserDisplayPreference extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_WORKFORCE_USER_PREFERENCE,
            sequenceName = SchemaSequenceConstantName.SEQ_WORKFORCE_USER_PREFERENCE, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_WORKFORCE_USER_PREFERENCE)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @Column(name = SchemaColumnConstantName.C_USERNAME, nullable = false, updatable = false, length = 150)
    private String username;

    @Column(name = SchemaColumnConstantName.C_PREFERENCE_KEY, nullable = false, updatable = false, length = 60)
    private String preferenceKey;

    @Column(name = SchemaColumnConstantName.C_PREFERENCE_VALUE, nullable = false, length = 500)
    private String preferenceValue;
}

