package eu.isygoit.model;

import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.CalendarEntryType;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaFkConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import jakarta.persistence.*;
import lombok.*;
import lombok.experimental.SuperBuilder;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_WORKFORCE_CALENDAR_ENTRY,
        indexes = @Index(name = SchemaIndexConstantName.IDX_CALENDAR_TENANT_SITE_DATE, columnList = "tenant,site_id,start_date"))
public class WorkforceCalendarEntry extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = "workforce_calendar_seq", sequenceName = "workforce_calendar_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "workforce_calendar_seq")
    private Long id;
    @Column(name = "tenant", length = 100, updatable = false, nullable = false)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "site_id", foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_WORKFORCE_CALENDAR_SITE))
    private Site site;
    @Column(name = "name", length = 150, nullable = false)
    private String name;
    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", length = 20, nullable = false)
    private CalendarEntryType type;
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;
    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;
    @Column(name = "exclude_from_planning", nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    private Boolean excludeFromPlanning = true;
    @Column(name = "demand_multiplier", precision = 5, scale = 2)
    private BigDecimal demandMultiplier;
}
