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
@Table(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE_PUBLICATION,
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_WORKFORCE_PUBLICATION_VERSION,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_SCHEDULE_ID, SchemaColumnConstantName.C_VERSION}),
        indexes = @Index(name = SchemaIndexConstantName.IDX_WORKFORCE_PUBLICATION_SCHEDULE,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SCHEDULE_ID + "," + SchemaColumnConstantName.C_VERSION))
public class SchedulePublication extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_WORKFORCE_SCHEDULE_PUBLICATION,
            sequenceName = SchemaSequenceConstantName.SEQ_WORKFORCE_SCHEDULE_PUBLICATION, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_WORKFORCE_SCHEDULE_PUBLICATION)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_WORKFORCE_PUBLICATION_SCHEDULE))
    private Schedule schedule;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_VERSION, nullable = false)
    private Integer version;

    @Column(name = SchemaColumnConstantName.C_COMMENT, length = 1000)
    private String comment;

    @Column(name = SchemaColumnConstantName.C_PUBLISHED_AT, nullable = false)
    private Instant publishedAt;

    @Column(name = SchemaColumnConstantName.C_RULE_SET_VERSION, nullable = false)
    private Integer ruleSetVersion;

    @Column(name = SchemaColumnConstantName.C_SNAPSHOT_JSON, nullable = false, length = 1000000)
    private String snapshotJson;
}
