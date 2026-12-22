package eu.isygoit.plan.feign.aps;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "workforce-ui-aps-line-dependency", path = "/api/v1/private/production-line")
public interface ApsProductionLineDependencyFeignService {

    @PutMapping("/{downstreamLineId}/dependencies/{upstreamLineId}/condition")
    ResponseEntity<Void> updateConditionalDependency(@PathVariable("downstreamLineId") Long downstreamLineId,
                                                     @PathVariable("upstreamLineId") Long upstreamLineId,
                                                     @RequestParam("satisfied") boolean satisfied);
}
