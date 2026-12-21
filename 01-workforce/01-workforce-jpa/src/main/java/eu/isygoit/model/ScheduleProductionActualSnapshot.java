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
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDate;

/**
 * APS production actually completed when the Workforce schedule was imported.
 */
@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "T_WORKFORCE_SCHEDULE_PRODUCTION_ACTUAL",
        indexes = @Index(name = "IDX_SCHEDULE_PRODUCTION_ACTUAL_SCHEDULE",
                columnList = "tenant,schedule_id,work_date"))
public class ScheduleProductionActualSnapshot extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = "schedule_production_actual_seq",
            sequenceName = "schedule_production_actual_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "schedule_production_actual_seq")
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID, nullable = false)
    private Schedule schedule;

    @Column(name = "actual_id", nullable = false)
    private Long actualId;

    @Column(name = "line_id", nullable = false)
    private Long lineId;

    @Column(name = "work_date", nullable = false)
    private LocalDate workDate;

    @Column(name = "shift_template_id", nullable = false)
    private Long shiftTemplateId;

    @Column(name = "shift_name", length = 100)
    private String shiftName;

    @Column(name = "produced_quantity", nullable = false)
    private Long producedQuantity;

    @Column(name = "scrap_quantity", nullable = false)
    private Long scrapQuantity;
}
