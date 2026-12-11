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
import lombok.Builder;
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
@Table(name = "T_WORKFORCE_SCHEDULE_PUBLICATION",
        uniqueConstraints = @UniqueConstraint(name = "UC_WORKFORCE_PUBLICATION_VERSION",
                columnNames = {"tenant", "schedule_id", "version"}),
        indexes = @Index(name = "IDX_WORKFORCE_PUBLICATION_SCHEDULE",
                columnList = "tenant,schedule_id,version"))
public class SchedulePublication extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = "workforce_schedule_publication_seq",
            sequenceName = "workforce_schedule_publication_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "workforce_schedule_publication_seq")
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "tenant", nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "schedule_id", nullable = false,
            foreignKey = @ForeignKey(name = "FK_WORKFORCE_PUBLICATION_SCHEDULE"))
    private Schedule schedule;

    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "comment", length = 1000)
    private String comment;

    @Column(name = "published_at", nullable = false)
    private Instant publishedAt;

    @Column(name = "rule_set_version", nullable = false)
    private Integer ruleSetVersion;

    @Column(name = "snapshot_json", nullable = false, length = 1000000)
    private String snapshotJson;
}
