package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.ProductionEventServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "workforce-production-event", path = "/api/v1/private/production-event")
public interface ProductionEventFeignService extends ProductionEventServiceApi {
}
