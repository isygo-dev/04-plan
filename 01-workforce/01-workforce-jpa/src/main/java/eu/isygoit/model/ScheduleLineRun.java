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
import lombok.AllArgsConstructor;
import lombok.*;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;

/**
 * A production line that runs during a shift of a schedule (chosen by the solver). The line comes from the APS service
 * and is referenced by identifier with captured labels (no foreign key).
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "T_WORKFORCE_SCHEDULE_LINE_RUN",
        indexes = @Index(name = "IDX_SCHEDULE_LINE_RUN_SCHEDULE", columnList = "tenant,schedule_id,work_date"))
public class ScheduleLineRun extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = "schedule_line_run_seq", sequenceName = "schedule_line_run_sequence",
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "schedule_line_run_seq")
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

    @Column(name = "project_id")
    private Long projectId;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shift_template_id", nullable = false)
    private ShiftTemplate shiftTemplate;

    /**
     * Quantity the solver counted on (nominal output x slowest machine x yield).
     */
    @Column(name = "guaranteed_quantity", nullable = false)
    private Long guaranteedQuantity;

    /**
     * Quantity recomputed from the machines selected by the solver.
     */
    @Builder.Default
    @ColumnDefault("0")
    @Column(name = "planned_quantity", nullable = false)
    private Long plannedQuantity = 0L;

    @Column(name = "source_job_id")
    private Long sourceJobId;

    @Column(name = "source_task_id", length = 200)
    private String sourceTaskId;
}
