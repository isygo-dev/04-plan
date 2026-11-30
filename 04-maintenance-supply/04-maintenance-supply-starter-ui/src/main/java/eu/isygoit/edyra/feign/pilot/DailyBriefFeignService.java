package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.DailyBriefServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-daily-brief",
        path = "/api/v1/private/daily-brief"
)
public interface DailyBriefFeignService extends DailyBriefServiceApi {
}
