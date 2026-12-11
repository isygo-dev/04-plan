package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.TeamServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(
        configuration = FeignConfig.class,
        name = "workforce-service",
        contextId = "workforce-team",
        path = "/api/v1/private/team"
)
public interface TeamFeignService extends TeamServiceApi {
}
