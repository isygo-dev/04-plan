package eu.isygoit.plan.feign.aps;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import eu.isygoit.dto.data.ProductionModelDto;
import eu.isygoit.dto.data.ProductionModelSummaryDto;

@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "workforce-ui-aps-production-model", path = "/api/v1/private/production-model")
public interface ApsProductionModelFeignService {

    @GetMapping
    ResponseEntity<ProductionModelDto> getModel(@RequestParam("siteId") Long siteId);

    @GetMapping("/summary")
    ResponseEntity<ProductionModelSummaryDto> getSummary(@RequestParam("siteId") Long siteId);
}
