package eu.isygoit.remote.aps;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "workforce-aps-production-order", path = "/api/v1/private/production-order")
public interface ApsProductionOrderFeignService {

    @PostMapping
    ResponseEntity<ApsProductionOrder> create(@RequestBody ApsProductionOrderCreateRequest request);
}
