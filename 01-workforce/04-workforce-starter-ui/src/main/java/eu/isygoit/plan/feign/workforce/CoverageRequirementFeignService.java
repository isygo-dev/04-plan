package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.CoverageRequirementServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "workforce-coverage-requirement", path = "/api/v1/private/coverage-requirement")
public interface CoverageRequirementFeignService extends CoverageRequirementServiceApi {
}
