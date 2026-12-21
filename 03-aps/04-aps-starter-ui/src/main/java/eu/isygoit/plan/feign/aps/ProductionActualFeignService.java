package eu.isygoit.plan.feign.aps;

import eu.isygoit.api.ProductionActualServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "aps-production-actual", path = "/api/v1/private/production-actual")
public interface ProductionActualFeignService extends ProductionActualServiceApi {
}
