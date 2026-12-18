package eu.isygoit.model;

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
    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;
}
