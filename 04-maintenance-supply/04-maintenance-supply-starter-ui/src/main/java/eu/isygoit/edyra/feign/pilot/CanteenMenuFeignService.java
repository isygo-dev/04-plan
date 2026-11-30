package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.CanteenMenuServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(configuration = FeignConfig.class, name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-canteen-menu", path = "/api/v1/private/canteen-menu")
public interface CanteenMenuFeignService extends CanteenMenuServiceApi {
}
