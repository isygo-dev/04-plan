package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.SiteServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(
        configuration = FeignConfig.class,
        name = "workforce-service",
        contextId = "workforce-site",
        path = "/api/v1/private/site"
)
public interface SiteFeignService extends SiteServiceApi {
}
