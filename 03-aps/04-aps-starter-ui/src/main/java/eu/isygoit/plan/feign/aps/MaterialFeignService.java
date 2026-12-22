package eu.isygoit.plan.feign.aps;

import eu.isygoit.api.MaterialServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "aps-material", path = "/api/v1/private/material")
public interface MaterialFeignService extends MaterialServiceApi {
}
