package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.StudentAttendanceServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-student-attendance",
        path = "/api/v1/private/student-attendance"
)
public interface StudentAttendanceFeignService extends StudentAttendanceServiceApi {
}
