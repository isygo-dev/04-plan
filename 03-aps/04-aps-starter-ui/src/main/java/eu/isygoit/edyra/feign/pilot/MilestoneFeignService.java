package eu.isygoit.edyra.feign.aps;

import eu.isygoit.api.MilestoneServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-aps-service",
        contextId = "edyra-aps-milestone",
        path = "/api/v1/private/milestone"
)
public interface MilestoneFeignService extends MilestoneServiceApi {
}