package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.ProjectServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-project",
        path = "/api/v1/private/project"
)
public interface ProjectFeignService extends ProjectServiceApi {
}