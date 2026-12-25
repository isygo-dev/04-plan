package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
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

import java.time.Instant;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_WORKFORCE_PUBLICATION_NOTIFICATION,
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_WORKFORCE_PUBLICATION_RECIPIENT,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_PUBLICATION_ID, SchemaColumnConstantName.C_EMPLOYEE_ID}),
        indexes = @Index(name = SchemaIndexConstantName.IDX_WORKFORCE_PUBLICATION_NOTIFICATION_EMPLOYEE,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_EMPLOYEE_ID + "," + SchemaColumnConstantName.C_READ_AT))
public class SchedulePublicationNotification extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_WORKFORCE_PUBLICATION_NOTIFICATION,
            sequenceName = SchemaSequenceConstantName.SEQ_WORKFORCE_PUBLICATION_NOTIFICATION, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_WORKFORCE_PUBLICATION_NOTIFICATION)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_PUBLICATION_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_WORKFORCE_NOTIFICATION_PUBLICATION))
    private SchedulePublication publication;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_EMPLOYEE_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_WORKFORCE_NOTIFICATION_EMPLOYEE))
    private Employee employee;

    @Column(name = SchemaColumnConstantName.C_MESSAGE_COLUMN, nullable = false, length = 500)
    private String message;

    @Column(name = SchemaColumnConstantName.C_CREATED_AT, nullable = false)
    private Instant createdAt;

    @Column(name = SchemaColumnConstantName.C_READ_AT)
    private Instant readAt;
}
