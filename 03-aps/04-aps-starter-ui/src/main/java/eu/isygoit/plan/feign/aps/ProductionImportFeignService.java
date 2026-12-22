package eu.isygoit.plan.feign.aps;

import eu.isygoit.api.ProductionImportServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "aps-production-import", path = "/api/v1/private/production-import")
public interface ProductionImportFeignService extends ProductionImportServiceApi {
}
