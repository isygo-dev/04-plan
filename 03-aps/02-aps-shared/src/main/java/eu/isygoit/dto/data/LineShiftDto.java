package eu.isygoit.dto.data;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A shift template (owned by Workforce) on which a production line may run. {@code shiftName} is a label captured
 * when the line is saved.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LineShiftDto {
    @NotNull
    private Long shiftTemplateId;
    private String shiftName;
}
