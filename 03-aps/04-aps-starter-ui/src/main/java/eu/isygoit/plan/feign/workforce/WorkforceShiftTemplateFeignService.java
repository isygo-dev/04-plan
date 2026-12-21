package eu.isygoit.plan.feign.workforce;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * Read access to the Workforce shift-template list for the APS screens ({@code GET /api/v1/private/shift-template/list}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-ui-workforce-shift-template", path = "/api/v1/private/shift-template")
public interface WorkforceShiftTemplateFeignService {

    @GetMapping("/list")
    ResponseEntity<List<WorkforceShiftTemplateRef>> findAllList();
}
