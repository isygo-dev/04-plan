package eu.isygoit.dto.data;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalTime;

/** A scheduled break inside a shift (wall-clock start and end time). */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ShiftBreakDto {
    @NotNull
    private LocalTime startTime;
    @NotNull
    private LocalTime endTime;
}
