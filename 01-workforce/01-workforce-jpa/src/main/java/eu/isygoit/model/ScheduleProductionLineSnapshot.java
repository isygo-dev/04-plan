package eu.isygoit.model;

import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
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
@Table(name = "T_WORKFORCE_SCHEDULE_PRODUCTION_LINE",
        indexes = @Index(name = "IDX_SCHEDULE_PRODUCTION_LINE_SCHEDULE", columnList = "tenant,schedule_id"),
        uniqueConstraints = @UniqueConstraint(name = "UK_SCHEDULE_PRODUCTION_LINE",
                columnNames = {"tenant", "schedule_id", "line_id"}))
public class ScheduleProductionLineSnapshot extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = "schedule_production_line_seq",
            sequenceName = "schedule_production_line_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "schedule_production_line_seq")
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID, nullable = false)
    private Schedule schedule;

    @Column(name = "line_id", nullable = false)
    private Long lineId;

    @Column(name = "line_code", length = 20)
    private String lineCode;

    @Column(name = "line_name", length = 100)
    private String lineName;

    @Column(name = "output_label", length = 100)
    private String outputLabel;

    @Column(name = "unit", length = 40)
    private String unit;

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "project_name", length = 150)
    private String projectName;

    @Column(name = "target_quantity")
    private Long targetQuantity;

    @Column(name = "target_period", length = 10)
    private String targetPeriod;
}
