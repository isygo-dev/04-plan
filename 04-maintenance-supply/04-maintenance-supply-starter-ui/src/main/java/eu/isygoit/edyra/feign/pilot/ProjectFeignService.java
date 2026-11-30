package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.ProjectServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-project",
        path = "/api/v1/private/project"
)
public interface ProjectFeignService extends ProjectServiceApi {
}