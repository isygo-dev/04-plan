package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.MachineUnavailabilityServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "workforce-machine-unavailability",
        path = "/api/v1/private/workforce/machine-unavailabilities")
public interface MachineUnavailabilityFeignService extends MachineUnavailabilityServiceApi {
}
