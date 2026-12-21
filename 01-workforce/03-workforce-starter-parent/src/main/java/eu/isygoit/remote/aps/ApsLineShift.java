package eu.isygoit.remote.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A shift template on which an APS line may run (copy of the APS contract; unknown properties are ignored).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsLineShift {
    private Long shiftTemplateId;
    private String shiftName;
}
