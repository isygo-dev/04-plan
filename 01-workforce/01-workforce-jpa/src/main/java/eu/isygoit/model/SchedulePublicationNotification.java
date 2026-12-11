package eu.isygoit.model;

import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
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
@Table(name = "T_WORKFORCE_PUBLICATION_NOTIFICATION",
        uniqueConstraints = @UniqueConstraint(name = "UC_WORKFORCE_PUBLICATION_RECIPIENT",
                columnNames = {"tenant", "publication_id", "employee_id"}),
        indexes = @Index(name = "IDX_WORKFORCE_PUBLICATION_NOTIFICATION_EMPLOYEE",
                columnList = "tenant,employee_id,read_at"))
public class SchedulePublicationNotification extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = "workforce_publication_notification_seq",
            sequenceName = "workforce_publication_notification_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "workforce_publication_notification_seq")
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "tenant", nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "publication_id", nullable = false,
            foreignKey = @ForeignKey(name = "FK_WORKFORCE_NOTIFICATION_PUBLICATION"))
    private SchedulePublication publication;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false,
            foreignKey = @ForeignKey(name = "FK_WORKFORCE_NOTIFICATION_EMPLOYEE"))
    private Employee employee;

    @Column(name = "message", nullable = false, length = 500)
    private String message;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "read_at")
    private Instant readAt;
}
