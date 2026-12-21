package eu.isygoit.plan.feign.aps;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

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
