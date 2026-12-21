package eu.isygoit.remote.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * A dependency of an APS line on an upstream line (copy of the APS contract; unknown properties are ignored).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsLineDependency {
    private Long upstreamLineId;
    private String upstreamLineCode;
    private String upstreamLineName;
    private ApsLineDependencyType type;
    private Integer shiftOffset;
    private Long quantityThreshold;
    private String conditionLabel;
    private Boolean conditionSatisfied;
}
