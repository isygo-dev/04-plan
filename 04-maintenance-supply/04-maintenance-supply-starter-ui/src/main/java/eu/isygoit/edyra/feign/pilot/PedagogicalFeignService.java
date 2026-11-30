package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.PedagogicalServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(configuration = FeignConfig.class, name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-pedagogical", path = "/api/v1/private/pedagogy")
public interface PedagogicalFeignService extends PedagogicalServiceApi {
}
