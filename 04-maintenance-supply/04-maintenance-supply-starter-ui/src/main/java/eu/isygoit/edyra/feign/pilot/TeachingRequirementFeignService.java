package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.TeachingRequirementServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-teaching-requirement",
        path = "/api/v1/private/teaching-requirement")
public interface TeachingRequirementFeignService extends TeachingRequirementServiceApi {
}
