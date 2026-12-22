package eu.isygoit.model;

import eu.isygoit.enums.LineMaterialDirection;
import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Material consumed or produced by one production line per run.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class LineMaterialFlow {

    @Column(name = SchemaColumnConstantName.C_MATERIAL_ID, nullable = false)
    private Long materialId;

    @Column(name = SchemaColumnConstantName.C_MATERIAL_CODE, length = SchemaConstantSize.CODE)
    private String materialCode;

    @Column(name = SchemaColumnConstantName.C_MATERIAL_NAME, length = SchemaConstantSize.S_NAME)
    private String materialName;

    @Enumerated(EnumType.STRING)
    @Column(name = SchemaColumnConstantName.C_MATERIAL_DIRECTION, length = 10, nullable = false)
    private LineMaterialDirection direction;

    @Column(name = SchemaColumnConstantName.C_QUANTITY_PER_RUN, precision = 19, scale = 4, nullable = false)
    private BigDecimal quantityPerRun;
}

