package eu.isygoit.plan.feign.workforce;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * Read access to the Workforce skill list for the APS screens ({@code GET /api/v1/private/skill/list}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-ui-workforce-skill", path = "/api/v1/private/skill")
public interface WorkforceSkillFeignService {

    @GetMapping("/list")
    ResponseEntity<List<WorkforceSkillRef>> findAllList();
}
