package eu.isygoit.plan.feign.aps;

import eu.isygoit.api.ProductionOrderServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "aps-production-order", path = "/api/v1/private/production-order")
public interface ProductionOrderFeignService extends ProductionOrderServiceApi {
}
