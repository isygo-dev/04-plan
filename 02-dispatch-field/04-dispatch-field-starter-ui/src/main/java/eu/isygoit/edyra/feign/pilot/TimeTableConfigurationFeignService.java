package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.TimeTableConfigurationServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-timetable-configuration",
        path = "/api/v1/private/timetable-configuration")
public interface TimeTableConfigurationFeignService extends TimeTableConfigurationServiceApi {
}
