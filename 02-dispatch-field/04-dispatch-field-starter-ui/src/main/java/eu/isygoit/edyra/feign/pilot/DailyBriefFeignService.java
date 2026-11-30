package eu.isygoit.edyra.feign.sispatchfield;

import eu.isygoit.api.DailyBriefServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-sispatchfield-service",
        contextId = "edyra-sispatchfield-daily-brief",
        path = "/api/v1/private/daily-brief"
)
public interface DailyBriefFeignService extends DailyBriefServiceApi {
}
