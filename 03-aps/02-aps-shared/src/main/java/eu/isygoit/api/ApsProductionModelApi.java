package eu.isygoit.api;

import eu.isygoit.dto.data.LineUsageDto;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.data.ProductionModelSummaryDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * Read-only production data exposed to the Workforce service (base path {@code /api/v1/private/production-model}).
 */
public interface ApsProductionModelApi {

    /**
     * @param siteId the Workforce site identifier
     * @return the consistent snapshot of the production data of the site
     */
    @GetMapping
    ResponseEntity<ProductionModelDto> getModel(@RequestParam("siteId") Long siteId);

    /**
     * @param siteId the Workforce site identifier
     * @return the counters of the production data of the site
     */
    @GetMapping("/summary")
    ResponseEntity<ProductionModelSummaryDto> getSummary(@RequestParam("siteId") Long siteId);

    /**
     * @param machineId the Workforce machine identifier
     * @return the active production lines that use the machine
     */
    @GetMapping("/machine-usage")
    ResponseEntity<List<LineUsageDto>> getMachineUsage(@RequestParam("machineId") Long machineId);
}
