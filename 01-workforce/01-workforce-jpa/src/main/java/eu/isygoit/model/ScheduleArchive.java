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
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;
import java.time.LocalDate;

/**
 * A published schedule kept after it has been deleted: its identity and period as plain columns (no foreign key, the
 * schedule and its site or rule set may disappear later) and its full content (schedule, assignments, findings and
 * publication history) as a JSON snapshot.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "T_WORKFORCE_SCHEDULE_ARCHIVE",
        indexes = @Index(name = "IDX_WORKFORCE_SCHEDULE_ARCHIVE_TENANT", columnList = "tenant,archived_at"))
public class ScheduleArchive extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = "workforce_schedule_archive_seq",
            sequenceName = "workforce_schedule_archive_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "workforce_schedule_archive_seq")
    @Column(name = "id", nullable = false, updatable = false)
    private Long id;

    @Column(name = "tenant", nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @Column(name = "schedule_code", nullable = false, updatable = false, length = 50)
    private String scheduleCode;

    @Column(name = "site_name", length = 100)
    private String siteName;

    @Column(name = "rule_set_name", length = 100)
    private String ruleSetName;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    /** Version of the last publication at archive time. */
    @Column(name = "publication_version")
    private Integer publicationVersion;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "assignment_count", nullable = false)
    private Integer assignmentCount;

    @Column(name = "archived_at", nullable = false)
    private Instant archivedAt;

    @Column(name = "archived_by", length = 150)
    private String archivedBy;

    /** JSON of the schedule (with assignments and findings) and of its publication history. */
    @Column(name = "snapshot_json", nullable = false, length = 10_000_000)
    private String snapshotJson;
}
