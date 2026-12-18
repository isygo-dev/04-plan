package eu.isygoit.model;

import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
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
@Table(name = "T_WORKFORCE_USER_PREFERENCE",
        uniqueConstraints = @UniqueConstraint(name = "UC_WORKFORCE_USER_PREFERENCE",
                columnNames = {"tenant", "username", "preference_key"}),
        indexes = @Index(name = "IDX_WORKFORCE_USER_PREFERENCE_USER", columnList = "tenant,username"))
public class UserDisplayPreference extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = "workforce_user_preference_seq",
            sequenceName = "workforce_user_preference_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "workforce_user_preference_seq")
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "tenant", nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @Column(name = "username", nullable = false, updatable = false, length = 150)
    private String username;

    @Column(name = "preference_key", nullable = false, updatable = false, length = 60)
    private String preferenceKey;

    @Column(name = "preference_value", nullable = false, length = 500)
    private String preferenceValue;
}
