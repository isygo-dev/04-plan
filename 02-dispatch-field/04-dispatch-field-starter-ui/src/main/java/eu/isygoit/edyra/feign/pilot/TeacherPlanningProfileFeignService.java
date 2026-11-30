package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.TeacherPlanningProfileServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-teacher-planning-profile",
        path = "/api/v1/private/teacher-planning-profile")
public interface TeacherPlanningProfileFeignService extends TeacherPlanningProfileServiceApi {
}
