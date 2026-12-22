package eu.isygoit.remote.workforce;

import eu.isygoit.api.SiteServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

/**
 * Read access to the Workforce sites ({@code GET /api/v1/private/site/id/{id}}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-workforce-site", path = "/api/v1/private/site")
public interface SiteFeignService extends SiteServiceApi {

}
