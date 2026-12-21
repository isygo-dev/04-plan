package eu.isygoit.remote.workforce;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * Read access to the Workforce shift-template objects ({@code GET /api/v1/private/shift-template/id/{id}}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-workforce-shift-template", path = "/api/v1/private/shift-template")
public interface WorkforceShiftTemplateFeignService {

    @GetMapping("/id/{id}")
    ResponseEntity<WorkforceShiftTemplateRef> findById(@PathVariable("id") Long id);

    @GetMapping("/list")
    ResponseEntity<List<WorkforceShiftTemplateRef>> findAllList();
}
