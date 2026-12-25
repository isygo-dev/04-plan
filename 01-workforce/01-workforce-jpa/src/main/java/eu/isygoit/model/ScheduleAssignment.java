package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.ScheduleAssignmentOrigin;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.*;

import lombok.*;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;

import java.time.Instant;
import java.time.LocalDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_SCHEDULE_ASSIGNMENT,
        indexes = {
                @Index(name = SchemaIndexConstantName.IDX_SCHEDULE_ASSIGNMENT_TENANT,
                        columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SCHEDULE_ID + "," + SchemaColumnConstantName.C_WORK_DATE),
                @Index(name = SchemaIndexConstantName.IDX_SCHEDULE_ASSIGNMENT_SOURCE,
                        columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SCHEDULE_ID + "," + SchemaColumnConstantName.C_PLAN_JOB_ID + "," + SchemaColumnConstantName.C_SOURCE_TASK_ID)
        },
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_SCHEDULE_ASSIGNMENT_TASK,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_SCHEDULE_ID, SchemaColumnConstantName.C_SOURCE_TASK_ID, SchemaColumnConstantName.C_EMPLOYEE_ID}))
public class ScheduleAssignment extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_SCHEDULE_ASSIGNMENT, sequenceName = SchemaSequenceConstantName.SEQ_SCHEDULE_ASSIGNMENT,
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_SCHEDULE_ASSIGNMENT)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID, nullable = false)
    private Schedule schedule;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_EMPLOYEE_ID, nullable = false)
    private Employee employee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = SchemaColumnConstantName.C_POSITION_ID)
    private Position position;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = SchemaColumnConstantName.C_MACHINE_ID)
    private Machine machine;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = SchemaColumnConstantName.C_TEAM_ID)
    private Team team;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SHIFT_TEMPLATE_ID, nullable = false)
    private ShiftTemplate shiftTemplate;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_WORK_DATE, nullable = false)
    private LocalDate workDate;

    @Column(name = SchemaColumnConstantName.C_START_AT, nullable = false)
    private Instant startAt;

    @Column(name = SchemaColumnConstantName.C_END_AT, nullable = false)
    private Instant endAt;

    @Column(name = SchemaColumnConstantName.C_PLAN_JOB_ID, nullable = false)
    private Long sourceJobId;

    @Column(name = SchemaColumnConstantName.C_SOURCE_TASK_ID, nullable = false, length = 128)
    private String sourceTaskId;

    @Column(name = SchemaColumnConstantName.C_LOCKED, nullable = false)
    @ColumnDefault("false")
    @Builder.Default
    @Criteria
    private Boolean locked = false;

    /**
     * Minutes by which this assignment's shift breaks are moved (negative = earlier) when breaks are staggered so
     * that a machine keeps enough operators present; 0 keeps the breaks where the shift defines them.
     */
    @Column(name = SchemaColumnConstantName.C_BREAK_OFFSET_MINUTES, nullable = false)
    @ColumnDefault("0")
    @Builder.Default
    private Integer breakOffsetMinutes = 0;

    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_ORIGIN, nullable = false, length = 20)
    @ColumnDefault("'SOLVER'")
    @Builder.Default
    private ScheduleAssignmentOrigin origin = ScheduleAssignmentOrigin.SOLVER;
}
