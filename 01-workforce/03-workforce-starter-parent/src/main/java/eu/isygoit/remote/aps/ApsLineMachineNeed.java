package eu.isygoit.remote.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A machine need of an APS line: machineCount machines among the compatible machines of this label (copy of the APS contract; unknown properties are ignored).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsLineMachineNeed {
    private String label;
    private Integer machineCount;
}
