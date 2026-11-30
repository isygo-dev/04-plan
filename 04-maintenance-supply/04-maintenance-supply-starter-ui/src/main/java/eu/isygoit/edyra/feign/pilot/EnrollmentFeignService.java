package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.EnrollmentServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-enrollment",
        path = "/api/v1/private/enrollment"
)
public interface EnrollmentFeignService extends EnrollmentServiceApi {
}