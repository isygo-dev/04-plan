package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.enums.MachineUnavailabilityType;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaFkConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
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

import java.time.LocalDateTime;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_WORKFORCE_MACHINE_UNAVAILABILITY,
        indexes = @Index(name = SchemaIndexConstantName.IDX_MACHINE_UNAVAILABILITY_MACHINE_TIME,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_MACHINE_ID + "," + SchemaColumnConstantName.C_STARTS_AT + "," + SchemaColumnConstantName.C_ENDS_AT))
public class MachineUnavailability extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_MACHINE_UNAVAILABILITY, sequenceName = SchemaSequenceConstantName.SEQ_MACHINE_UNAVAILABILITY,
            allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_MACHINE_UNAVAILABILITY)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_MACHINE_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaFkConstantName.FK_MACHINE_UNAVAILABILITY_MACHINE))
    private Machine machine;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_STARTS_AT, nullable = false)
    private LocalDateTime startsAt;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_ENDS_AT, nullable = false)
    private LocalDateTime endsAt;

    @Criteria
    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_UNAVAILABILITY_TYPE, nullable = false, length = 20)
    private MachineUnavailabilityType type;

    @Column(name = SchemaColumnConstantName.C_COMMENT, length = 500)
    private String comment;
}
