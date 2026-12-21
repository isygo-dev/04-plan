package eu.isygoit.plan.feign.workforce;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * Read access to the Workforce site list for the APS screens ({@code GET /api/v1/private/site/list}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-ui-workforce-site", path = "/api/v1/private/site")
public interface WorkforceSiteFeignService {

    @GetMapping("/list")
    ResponseEntity<List<WorkforceSiteRef>> findAllList();
}
