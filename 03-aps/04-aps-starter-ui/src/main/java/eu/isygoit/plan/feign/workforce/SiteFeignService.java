package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.SiteServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

/**
 * Read access to the Workforce site list for the APS screens ({@code GET /api/v1/private/site/list}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-ui-workforce-site", path = "/api/v1/private/site")
public interface SiteFeignService extends SiteServiceApi {

}
