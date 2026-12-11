package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.ScheduleServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "workforce-schedule", path = "/api/v1/private/workforce/schedules")
public interface ScheduleFeignService extends ScheduleServiceApi {
}
