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
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;

import lombok.*;
import lombok.AllArgsConstructor;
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
@Table(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE_LINE_RUN,
        indexes = @Index(name = SchemaIndexConstantName.IDX_SCHEDULE_LINE_RUN_SCHEDULE, columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SCHEDULE_ID + "," + SchemaColumnConstantName.C_WORK_DATE))
public class ScheduleLineRun extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_SCHEDULE_LINE_RUN, sequenceName = SchemaSequenceConstantName.SEQ_SCHEDULE_LINE_RUN,
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_SCHEDULE_LINE_RUN)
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

    @Column(name = SchemaColumnConstantName.C_PROJECT_ID)
    private Long projectId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_WORK_DATE, nullable = false)
    private LocalDate workDate;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SHIFT_TEMPLATE_ID, nullable = false)
    private ShiftTemplate shiftTemplate;

    /**
     * Quantity the solver counted on (nominal output x slowest machine x yield).
     */
    @Column(name = SchemaColumnConstantName.C_GUARANTEED_QUANTITY, nullable = false)
    private Long guaranteedQuantity;

    /**
     * Quantity recomputed from the machines selected by the solver.
     */
    @Builder.Default
    @ColumnDefault("0")
    @Column(name = SchemaColumnConstantName.C_PLANNED_QUANTITY, nullable = false)
    private Long plannedQuantity = 0L;

    @Column(name = SchemaColumnConstantName.C_SOURCE_JOB_ID)
    private Long sourceJobId;

    @Column(name = SchemaColumnConstantName.C_SOURCE_TASK_ID, length = 200)
    private String sourceTaskId;
}
