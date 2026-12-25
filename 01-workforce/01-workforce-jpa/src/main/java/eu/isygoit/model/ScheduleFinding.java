package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.ScheduleFindingSeverity;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;

import jakarta.persistence.*;

import lombok.*;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_SCHEDULE_FINDING,
        indexes = @Index(name = SchemaIndexConstantName.IDX_SCHEDULE_FINDING_TENANT,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SCHEDULE_ID + "," + SchemaColumnConstantName.C_SEVERITY))
public class ScheduleFinding extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_SCHEDULE_FINDING, sequenceName = SchemaSequenceConstantName.SEQ_SCHEDULE_FINDING,
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_SCHEDULE_FINDING)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID, nullable = false)
    private Schedule schedule;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_FINDING_CODE, nullable = false, length = 60)
    private String code;

    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_SEVERITY, nullable = false, length = 20)
    private ScheduleFindingSeverity severity;

    @Column(name = SchemaColumnConstantName.C_FINDING_MESSAGE, nullable = false, length = 1000)
    private String message;

    @Column(name = SchemaColumnConstantName.C_OBJECT_TYPE, length = 50)
    @Criteria
    private String objectType;

    @Column(name = SchemaColumnConstantName.C_OBJECT_ID, length = 80)
    private String objectId;
}
