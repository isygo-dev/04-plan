package eu.isygoit.remote.workforce;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * Read access to the Workforce skill objects ({@code GET /api/v1/private/skill/id/{id}}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-workforce-skill", path = "/api/v1/private/skill")
public interface WorkforceSkillFeignService {

    @GetMapping("/id/{id}")
    ResponseEntity<WorkforceSkillRef> findById(@PathVariable("id") Long id);

    @GetMapping("/list")
    ResponseEntity<List<WorkforceSkillRef>> findAllList();
}
