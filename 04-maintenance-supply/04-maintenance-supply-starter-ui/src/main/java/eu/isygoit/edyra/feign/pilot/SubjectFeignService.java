package eu.isygoit.edyra.feign.maintenancesupply;

import eu.isygoit.api.SubjectServiceApi;
import eu.isygoit.config.FeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.Profile;

@Profile("dev")
@FeignClient(
        configuration = FeignConfig.class,
        name = "edyra-maintenancesupply-service",
        contextId = "edyra-maintenancesupply-subject",
        path = "/api/v1/private/subject"
)
public interface SubjectFeignService extends SubjectServiceApi {
}