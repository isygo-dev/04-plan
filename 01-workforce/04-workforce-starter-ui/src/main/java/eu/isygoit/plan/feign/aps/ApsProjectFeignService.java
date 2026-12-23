package eu.isygoit.plan.feign.aps;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;
import eu.isygoit.dto.data.ProjectDto;

/**
 * Read access to the APS project list for the Workforce screens ({@code GET /api/v1/private/project/list}).
 */
@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "workforce-ui-aps-project", path = "/api/v1/private/project")
public interface ApsProjectFeignService {

    @GetMapping("/list")
    ResponseEntity<List<ProjectDto>> findAllList();
}
