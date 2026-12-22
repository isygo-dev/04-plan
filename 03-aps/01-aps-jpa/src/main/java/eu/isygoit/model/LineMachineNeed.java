package eu.isygoit.model;

import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A machine need of a line: {@code machineCount} machine(s) among the compatible machines listed under the same
 * label in {@link LineNeedMachine}.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class LineMachineNeed {

    @Column(name = SchemaColumnConstantName.C_LABEL, length = SchemaConstantSize.S_NAME, nullable = false)
    private String label;

    @Column(name = SchemaColumnConstantName.C_MACHINE_COUNT, nullable = false)
    private Integer machineCount;
}

