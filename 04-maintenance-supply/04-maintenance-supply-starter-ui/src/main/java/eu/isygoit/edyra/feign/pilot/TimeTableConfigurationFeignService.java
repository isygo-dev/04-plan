package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.TimeTableConfigurationServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-timetable-configuration",
        path = "/api/v1/private/timetable-configuration")
public interface TimeTableConfigurationFeignService extends TimeTableConfigurationServiceApi {
}
