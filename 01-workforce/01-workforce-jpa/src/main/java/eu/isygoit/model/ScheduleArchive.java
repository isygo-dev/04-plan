package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;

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
@Table(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE_ARCHIVE,
        indexes = @Index(name = SchemaIndexConstantName.IDX_WORKFORCE_SCHEDULE_ARCHIVE_TENANT, columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_ARCHIVED_AT))
public class ScheduleArchive extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_WORKFORCE_SCHEDULE_ARCHIVE,
            sequenceName = SchemaSequenceConstantName.SEQ_WORKFORCE_SCHEDULE_ARCHIVE, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_WORKFORCE_SCHEDULE_ARCHIVE)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_SCHEDULE_CODE, nullable = false, updatable = false, length = 50)
    private String scheduleCode;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_SITE_NAME, length = 100)
    private String siteName;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_RULE_SET_NAME, length = 100)
    private String ruleSetName;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_START_DATE, nullable = false)
    private LocalDate startDate;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_END_DATE, nullable = false)
    private LocalDate endDate;

    /** Version of the last publication at archive time. */
    @Criteria
    @Column(name = SchemaColumnConstantName.C_PUBLICATION_VERSION)
    private Integer publicationVersion;

    @Column(name = SchemaColumnConstantName.C_PUBLISHED_AT)
    private Instant publishedAt;

    @Column(name = SchemaColumnConstantName.C_ASSIGNMENT_COUNT, nullable = false)
    private Integer assignmentCount;

    @Column(name = SchemaColumnConstantName.C_ARCHIVED_AT, nullable = false)
    private Instant archivedAt;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_ARCHIVED_BY, length = 150)
    private String archivedBy;

    /** JSON of the schedule (with assignments and findings) and of its publication history. */
    @Column(name = SchemaColumnConstantName.C_SNAPSHOT_JSON, nullable = false, length = 10_000_000)
    private String snapshotJson;
}
