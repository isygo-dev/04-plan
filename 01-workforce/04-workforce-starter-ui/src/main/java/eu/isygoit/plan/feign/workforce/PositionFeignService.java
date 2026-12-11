package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.PositionServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(
        configuration = FeignConfig.class,
        name = "workforce-service",
        contextId = "workforce-position",
        path = "/api/v1/private/position"
)
public interface PositionFeignService extends PositionServiceApi {
}
