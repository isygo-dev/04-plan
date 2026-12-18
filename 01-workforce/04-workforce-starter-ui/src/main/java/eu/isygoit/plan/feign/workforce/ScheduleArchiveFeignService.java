package eu.isygoit.plan.feign.workforce;

import eu.isygoit.api.ScheduleArchiveServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;

@FeignClient(configuration = FeignConfig.class, name = "workforce-service",
        contextId = "workforce-schedule-archive", path = "/api/v1/private/workforce/schedule-archives")
public interface ScheduleArchiveFeignService extends ScheduleArchiveServiceApi {
}
