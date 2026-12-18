package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.MachineServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "workforce-machine", path = "/api/v1/private/machine")
public interface MachineFeignService extends MachineServiceApi {
}
