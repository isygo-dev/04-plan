package eu.isygoit.plan.feign.aps;

import eu.isygoit.api.ProductionLineServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "aps-production-line", path = "/api/v1/private/production-line")
public interface ProductionLineFeignService extends ProductionLineServiceApi {
}
