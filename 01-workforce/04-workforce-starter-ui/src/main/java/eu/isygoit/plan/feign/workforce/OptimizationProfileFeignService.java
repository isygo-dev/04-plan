package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.OptimizationProfileServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "workforce-optimization-profile", path = "/api/v1/private/workforce/optimization-profiles")
public interface OptimizationProfileFeignService extends OptimizationProfileServiceApi {
}
