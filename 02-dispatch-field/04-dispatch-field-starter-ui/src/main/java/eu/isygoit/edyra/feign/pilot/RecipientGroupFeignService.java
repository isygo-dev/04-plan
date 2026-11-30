package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.RecipientGroupServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-recipient-group",
        path = "/api/v1/private/recipient-group"
)
public interface RecipientGroupFeignService extends RecipientGroupServiceApi {
}