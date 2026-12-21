package eu.isygoit.dto.data;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Counters of the production data of a site, shown when a planning is created.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductionModelSummaryDto {
    private Long siteId;
    private int activeProjects;
    private int activeLines;
    private int openOrders;
    private String dataVersion;
}
