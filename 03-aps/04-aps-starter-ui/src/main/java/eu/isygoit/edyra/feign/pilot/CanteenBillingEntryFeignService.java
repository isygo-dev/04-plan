package eu.isygoit.edyra.feign.aps;

import eu.isygoit.api.CanteenBillingEntryServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(configuration = FeignConfig.class, name = "edyra-aps-service",
        contextId = "edyra-aps-canteen-billing-entry", path = "/api/v1/private/canteen-billing-entry")
public interface CanteenBillingEntryFeignService extends CanteenBillingEntryServiceApi {
}
