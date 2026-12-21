package eu.isygoit.plan.feign.aps;

import eu.isygoit.api.ProjectServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "aps-service",
        contextId = "aps-project", path = "/api/v1/private/project")
public interface ProjectFeignService extends ProjectServiceApi {
}
