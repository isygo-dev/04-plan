package eu.isygoit.remote.workforce;

import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * Read access to the Workforce machine objects ({@code GET /api/v1/private/machine/id/{id}}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-workforce-machine", path = "/api/v1/private/machine")
public interface WorkforceMachineFeignService {

    @GetMapping("/id/{id}")
    ResponseEntity<WorkforceMachineRef> findById(@PathVariable("id") Long id);

    @GetMapping("/list")
    ResponseEntity<List<WorkforceMachineRef>> findAllList();
}
