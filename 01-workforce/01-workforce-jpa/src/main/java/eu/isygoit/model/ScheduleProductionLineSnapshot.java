package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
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

/**
 * APS line metadata captured with the production snapshot used to generate a schedule.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE_PRODUCTION_LINE,
        indexes = @Index(name = SchemaIndexConstantName.IDX_SCHEDULE_PRODUCTION_LINE_SCHEDULE, columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SCHEDULE_ID),
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_SCHEDULE_PRODUCTION_LINE,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_SCHEDULE_ID, SchemaColumnConstantName.C_LINE_ID}))
public class ScheduleProductionLineSnapshot extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_SCHEDULE_PRODUCTION_LINE,
            sequenceName = SchemaSequenceConstantName.SEQ_SCHEDULE_PRODUCTION_LINE, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_SCHEDULE_PRODUCTION_LINE)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID, nullable = false)
    private Schedule schedule;

    @Column(name = SchemaColumnConstantName.C_LINE_ID, nullable = false)
    private Long lineId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_LINE_CODE, length = 20)
    private String lineCode;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_LINE_NAME, length = 100)
    private String lineName;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_OUTPUT_LABEL, length = 100)
    private String outputLabel;

    @Column(name = SchemaColumnConstantName.C_UNIT, length = 40)
    private String unit;

    @Column(name = SchemaColumnConstantName.C_PROJECT_ID)
    private Long projectId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_PROJECT_NAME, length = 150)
    private String projectName;

    @Column(name = SchemaColumnConstantName.C_TARGET_QUANTITY)
    private Long targetQuantity;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_TARGET_PERIOD, length = 10)
    private String targetPeriod;
}
