package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.TeachingGroupServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-teaching-group",
        path = "/api/v1/private/teaching-group")
public interface TeachingGroupFeignService extends TeachingGroupServiceApi {
}
