package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.ShiftCategory;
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

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_SHIFT_TEMPLATE, indexes = @Index(name = SchemaIndexConstantName.IDX_SHIFT_TEMPLATE_TENANT, columnList = SchemaColumnConstantName.C_TENANT))
public class ShiftTemplate extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_SHIFT_TEMPLATE, sequenceName = SchemaSequenceConstantName.SEQ_SHIFT_TEMPLATE, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_SHIFT_TEMPLATE)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SITE_ID, nullable = false)
    private Site site;

    @Column(name = SchemaColumnConstantName.C_NAME, nullable = false, length = 120)
    @Criteria(1)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_CATEGORY, nullable = false, length = 20)
    private ShiftCategory category;

    @Column(name = SchemaColumnConstantName.C_START_TIME, nullable = false)
    private LocalTime startTime;

    @Column(name = SchemaColumnConstantName.C_END_TIME, nullable = false)
    private LocalTime endTime;

    @Column(name = SchemaColumnConstantName.C_PAUSE_MINUTES, nullable = false)
    @ColumnDefault("0")
    @Builder.Default
    private Integer pauseMinutes = 0;

    /**
     * Scheduled breaks (start and end time inside the shift). When present, {@code pauseMinutes} is their total.
     */
    @ElementCollection
    @CollectionTable(name = SchemaTableConstantName.T_SHIFT_TEMPLATE_BREAK,
            joinColumns = @JoinColumn(name = SchemaColumnConstantName.C_SHIFT_TEMPLATE_ID,
                    foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_SHIFT_TEMPLATE_BREAK_REF_SHIFT)))
    @OrderColumn(name = SchemaColumnConstantName.C_ORDER_INDEX)
    @Builder.Default
    private List<ShiftBreak> breaks = new ArrayList<>();

    @Column(name = SchemaColumnConstantName.C_ACTIVE, nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    @Criteria(2)
    private Boolean active = true;

    @Transient
    public int getNetDurationMinutes() {
        return ShiftDurationCalculator.netMinutes(startTime, endTime, pauseMinutes);
    }
}

