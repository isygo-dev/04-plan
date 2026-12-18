package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.MachineShiftRequirementServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "workforce-machine-shift-requirement", path = "/api/v1/private/machine-shift-requirement")
public interface MachineShiftRequirementFeignService extends MachineShiftRequirementServiceApi {
}
