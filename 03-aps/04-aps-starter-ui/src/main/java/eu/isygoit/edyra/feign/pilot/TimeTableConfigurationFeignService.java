package eu.isygoit.edyra.feign.aps;

import eu.isygoit.api.TimeTableConfigurationServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-aps-service",
        contextId = "edyra-aps-timetable-configuration",
        path = "/api/v1/private/timetable-configuration")
public interface TimeTableConfigurationFeignService extends TimeTableConfigurationServiceApi {
}
