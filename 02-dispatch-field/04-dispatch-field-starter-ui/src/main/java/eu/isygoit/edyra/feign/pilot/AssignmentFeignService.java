package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.AssignmentServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-assignment",
        path = "/api/v1/private/assignment"
)
public interface AssignmentFeignService extends AssignmentServiceApi {
}