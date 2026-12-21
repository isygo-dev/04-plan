package eu.isygoit.dto.data;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * An active production line that uses a given Workforce machine.
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class LineUsageDto {
    private Long lineId;
    private String lineCode;
    private String lineName;
    private String projectName;
}
