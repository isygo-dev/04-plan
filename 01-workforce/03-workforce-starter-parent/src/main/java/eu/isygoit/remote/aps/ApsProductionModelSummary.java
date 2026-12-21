package eu.isygoit.remote.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Counters of the APS production data of a site (copy of the APS contract; unknown properties are ignored).
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ApsProductionModelSummary {
    private Long siteId;
    private int activeProjects;
    private int activeLines;
    private int openOrders;
    private String dataVersion;
}
