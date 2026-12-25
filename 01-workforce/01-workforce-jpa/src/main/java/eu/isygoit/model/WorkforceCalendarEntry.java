package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.CalendarEntryType;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaFkConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;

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
        indexes = @Index(name = SchemaIndexConstantName.IDX_CALENDAR_TENANT_SITE_DATE, columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SITE_ID + "," + SchemaColumnConstantName.C_START_DATE))
public class WorkforceCalendarEntry extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_WORKFORCE_CALENDAR, sequenceName = SchemaSequenceConstantName.SEQ_WORKFORCE_CALENDAR, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_WORKFORCE_CALENDAR)
    private Long id;
    @Column(name = SchemaColumnConstantName.C_TENANT, length = 100, updatable = false, nullable = false)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = SchemaColumnConstantName.C_SITE_ID, foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_WORKFORCE_CALENDAR_SITE))
    private Site site;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_NAME, length = 150, nullable = false)
    private String name;
    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_ENTRY_TYPE, length = 20, nullable = false)
    private CalendarEntryType type;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_START_DATE, nullable = false)
    private LocalDate startDate;
    @Criteria
    @Column(name = SchemaColumnConstantName.C_END_DATE, nullable = false)
    private LocalDate endDate;
    @Column(name = SchemaColumnConstantName.C_EXCLUDE_FROM_PLANNING, nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    @Criteria
    private Boolean excludeFromPlanning = true;
    @Column(name = SchemaColumnConstantName.C_DEMAND_MULTIPLIER, precision = 5, scale = 2)
    private BigDecimal demandMultiplier;
}
