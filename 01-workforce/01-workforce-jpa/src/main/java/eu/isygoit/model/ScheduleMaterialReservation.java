package eu.isygoit.model;

import eu.isygoit.annotation.Criteria;
import eu.isygoit.constants.TenantConstants;
import eu.isygoit.model.jakarta.AuditableEntity;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaIndexConstantName;
import eu.isygoit.model.schema.SchemaSequenceConstantName;
import eu.isygoit.model.schema.SchemaTableConstantName;
import eu.isygoit.model.schema.SchemaUcConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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
import jakarta.persistence.UniqueConstraint;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.experimental.SuperBuilder;

import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@SuperBuilder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = SchemaTableConstantName.T_WORKFORCE_SCHEDULE_MATERIAL_RESERVATION,
        indexes = @Index(name = SchemaIndexConstantName.IDX_SCHEDULE_MATERIAL_RESERVATION,
                columnList = SchemaColumnConstantName.C_TENANT + "," + SchemaColumnConstantName.C_SCHEDULE_ID + "," + SchemaColumnConstantName.C_RESERVATION_DATE),
        uniqueConstraints = @UniqueConstraint(name = SchemaUcConstantName.UC_SCHEDULE_MATERIAL_RESERVATION,
                columnNames = {SchemaColumnConstantName.C_TENANT, SchemaColumnConstantName.C_SCHEDULE_ID, SchemaColumnConstantName.C_PROJECT_ID, SchemaColumnConstantName.C_MATERIAL_ID, SchemaColumnConstantName.C_RESERVATION_DATE}))
public class ScheduleMaterialReservation extends AuditableEntity<Long> implements ITenantAssignable {

    @Id
    @SequenceGenerator(name = SchemaSequenceConstantName.GEN_SCHEDULE_MATERIAL_RESERVATION,
            sequenceName = SchemaSequenceConstantName.SEQ_SCHEDULE_MATERIAL_RESERVATION, allocationSize = 1)
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = SchemaSequenceConstantName.GEN_SCHEDULE_MATERIAL_RESERVATION)
    @Column(name = SchemaColumnConstantName.C_ID, nullable = false, updatable = false)
    private Long id;

    @Column(name = SchemaColumnConstantName.C_TENANT, nullable = false, updatable = false, length = 100)
    @ColumnDefault("'" + TenantConstants.DEFAULT_TENANT_NAME + "'")
    private String tenant;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = SchemaColumnConstantName.C_SCHEDULE_ID, nullable = false,
            foreignKey = @ForeignKey(name = SchemaColumnConstantName.C_FK_MATERIAL_RESERVATION_SCHEDULE))
    private Schedule schedule;

    @Column(name = SchemaColumnConstantName.C_PROJECT_ID, nullable = false)
    private Long projectId;

    @Column(name = SchemaColumnConstantName.C_MATERIAL_ID, nullable = false)
    private Long materialId;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_PROJECT_NAME, length = 150)
    private String projectName;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_MATERIAL_NAME, length = 100)
    private String materialName;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_UNIT, length = 30)
    private String unit;

    @Criteria
    @Column(name = SchemaColumnConstantName.C_RESERVATION_DATE, nullable = false)
    private LocalDate reservationDate;

    @Column(name = SchemaColumnConstantName.C_QUANTITY, precision = 19, scale = 4, nullable = false)
    private BigDecimal quantity;
}
