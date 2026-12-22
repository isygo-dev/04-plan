package eu.isygoit.model;

import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A compatible machine of a machine need. The machine belongs to Workforce (identifier + captured labels, no foreign
 * key); {@code speedPercent} is its speed relative to the nominal rate of the line.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class LineNeedMachine {

    @Column(name = SchemaColumnConstantName.C_NEED_LABEL, length = SchemaConstantSize.S_NAME, nullable = false)
    private String needLabel;

    @Column(name = SchemaColumnConstantName.C_MACHINE_ID, nullable = false)
    private Long machineId;

    @Column(name = SchemaColumnConstantName.C_MACHINE_CODE, length = SchemaConstantSize.CODE)
    private String machineCode;

    @Column(name = SchemaColumnConstantName.C_MACHINE_NAME, length = SchemaConstantSize.S_NAME)
    private String machineName;

    @Column(name = SchemaColumnConstantName.C_SPEED_PERCENT, nullable = false)
    private Integer speedPercent;
}

