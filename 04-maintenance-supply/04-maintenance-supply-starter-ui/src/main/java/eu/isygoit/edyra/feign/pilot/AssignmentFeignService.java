package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.AssignmentServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-assignment",
        path = "/api/v1/private/assignment"
)
public interface AssignmentFeignService extends AssignmentServiceApi {
}