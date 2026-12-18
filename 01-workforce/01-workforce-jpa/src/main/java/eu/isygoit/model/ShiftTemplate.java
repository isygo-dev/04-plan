package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.ShiftCategory;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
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
@Table(name = "T_SHIFT_TEMPLATE", indexes = @Index(name = "IDX_SHIFT_TEMPLATE_TENANT", columnList = "tenant"))
public class ShiftTemplate extends AuditableEntity<Long> implements ITenantAssignable {
    @Id
    @SequenceGenerator(name = "shift_template_seq", sequenceName = "shift_template_sequence", allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "shift_template_seq")
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "site_id", nullable = false)
    private Site site;

    @Column(name = "name", nullable = false, length = 120)
    @Criteria(1)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, length = 20)
    private ShiftCategory category;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(name = "pause_minutes", nullable = false)
    @ColumnDefault("0")
    @Builder.Default
    private Integer pauseMinutes = 0;

    /**
     * Scheduled breaks (start and end time inside the shift). When present, {@code pauseMinutes} is their total.
     */
    @ElementCollection
    @CollectionTable(name = "T_SHIFT_TEMPLATE_BREAK",
            joinColumns = @JoinColumn(name = "shift_template_id",
                    foreignKey = @ForeignKey(name = "FK_SHIFT_TEMPLATE_BREAK_REF_SHIFT")))
    @OrderColumn(name = "order_index")
    @Builder.Default
    private List<ShiftBreak> breaks = new ArrayList<>();

    @Column(name = "active", nullable = false)
    @ColumnDefault("true")
    @Builder.Default
    @Criteria(2)
    private Boolean active = true;

    @Transient
    public int getNetDurationMinutes() {
        return ShiftDurationCalculator.netMinutes(startTime, endTime, pauseMinutes);
    }
}
