package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.EnrollmentServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-enrollment",
        path = "/api/v1/private/enrollment"
)
public interface EnrollmentFeignService extends EnrollmentServiceApi {
}