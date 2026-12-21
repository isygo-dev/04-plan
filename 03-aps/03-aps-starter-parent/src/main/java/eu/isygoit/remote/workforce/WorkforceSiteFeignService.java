package eu.isygoit.remote.workforce;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * Read access to the Workforce sites ({@code GET /api/v1/private/site/id/{id}}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-workforce-site", path = "/api/v1/private/site")
public interface WorkforceSiteFeignService {

    @GetMapping("/id/{id}")
    ResponseEntity<WorkforceSiteRef> findById(@PathVariable("id") Long id);

    @GetMapping("/list")
    ResponseEntity<List<WorkforceSiteRef>> findAllList();
}
