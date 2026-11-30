package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.StudentWellbeingFollowUpServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-student-wellbeing-follow-ups",
        path = "/api/v1/private/student-wellbeing-follow-ups"
)
public interface StudentWellbeingFollowUpFeignService extends StudentWellbeingFollowUpServiceApi {
}
