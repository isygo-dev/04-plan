package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.StudentHealthEventServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-student-health-event",
        path = "/api/v1/private/student-health-event"
)
public interface StudentHealthEventFeignService extends StudentHealthEventServiceApi {
}
