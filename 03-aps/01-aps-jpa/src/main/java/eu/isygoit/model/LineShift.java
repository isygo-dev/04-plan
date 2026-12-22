package eu.isygoit.model;

import eu.isygoit.model.schema.SchemaColumnConstantName;
import eu.isygoit.model.schema.SchemaConstantSize;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A Workforce shift template on which a production line may run (identifier + captured label, no foreign key).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class LineShift {

    @Column(name = SchemaColumnConstantName.C_SHIFT_TEMPLATE_ID, nullable = false)
    private Long shiftTemplateId;

    @Column(name = SchemaColumnConstantName.C_SHIFT_NAME, length = SchemaConstantSize.S_NAME)
    private String shiftName;
}

