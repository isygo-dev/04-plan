package eu.isygoit.remote.aps;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.data.ProductionModelSummaryDto;
import eu.isygoit.dto.data.LineUsageDto;

/**
 * Read-only access to the APS production data (anti-corruption layer: no Maven dependency on the APS modules).
 * Routes of {@code ApsProductionModelApi}: {@code GET /api/v1/private/production-model}, {@code /summary} and
 * {@code /machine-usage}.
 */
@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "workforce-aps-production-model", path = "/api/v1/private/production-model")
public interface ApsProductionFeignService {

    @GetMapping
    ResponseEntity<ProductionModelDto> getModel(@RequestParam("siteId") Long siteId);

    @GetMapping("/summary")
    ResponseEntity<ProductionModelSummaryDto> getSummary(@RequestParam("siteId") Long siteId);

    @GetMapping("/machine-usage")
    ResponseEntity<List<LineUsageDto>> getMachineUsage(@RequestParam("machineId") Long machineId);
}
