package eu.isygoit.remote.workforce;

import eu.isygoit.api.MachineServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

/**
 * Read access to the Workforce machine objects ({@code GET /api/v1/private/machine/id/{id}}).
 */
@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "aps-workforce-machine", path = "/api/v1/private/machine")
public interface MachineFeignService extends MachineServiceApi {

}

