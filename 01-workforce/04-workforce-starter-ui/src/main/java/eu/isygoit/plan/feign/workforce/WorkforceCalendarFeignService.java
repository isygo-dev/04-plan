package eu.isygoit.plan.feign.workforce;
import eu.isygoit.api.WorkforceCalendarEntryServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
@FeignClient(configuration = FeignConfig.class, name = "workforce-service", contextId = "workforce-calendar-entry", path = "/api/v1/private/workforce-calendar")
public interface WorkforceCalendarFeignService extends WorkforceCalendarEntryServiceApi {}
