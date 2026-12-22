package eu.isygoit.model;

import eu.isygoit.model.schema.SchemaColumnConstantName;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

/**
 * A scheduled break inside a shift, as wall-clock times (for an overnight shift a break may fall after midnight).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Embeddable
public class ShiftBreak {
    @Column(name = SchemaColumnConstantName.C_START_TIME, nullable = false)
    private LocalTime startTime;

    @Column(name = SchemaColumnConstantName.C_END_TIME, nullable = false)
    private LocalTime endTime;
}

