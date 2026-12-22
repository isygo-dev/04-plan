package eu.isygoit.plan.feign.aps;

import eu.isygoit.api.MaterialDeliveryServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "aps-material-delivery", path = "/api/v1/private/material-delivery")
public interface MaterialDeliveryFeignService extends MaterialDeliveryServiceApi {
}
