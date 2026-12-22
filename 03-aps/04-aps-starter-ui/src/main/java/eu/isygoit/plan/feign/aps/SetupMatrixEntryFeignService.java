package eu.isygoit.plan.feign.aps;

import eu.isygoit.api.SetupMatrixEntryServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "aps-setup-matrix-entry", path = "/api/v1/private/setup-matrix-entry")
public interface SetupMatrixEntryFeignService extends SetupMatrixEntryServiceApi {
}
