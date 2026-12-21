package eu.isygoit.plan.feign.workforce;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

/**
 * Read access to the Workforce machine list for the APS screens ({@code GET /api/v1/private/machine/list}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-ui-workforce-machine", path = "/api/v1/private/machine")
public interface WorkforceMachineFeignService {

    @GetMapping("/list")
    ResponseEntity<List<WorkforceMachineRef>> findAllList();
}
