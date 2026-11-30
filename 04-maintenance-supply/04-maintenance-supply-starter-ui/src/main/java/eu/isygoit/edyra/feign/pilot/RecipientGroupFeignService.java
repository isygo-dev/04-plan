package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.RecipientGroupServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-recipient-group",
        path = "/api/v1/private/recipient-group"
)
public interface RecipientGroupFeignService extends RecipientGroupServiceApi {
}