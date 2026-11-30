package eu.isygoit.edyra.feign.aps;

import eu.isygoit.api.PerformanceServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-aps-service",
        contextId = "edyra-aps-performance",
        path = "/api/v1/private/performance"
)
public interface PerformanceFeignService extends PerformanceServiceApi {
}